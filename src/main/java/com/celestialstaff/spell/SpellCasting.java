package com.celestialstaff.spell;

import com.celestialstaff.BlastManager;
import com.celestialstaff.CelestialStaffMod;
import com.celestialstaff.ModSounds;
import com.celestialstaff.StaffConfig;
import com.celestialstaff.entity.EarthSpikeEntity;
import com.celestialstaff.entity.FireballSpellEntity;
import com.celestialstaff.entity.IceSpikeEntity;
import com.celestialstaff.entity.MagicCircleEntity;
import com.celestialstaff.network.FxPacket;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Lógica de servidor de cada hechizo: qué pasa mientras se carga y qué pasa al soltar.
 * Los círculos mágicos, la bola de fuego y la lanza de tierra son entidades que se crean al empezar a cargar.
 */
@Mod.EventBusSubscriber(modid = CelestialStaffMod.MODID)
public final class SpellCasting {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<UUID, Cast> CASTS = new HashMap<>();
    private static final List<IceWave> WAVES = new ArrayList<>();

    /** Retraso entre soltar la tormenta y la explosión: coincide con el 2º golpe de "Crimson Moon". */
    public static final int STORM_DELAY = 38;

    private SpellCasting() {
    }

    private static final class Cast {
        final Spell spell;
        MagicCircleEntity main;
        final MagicCircleEntity[] sky = new MagicCircleEntity[3];
        FireballSpellEntity fireball;
        EarthSpikeEntity spike;
        Vec3 target = Vec3.ZERO;
        int idle;
        boolean readyPlayed;

        Cast(Spell spell) {
            this.spell = spell;
        }
    }

    // ======================================================================= carga

    private static Cast begin(ServerPlayer p, Spell spell) {
        ServerLevel level = p.serverLevel();
        Cast c = new Cast(spell);
        CASTS.put(p.getUUID(), c);
        Vec3 feet = p.position().add(0, 0.06, 0);
        switch (spell) {
            case CELESTIAL, HEAL, ICE -> c.main = MagicCircleEntity.spawn(level, feet, spell, 1.5F);
            case FIREBALL -> {
                c.fireball = FireballSpellEntity.spawn(level, p);
                c.main = MagicCircleEntity.spawn(level, feet.add(0, p.getBbHeight() + 0.3, 0), spell, 0.8F);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8F, 0.6F);
            }
            case EARTH -> {
                c.spike = EarthSpikeEntity.spawn(level, p);
                c.target = c.spike.position().add(0, 0.62, 0);
                c.main = MagicCircleEntity.spawn(level, c.target, spell, 1.6F);
            }
            case STORM -> {
                c.target = stormTarget(p);
                c.main = MagicCircleEntity.spawn(level, c.target, spell, 4.0F);
                if (StaffConfig.STORM_CHANGES_WEATHER.get() && level.dimensionType().hasSkyLight()
                        && !level.dimensionType().hasCeiling()) {
                    level.setWeatherParameters(0, 6000, true, true);
                }
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER,
                        SoundSource.WEATHER, 3.0F, 0.6F);
            }
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.STAFF_HUM.get(), SoundSource.PLAYERS, 1.0F, 0.6F);
        return c;
    }

    /** Se llama cada tick mientras el jugador mantiene click derecho (lado servidor). */
    public static void tick(ServerPlayer p, Spell spell, int charged) {
        Cast c = CASTS.get(p.getUUID());
        if (c == null || c.spell != spell) {
            cancel(p);
            c = begin(p, spell);
        }
        c.idle = 0;
        ServerLevel level = p.serverLevel();
        float progress = Mth.clamp(charged / (float) spell.fullChargeTicks(), 0.0F, 1.0F);
        double x = p.getX();
        double y = p.getY();
        double z = p.getZ();
        Vec3 feet = p.position().add(0, 0.06, 0);

        // latidos de energía comunes a todos los hechizos
        int interval = Math.max(5, Math.round(Mth.lerp(progress, 14.0F, 5.0F)));
        if (charged > 0 && charged % interval == 0) {
            level.playSound(null, x, y, z, ModSounds.STAFF_PULSE.get(), SoundSource.PLAYERS,
                    0.9F, Mth.lerp(progress, 0.7F, 1.35F));
        }
        if (progress >= 1.0F && !c.readyPlayed) {
            c.readyPlayed = true;
            level.playSound(null, x, y, z, ModSounds.STAFF_READY.get(), SoundSource.PLAYERS, 2.0F, 1.0F);
        }

        switch (spell) {
            case CELESTIAL -> {
                updateCircle(c.main, feet, 1.5F + 3.5F * progress, progress);
                if (charged % 20 == 0) {
                    level.playSound(null, x, y, z, ModSounds.STAFF_HUM.get(), SoundSource.PLAYERS, 1.0F, Mth.lerp(progress, 0.6F, 1.6F));
                }
                if (c.main != null) {
                    c.main.setPillar(progress >= 1.0F ? 14.0F : 0.0F);
                }
            }
            case HEAL -> {
                updateCircle(c.main, feet, 1.2F + 2.3F * progress, progress);
                if (charged % 12 == 0) {
                    level.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 0.8F + progress);
                }
            }
            case FIREBALL -> {
                if (c.fireball != null && c.fireball.isAlive()) {
                    c.fireball.hold(p, progress);
                }
                updateCircle(c.main, feet.add(0, p.getBbHeight() + 0.3, 0), 0.8F + 1.6F * progress, progress);
                if (charged % 20 == 1) {
                    level.playSound(null, x, y, z, ModSounds.FIRE_CHARGE.get(), SoundSource.PLAYERS, 1.0F + progress, 0.8F + 0.4F * progress);
                }
            }
            case ICE -> {
                updateCircle(c.main, feet, 1.5F + 2.0F * progress, progress);
                if (charged % 10 == 0) {
                    level.playSound(null, x, y, z, ModSounds.ICE_SPIKE.get(), SoundSource.PLAYERS, 0.35F, 1.4F + 0.5F * progress);
                }
            }
            case EARTH -> {
                if (c.spike != null && c.spike.isAlive()) {
                    c.spike.hold(progress);
                }
                updateCircle(c.main, c.target, 1.4F + 0.6F * progress, progress);
                if (progress > 0.35F && charged % 16 == 0) {
                    level.playSound(null, c.target.x, c.target.y, c.target.z, ModSounds.EARTH_SPIN.get(), SoundSource.PLAYERS,
                            1.2F, 0.7F + 0.8F * progress);
                }
            }
            case STORM -> tickStorm(p, c, level, progress, charged);
        }
    }

    private static void updateCircle(MagicCircleEntity circle, Vec3 pos, float radius, float progress) {
        if (circle == null || !circle.isAlive()) {
            return;
        }
        circle.keepAlive();
        circle.follow(pos);
        circle.setRadius(radius);
        circle.setProgress(progress);
    }

    private static void tickStorm(ServerPlayer p, Cast c, ServerLevel level, float progress, int charged) {
        c.target = stormTarget(p);
        float ringR = 5.0F + 13.0F * progress;
        updateCircle(c.main, c.target, ringR, progress);

        // círculos apilados en el cielo (como el hechizo de Megumin)
        float[] thresholds = {0.3F, 0.55F, 0.8F};
        float[] heights = {16.0F, 27.0F, 38.0F};
        float[] radii = {7.0F, 11.0F, 15.0F};
        for (int i = 0; i < 3; i++) {
            if (progress >= thresholds[i]) {
                Vec3 sp = c.target.add(0, heights[i], 0);
                if (c.sky[i] == null || !c.sky[i].isAlive()) {
                    c.sky[i] = MagicCircleEntity.spawn(level, sp, Spell.STORM, radii[i] * 0.4F);
                    c.sky[i].setSky(true);
                    level.playSound(null, sp.x, sp.y, sp.z, ModSounds.STAFF_READY.get(), SoundSource.PLAYERS, 3.0F, 0.6F + i * 0.2F);
                }
                updateCircle(c.sky[i], sp, radii[i] * (0.8F + 0.2F * progress), progress);
            }
        }

        // el lanzador no se quema con sus propios rayos
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, false, false));

        if (charged % 40 == 1) {
            level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.STORM_CHARGE.get(), SoundSource.PLAYERS, 1.5F, 0.8F + progress * 0.4F);
        }
        if (charged % 30 == 15) {
            level.playSound(null, c.target.x, c.target.y + 20, c.target.z, SoundEvents.LIGHTNING_BOLT_THUNDER,
                    SoundSource.WEATHER, 2.0F + progress * 4.0F, 0.5F + level.random.nextFloat() * 0.3F);
        }

        // cada vez caen más truenos según el nivel de carga
        RandomSource rnd = level.random;
        float chance = 0.04F + 0.55F * progress * progress;
        int strikes = (int) chance + (rnd.nextFloat() < chance - (int) chance ? 1 : 0);
        for (int i = 0; i < strikes; i++) {
            strikeInCircle(level, p, c.target, ringR * 1.2F, rnd.nextFloat() < 0.3F);
        }
    }

    private static Vec3 stormTarget(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        double range = StaffConfig.STORM_RANGE.get();
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(range));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        Vec3 pos = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        int gx = Mth.floor(pos.x);
        int gz = Mth.floor(pos.z);
        double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, gx, gz);
        double y;
        if (hit.getType() != HitResult.Type.MISS && hit.getDirection() == Direction.UP) {
            y = pos.y;
        } else if (ground <= pos.y + 0.5) {
            y = ground;
        } else {
            y = pos.y;
        }
        return new Vec3(pos.x, y + 0.08, pos.z);
    }

    private static void strikeInCircle(ServerLevel level, ServerPlayer cause, Vec3 center, float radius, boolean aimAtMob) {
        double x;
        double z;
        LivingEntity victim = null;
        if (aimAtMob) {
            List<LivingEntity> mobs = level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(center, center).inflate(radius, 12, radius), e -> e.isAlive() && e != cause && !(e instanceof Player pl && pl.isCreative()));
            if (!mobs.isEmpty()) {
                victim = mobs.get(level.random.nextInt(mobs.size()));
            }
        }
        if (victim != null) {
            x = victim.getX();
            z = victim.getZ();
        } else {
            double a = level.random.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(level.random.nextDouble()) * radius;
            x = center.x + Math.cos(a) * d;
            z = center.z + Math.sin(a) * d;
        }
        strike(level, cause, x, z, false);
    }

    public static void strike(ServerLevel level, ServerPlayer cause, double x, double z, boolean visualOnly) {
        int ix = Mth.floor(x);
        int iz = Mth.floor(z);
        if (!level.hasChunk(ix >> 4, iz >> 4)) {
            return;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, ix, iz);
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) {
            return;
        }
        bolt.moveTo(x, y, z);
        bolt.setCause(cause);
        bolt.setVisualOnly(visualOnly);
        level.addFreshEntity(bolt);
    }

    // ======================================================================= soltar

    /**
     * El jugador soltó click derecho.
     * @return true si el hechizo salió (se cobra maná y empieza el enfriamiento)
     */
    public static boolean release(ServerPlayer p, Spell spell, int charged) {
        Cast c = CASTS.remove(p.getUUID());
        if (c == null || c.spell != spell) {
            if (c != null) {
                cleanup(c, false);
            }
            return false;
        }
        ServerLevel level = p.serverLevel();
        if (charged < spell.minChargeTicks()) {
            cleanup(c, false);
            fizzle(p, spell);
            return false;
        }
        float progress = Mth.clamp(charged / (float) spell.fullChargeTicks(), 0.0F, 1.0F);
        try {
            switch (spell) {
                case CELESTIAL -> castCelestial(p, c, level);
                case HEAL -> castHeal(p, c, level);
                case FIREBALL -> castFireball(p, c, level);
                case ICE -> castIce(p, c, level, progress);
                case EARTH -> castEarth(p, c, level);
                case STORM -> castStorm(p, c, level, progress);
            }
        } catch (Exception ex) {
            LOGGER.error("Celestial Staff: error al lanzar {}", spell, ex);
            cleanup(c, false);
            return false;
        }
        return true;
    }

    private static void fizzle(ServerPlayer p, Spell spell) {
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.STAFF_FIZZLE.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
        FxPacket.send(level, p.getX(), p.getY(), p.getZ(), 64,
                new FxPacket(FxPacket.FIZZLE, p.getX(), p.getY() + 1.0, p.getZ(), 1.0F, spell.id()));
    }

    private static void castCelestial(ServerPlayer p, Cast c, ServerLevel level) {
        Vec3 center = p.position();
        if (StaffConfig.CENTER_ON_TARGET.get()) {
            double range = StaffConfig.TARGET_RANGE.get();
            Vec3 eye = p.getEyePosition();
            Vec3 end = eye.add(p.getLookAngle().scale(range));
            BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.MISS) {
                center = hit.getLocation();
            }
        }
        if (c.main != null) {
            c.main.setPillar(60.0F);
            c.main.setRadius(8.0F);
            c.main.holdFor(BlastManager.DELAY_TICKS + 4);
        }
        cleanup(c, true);
        BlastManager.start(level, p, center, StaffConfig.BLAST_RADIUS.get(), BlastManager.STYLE_CELESTIAL,
                BlastManager.DELAY_TICKS, StaffConfig.MAX_DAMAGE.get(), StaffConfig.DESTROY_BLOCKS.get());
    }

    private static void castHeal(ServerPlayer p, Cast c, ServerLevel level) {
        float amount = StaffConfig.HEAL_AMOUNT.get().floatValue();
        int radius = StaffConfig.HEAL_RADIUS.get();
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                e -> e.isAlive() && (e == p || (e instanceof Player && !e.isSpectator())
                        || (e instanceof TamableAnimal t && t.isOwnedBy(p)) || e.isAlliedTo(p)));
        for (LivingEntity e : targets) {
            e.heal(e == p ? amount : amount * 0.75F);
            e.clearFire();
            List<MobEffectInstance> bad = new ArrayList<>();
            for (MobEffectInstance inst : e.getActiveEffects()) {
                if (inst.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                    bad.add(inst);
                }
            }
            for (MobEffectInstance inst : bad) {
                e.removeEffect(inst.getEffect());
            }
            e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            FxPacket.send(level, e.getX(), e.getY(), e.getZ(), 64,
                    new FxPacket(FxPacket.HEAL_BURST, e.getX(), e.getY(), e.getZ(), e == p ? radius : 1.2F, e == p ? 1 : 0));
        }
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 0));
        if (c.main != null) {
            c.main.setPillar(9.0F);
            c.main.setRadius(Math.max(2.5F, radius));
            c.main.holdFor(14);
        }
        cleanup(c, true);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.HEAL_CAST.get(), SoundSource.PLAYERS, 1.6F, 1.0F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.6F);
    }

    private static void castFireball(ServerPlayer p, Cast c, ServerLevel level) {
        FireballSpellEntity fb = c.fireball;
        c.fireball = null;
        cleanup(c, true);
        if (fb == null || !fb.isAlive()) {
            return;
        }
        fb.launch(p.getLookAngle());
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.FIRE_LAUNCH.get(), SoundSource.PLAYERS, 1.6F, 0.9F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.2F, 0.5F);
    }

    private static void castIce(ServerPlayer p, Cast c, ServerLevel level, float progress) {
        cleanup(c, true);
        Vec3 look = p.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0, look.z);
        dir = dir.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : dir.normalize();
        IceWave wave = new IceWave(level, p.getUUID(), p.position(), dir);
        wave.length = 8 + Math.round(10 * progress);
        wave.freezeTicks = Math.round(20 * StaffConfig.ICE_FREEZE_SECONDS.get() * (0.5F + 0.5F * progress));
        wave.damage = StaffConfig.ICE_DAMAGE.get().floatValue();
        WAVES.add(wave);

        // corona de picos alrededor del lanzador
        RandomSource rnd = level.random;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + rnd.nextDouble() * 0.3;
            double gx = p.getX() + Math.cos(a) * 2.2;
            double gz = p.getZ() + Math.sin(a) * 2.2;
            double gy = IceWave.groundY(level, gx, p.getY(), gz);
            if (!Double.isNaN(gy)) {
                IceSpikeEntity.spawn(level, gx, gy, gz, 1.0F + rnd.nextFloat() * 0.8F, 40 + rnd.nextInt(10));
            }
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.ICE_CAST.get(), SoundSource.PLAYERS, 1.6F, 1.0F);
    }

    private static void castEarth(ServerPlayer p, Cast c, ServerLevel level) {
        EarthSpikeEntity spike = c.spike;
        c.spike = null;
        cleanup(c, true);
        if (spike == null || !spike.isAlive()) {
            return;
        }
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(80));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 aim = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        Vec3 dir = aim.subtract(spike.position());
        if (dir.lengthSqr() < 1.0) {
            dir = p.getLookAngle();
        }
        spike.launch(dir);
        level.playSound(null, spike.getX(), spike.getY(), spike.getZ(), ModSounds.EARTH_LAUNCH.get(), SoundSource.PLAYERS, 2.0F, 1.0F);
    }

    private static void castStorm(ServerPlayer p, Cast c, ServerLevel level, float progress) {
        Vec3 center = c.target;
        float t = Mth.clamp((progress - 0.4F) / 0.6F, 0.0F, 1.0F);
        int radius = Math.round(Mth.lerp(t, 30.0F, StaffConfig.STORM_RADIUS.get()));
        float ringR = 5.0F + 13.0F * progress;

        // los círculos se quedan brillando hasta la explosión
        if (c.main != null && c.main.isAlive()) {
            c.main.setRadius(ringR * 1.6F);
            c.main.setPillar(180.0F);
            c.main.setProgress(1.0F);
            c.main.holdFor(STORM_DELAY);
        }
        for (MagicCircleEntity s : c.sky) {
            if (s != null && s.isAlive()) {
                s.setRadius(s.radius() * 1.5F);
                s.setProgress(1.0F);
                s.holdFor(STORM_DELAY);
            }
        }
        CASTS.remove(p.getUUID());

        // muchos rayos de golpe
        int bolts = 14 + Math.round(26 * progress);
        for (int i = 0; i < bolts; i++) {
            strikeInCircle(level, p, center, ringR * 1.4F, i % 4 == 0);
        }
        if (StaffConfig.STORM_CHANGES_WEATHER.get() && level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling()) {
            level.setWeatherParameters(0, 2400, true, true);
        }
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400, 0, false, false));
        double dmg = StaffConfig.STORM_MAX_DAMAGE.get() * (0.5 + 0.5 * progress);
        BlastManager.start(level, p, center, radius, BlastManager.STYLE_STORM, STORM_DELAY, dmg,
                StaffConfig.STORM_DESTROY_BLOCKS.get());
    }

    // ======================================================================= cancelar / limpiar

    public static void cancel(ServerPlayer p) {
        Cast c = CASTS.remove(p.getUUID());
        if (c != null) {
            cleanup(c, false);
        }
    }

    public static boolean isCasting(Player p) {
        return CASTS.containsKey(p.getUUID());
    }

    private static void cleanup(Cast c, boolean success) {
        if (c.main != null && c.main.isAlive() && !c.main.isHolding()) {
            c.main.burst();
        }
        for (MagicCircleEntity s : c.sky) {
            if (s != null && s.isAlive() && !s.isHolding()) {
                s.burst();
            }
        }
        if (c.fireball != null && c.fireball.isAlive()) {
            c.fireball.discard();
        }
        if (c.spike != null && c.spike.isAlive()) {
            c.spike.crumble();
        }
    }

    // ======================================================================= ola de picos de hielo

    static final class IceWave {
        final ServerLevel level;
        final UUID owner;
        final Vec3 origin;
        final Vec3 dir;
        final Set<Integer> hit = new HashSet<>();
        int length;
        int freezeTicks;
        float damage;
        int step;
        double lastY;

        IceWave(ServerLevel level, UUID owner, Vec3 origin, Vec3 dir) {
            this.level = level;
            this.owner = owner;
            this.origin = origin;
            this.dir = dir;
            this.lastY = origin.y;
        }

        static double groundY(ServerLevel level, double x, double refY, double z) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int bx = Mth.floor(x);
            int bz = Mth.floor(z);
            if (!level.hasChunk(bx >> 4, bz >> 4)) {
                return Double.NaN;
            }
            for (int yy = Mth.floor(refY) + 3; yy >= Mth.floor(refY) - 6; yy--) {
                pos.set(bx, yy - 1, bz);
                if (level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP)) {
                    pos.set(bx, yy, bz);
                    if (!level.getBlockState(pos).isSuffocating(level, pos)) {
                        return yy;
                    }
                }
            }
            return Double.NaN;
        }

        /** @return true cuando terminó */
        boolean tick() {
            step++;
            if (step > length) {
                return true;
            }
            RandomSource rnd = level.random;
            boolean last = step == length;
            Vec3 at = origin.add(dir.scale(step + 1.0));
            double gy = groundY(level, at.x, lastY, at.z);
            if (Double.isNaN(gy)) {
                return true;
            }
            lastY = gy;
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            float grow = 1.0F + 0.7F * step / (float) length;

            int count = last ? 9 : 3;
            for (int k = 0; k < count; k++) {
                double ox;
                double oz;
                if (last) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    double d = k == 0 ? 0 : 0.8 + rnd.nextDouble() * 1.8;
                    ox = Math.cos(a) * d;
                    oz = Math.sin(a) * d;
                } else {
                    double s = (k - 1) * 0.9 + (rnd.nextDouble() - 0.5) * 0.4;
                    ox = side.x * s + dir.x * (rnd.nextDouble() - 0.5) * 0.5;
                    oz = side.z * s + dir.z * (rnd.nextDouble() - 0.5) * 0.5;
                }
                double px = at.x + ox;
                double pz = at.z + oz;
                double py = groundY(level, px, gy, pz);
                if (Double.isNaN(py)) {
                    continue;
                }
                float h = (k == 1 && !last) || (last && k == 0)
                        ? (last ? 5.5F : 2.4F * grow) : (1.2F + rnd.nextFloat() * 1.3F) * grow;
                IceSpikeEntity.spawn(level, px, py, pz, h, 55 + rnd.nextInt(15) + (length - step) * 2);
            }

            double r = last ? 3.2 : 1.7;
            AABB box = new AABB(at.x - r, gy - 0.5, at.z - r, at.x + r, gy + 3.5, at.z + r);
            Player ownerPlayer = level.getPlayerByUUID(owner);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.getUUID().equals(owner) && !(e instanceof Player pl && (pl.isSpectator() || pl.isCreative())))) {
                if (!hit.add(e.getId())) {
                    continue;
                }
                e.hurt(ownerPlayer != null ? level.damageSources().indirectMagic(ownerPlayer, ownerPlayer)
                        : level.damageSources().freeze(), damage);
                FreezeManager.freeze(e, freezeTicks);
                level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 1.5F);
            }
            if (step % 2 == 0 || last) {
                level.playSound(null, at.x, gy, at.z, ModSounds.ICE_SPIKE.get(), SoundSource.PLAYERS, last ? 2.0F : 1.2F,
                        0.85F + rnd.nextFloat() * 0.3F);
            }
            return last;
        }
    }

    // ======================================================================= eventos

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Iterator<IceWave> it = WAVES.iterator();
        while (it.hasNext()) {
            IceWave w = it.next();
            try {
                if (w.tick()) {
                    it.remove();
                }
            } catch (Exception ex) {
                LOGGER.error("Celestial Staff: error en la ola de hielo", ex);
                it.remove();
            }
        }
        FreezeManager.tick();
    }

    /** Si el jugador deja de cargar sin soltar (cambia de slot, muere...), se cancela el hechizo. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) {
            return;
        }
        if (!(event.player instanceof ServerPlayer sp)) {
            return;
        }
        Cast c = CASTS.get(sp.getUUID());
        if (c != null && !sp.isUsingItem() && ++c.idle > 2) {
            cancel(sp);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            cancel(sp);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        CASTS.clear();
        WAVES.clear();
        FreezeManager.clear();
    }
}
