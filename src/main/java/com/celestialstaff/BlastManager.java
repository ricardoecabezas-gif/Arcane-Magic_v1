package com.celestialstaff;

import com.celestialstaff.network.BlastPacket;
import com.celestialstaff.network.ModNetwork;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Lado servidor de la explosión.
 *
 * Línea de tiempo (en ticks):
 *   0 .. DELAY_TICKS            -> "inhalación" (el cliente ya está reproduciendo sonido y partículas)
 *   DELAY_TICKS .. +EXPAND_TICKS -> onda expansiva: se borran los bloques capa por capa y se daña
 *                                   a las entidades cuando la onda las alcanza.
 * Repartirlo en varios ticks evita el lag de borrar ~65.000 bloques de golpe.
 */
@Mod.EventBusSubscriber(modid = CelestialStaffMod.MODID)
public final class BlastManager {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** 8 ticks = 0.4 s: coincide con el "golpe" del archivo staff_blast.ogg */
    public static final int DELAY_TICKS = 8;
    public static final int EXPAND_TICKS = 30;

    public static final int STYLE_CELESTIAL = 0;
    public static final int STYLE_STORM = 5;

    /** Hacia abajo el cráter es un cuenco poco profundo (radio * 0.45). Hacia arriba es una cúpula completa. */
    private static final double DEPTH_FACTOR = 0.45D;

    private static final List<Blast> ACTIVE = new ArrayList<>();

    private BlastManager() {
    }

    /** Ticks que tarda la onda en llegar al borde (las explosiones enormes van más lento para no dar lag). */
    public static int expandTicks(int style, int radius) {
        return style == STYLE_STORM ? Math.max(EXPAND_TICKS, Math.round(radius * 0.8F)) : EXPAND_TICKS;
    }

    /** Radio de la onda tras "step" ticks (la misma fórmula la usa el cliente para los efectos). */
    public static double shellRadius(int radius, int step, int expandTicks) {
        double u = Math.min(1.0D, step / (double) expandTicks);
        return radius * (1.0D - (1.0D - u) * (1.0D - u));
    }

    public static void start(ServerLevel level, ServerPlayer owner, Vec3 center, int radius, int style, int delay,
                             double maxDamage, boolean destroy) {
        // 1) efectos visuales (se calculan en el cliente) para todos los jugadores cercanos
        double range = Math.max(192.0D, radius * 4.0D);
        ModNetwork.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        center.x, center.y, center.z, range, level.dimension())),
                new BlastPacket(center.x, center.y, center.z, radius, delay, style));

        // 2) sonido principal (la Tormenta usa los audios propios que reproduce el cliente en el impact frame)
        if (style == STYLE_CELESTIAL) {
            level.playSound(null, center.x, center.y, center.z,
                    ModSounds.STAFF_BLAST.get(), SoundSource.PLAYERS, 12.0F, 1.0F);
        }

        // 3) el lanzador es el protagonista: no muere por su propia explosión ni por la caída al cráter
        int protect = delay + expandTicks(style, radius) + 80;
        owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, protect, 4, false, false));
        owner.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, protect + 160, 0, false, false));

        ACTIVE.add(new Blast(level, owner.getUUID(), center, radius, style, delay, maxDamage, destroy));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE.isEmpty()) {
            return;
        }
        Iterator<Blast> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Blast blast = it.next();
            try {
                if (blast.tick()) {
                    it.remove();
                }
            } catch (Exception ex) {
                LOGGER.error("Celestial Staff: error durante la explosión", ex);
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    // ------------------------------------------------------------------------------------------

    private static final class Blast {
        private final ServerLevel level;
        private final UUID ownerId;
        private final Vec3 center;
        private final int radius;
        private final RandomSource random;
        private final Set<Integer> hitEntities = new HashSet<>();
        private final int style;
        private final int delay;
        private final int expandTicks;
        private final double maxDamage;
        private final boolean destroy;
        private int age = 0;

        Blast(ServerLevel level, UUID ownerId, Vec3 center, int radius, int style, int delay, double maxDamage,
              boolean destroy) {
            this.level = level;
            this.ownerId = ownerId;
            this.center = center;
            this.radius = radius;
            this.random = level.getRandom();
            this.style = style;
            this.delay = delay;
            this.expandTicks = expandTicks(style, radius);
            this.maxDamage = maxDamage;
            this.destroy = destroy;
        }

        /** @return true cuando la explosión terminó */
        boolean tick() {
            age++;
            if (style == STYLE_STORM && age < delay && age % 6 == 0 && StaffConfig.LIGHTNING_VISUALS.get()) {
                spawnBolt(0.3D); // los rayos convergen en el centro antes del golpe
            }
            if (age < delay) {
                return false;
            }
            int step = age - delay;
            if (step >= expandTicks) {
                return true;
            }

            if (step == 0) {
                impactSounds();
            }
            if (step == 10) {
                level.playSound(null, center.x, center.y, center.z,
                        SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 8.0F, 0.4F);
            }
            if (step == 20) {
                level.playSound(null, center.x, center.y, center.z,
                        SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 6.0F, 0.3F);
            }
            int boltEvery = style == STYLE_STORM ? 2 : 5;
            int boltUntil = style == STYLE_STORM ? expandTicks : 20;
            if (StaffConfig.LIGHTNING_VISUALS.get() && step % boltEvery == 0 && step <= boltUntil) {
                spawnBolt(0.85D);
                if (style == STYLE_STORM) {
                    spawnBolt(0.85D);
                }
            }

            double prev = shellRadius(radius, step, expandTicks);
            double cur = shellRadius(radius, step + 1, expandTicks);
            if (destroy) {
                carve(prev, cur);
            }
            damage(cur);
            return false;
        }

        private void impactSounds() {
            // capas de sonido vanilla, muy graves, por encima del archivo propio
            float vol = style == STYLE_STORM ? 16.0F : 10.0F;
            level.playSound(null, center.x, center.y, center.z,
                    SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, vol, 0.55F);
            level.playSound(null, center.x, center.y, center.z,
                    SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, vol * 0.8F, 0.5F);
            if (style == STYLE_STORM) {
                level.playSound(null, center.x, center.y, center.z,
                        SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 16.0F, 0.5F);
                level.playSound(null, center.x, center.y, center.z,
                        SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER, 16.0F, 0.6F);
            }
        }

        private void spawnBolt(double spread) {
            double ang = random.nextDouble() * Math.PI * 2.0D;
            double dist = Math.sqrt(random.nextDouble()) * radius * spread;
            double bx = center.x + Math.cos(ang) * dist;
            double bz = center.z + Math.sin(ang) * dist;
            int ix = Mth.floor(bx);
            int iz = Mth.floor(bz);
            if (!level.hasChunk(ix >> 4, iz >> 4)) {
                return;
            }
            int by = level.getHeight(Heightmap.Types.MOTION_BLOCKING, ix, iz);
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(bx, by, bz);
                bolt.setVisualOnly(true); // solo luz y trueno: sin fuego ni daño
                level.addFreshEntity(bolt);
            }
        }

        /** Borra los bloques cuya distancia (con forma de cúpula/cuenco) cae entre prev y cur. */
        private void carve(double prevR, double curR) {
            double prev2 = prevR * prevR;
            double cur2 = curR * curR;
            double cx = center.x;
            double cy = center.y;
            double cz = center.z;

            int minX = Mth.floor(cx - curR);
            int maxX = Mth.ceil(cx + curR);
            int minZ = Mth.floor(cz - curR);
            int maxZ = Mth.ceil(cz + curR);
            int minY = Math.max(level.getMinBuildHeight(), Mth.floor(cy - curR * DEPTH_FACTOR) - 1);
            int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.ceil(cy + curR));

            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            WorldBorder border = level.getWorldBorder();
            BlockState air = Blocks.AIR.defaultBlockState();
            // flags: avisar a los clientes, pero sin actualizar vecinos (evita cascadas de física y lag)
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

            for (int x = minX; x <= maxX; x++) {
                double dx = x + 0.5D - cx;
                for (int z = minZ; z <= maxZ; z++) {
                    double dz = z + 0.5D - cz;
                    double h2 = dx * dx + dz * dz;
                    if (h2 > cur2) {
                        continue;
                    }
                    if (!level.hasChunk(x >> 4, z >> 4)) {
                        continue; // nunca forzar la carga de chunks
                    }
                    // solo se recorre la "cáscara" entre prev y cur (arriba: cúpula, abajo: cuenco)
                    double eMax = Math.sqrt(cur2 - h2);
                    double eMin = h2 < prev2 ? Math.sqrt(prev2 - h2) : 0.0D;
                    carveRange(pos, border, air, flags, x, z, cy + eMin - 1.0D, cy + eMax + 1.0D, h2, prev2, cur2, minY, maxY);
                    carveRange(pos, border, air, flags, x, z, cy - eMax * DEPTH_FACTOR - 1.0D, cy - eMin * DEPTH_FACTOR + 1.0D,
                            h2, prev2, cur2, minY, maxY);
                }
            }
        }

        private void carveRange(BlockPos.MutableBlockPos pos, WorldBorder border, BlockState air, int flags, int x, int z,
                                double fromY, double toY, double h2, double prev2, double cur2, int minY, int maxY) {
            int y0 = Math.max(minY, Mth.floor(fromY));
            int y1 = Math.min(maxY, Mth.ceil(toY));
            double cy = center.y;
            for (int y = y0; y <= y1; y++) {
                double dy = y + 0.5D - cy;
                double ey = dy >= 0.0D ? dy : dy / DEPTH_FACTOR;
                double d2 = h2 + ey * ey;
                if (d2 > cur2 || d2 <= prev2) {
                    continue;
                }
                pos.set(x, y, z);
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) {
                    continue;
                }
                if (state.getDestroySpeed(level, pos) < 0.0F) {
                    continue; // bedrock, barreras, etc.
                }
                if (!border.isWithinBounds(pos)) {
                    continue;
                }
                level.setBlock(pos, air, flags);
            }
        }

        /** Daña y lanza por los aires a las entidades que la onda acaba de alcanzar. */
        private void damage(double curR) {
            Player owner = level.getPlayerByUUID(ownerId);
            AABB box = new AABB(center, center).inflate(curR + 1.0D);
            List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.getUUID().equals(ownerId) && !(e instanceof Player p && p.isSpectator()));

            DamageSource source = owner != null
                    ? level.damageSources().indirectMagic(owner, owner)
                    : level.damageSources().magic();

            for (LivingEntity e : targets) {
                if (hitEntities.contains(e.getId())) {
                    continue;
                }
                Vec3 mid = e.position().add(0.0D, e.getBbHeight() * 0.5D, 0.0D);
                double dist = mid.distanceTo(center);
                if (dist > curR) {
                    continue; // la onda todavía no llegó
                }
                hitEntities.add(e.getId());

                double falloff = 1.0D - 0.6D * Math.min(1.0D, dist / radius);
                e.hurt(source, (float) (maxDamage * falloff));

                Vec3 dir = mid.subtract(center);
                dir = dir.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 1.0D, 0.0D) : dir.normalize();
                double power = 1.2D + 2.0D * (1.0D - Math.min(1.0D, dist / radius));
                e.setDeltaMovement(e.getDeltaMovement().add(
                        dir.x * power, 0.6D + 0.6D * (1.0D - Math.min(1.0D, dist / radius)), dir.z * power));
                e.hurtMarked = true;
            }
        }
    }
}
