package com.celestialstaff.client;

import com.celestialstaff.ModSounds;
import com.celestialstaff.StaffConfig;
import com.celestialstaff.network.FreezePacket;
import com.celestialstaff.network.FxPacket;
import com.celestialstaff.network.SyncSpellsPacket;
import com.celestialstaff.spell.ClientSpellCache;
import com.celestialstaff.spell.Spell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** Reacciones del cliente a los paquetes del servidor. */
public final class ClientPacketHandlers {

    private static final double TAU = Math.PI * 2;

    private ClientPacketHandlers() {
    }

    public static void sync(SyncSpellsPacket msg) {
        ClientSpellCache.unlockedMask = msg.unlockedMask();
        ClientSpellCache.mana = msg.mana();
        ClientSpellCache.maxMana = msg.maxMana();
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level != null ? mc.level.getGameTime() : 0L;
        int[] cds = msg.cooldownsLeft();
        for (int i = 0; i < Math.min(cds.length, ClientSpellCache.COOLDOWN_END.length); i++) {
            ClientSpellCache.COOLDOWN_END[i] = now + cds[i];
        }
    }

    public static void freeze(FreezePacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (msg.ticks() <= 0) {
            ClientEvents.FROZEN.remove(msg.entityId());
        } else {
            ClientEvents.FROZEN.put(msg.entityId(), mc.level.getGameTime() + msg.ticks());
        }
    }

    public static void fx(FxPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        float density = StaffConfig.PARTICLE_DENSITY.get().floatValue();
        RandomSource rnd = level.random;
        double x = msg.x();
        double y = msg.y();
        double z = msg.z();
        double dist = mc.player != null ? mc.player.position().distanceTo(new net.minecraft.world.phys.Vec3(x, y, z)) : 999;
        switch (msg.type()) {
            case FxPacket.HEAL_BURST -> healBurst(level, rnd, x, y, z, msg.a(), msg.b() == 1, density);
            case FxPacket.FIRE_EXPLODE -> fireExplode(level, rnd, x, y, z, msg.a(), msg.b() / 100.0F, density, dist);
            case FxPacket.EARTH_HIT -> earthHit(level, rnd, x, y, z, msg.a() > 0.5F, msg.b(), density, dist);
            case FxPacket.ICE_SHATTER -> iceShatter(level, rnd, x, y, z, msg.a(), density);
            case FxPacket.BOOK_LEARN -> bookLearn(level, rnd, x, y, z, Spell.byId(msg.b()), density);
            case FxPacket.FIZZLE -> {
                for (int i = 0; i < 20; i++) {
                    level.addParticle(ParticleTypes.SMOKE, x + rnd.nextGaussian() * 0.4, y + rnd.nextGaussian() * 0.4,
                            z + rnd.nextGaussian() * 0.4, 0, 0.05, 0);
                }
            }
            default -> {
            }
        }
    }

    private static void healBurst(ClientLevel level, RandomSource rnd, double x, double y, double z, float radius,
                                  boolean caster, float density) {
        DustParticleOptions green = new DustParticleOptions(new Vector3f(0.45F, 1.0F, 0.55F), 1.6F);
        DustParticleOptions gold = new DustParticleOptions(new Vector3f(1.0F, 0.9F, 0.5F), 1.3F);
        int n = Math.round((caster ? 160 : 40) * density);
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * TAU;
            double r = rnd.nextDouble() * 1.2;
            level.addParticle(i % 2 == 0 ? green : gold, x + Math.cos(a) * r, y + rnd.nextDouble() * 2.2, z + Math.sin(a) * r,
                    0, 0.05 + rnd.nextDouble() * 0.25, 0);
        }
        for (int i = 0; i < 12; i++) {
            level.addParticle(ParticleTypes.HEART, x + rnd.nextGaussian() * 0.6, y + 1 + rnd.nextDouble() * 1.5,
                    z + rnd.nextGaussian() * 0.6, 0, 0.1, 0);
        }
        if (caster) {
            // onda de luz que se expande por el suelo
            int ring = Math.round(90 * density);
            for (int i = 0; i < ring; i++) {
                double a = i * TAU / ring;
                level.addParticle(ParticleTypes.END_ROD, x + Math.cos(a) * 0.5, y + 0.15, z + Math.sin(a) * 0.5,
                        Math.cos(a) * radius * 0.06, 0.01, Math.sin(a) * radius * 0.06);
                if (i % 3 == 0) {
                    level.addParticle(ParticleTypes.CHERRY_LEAVES, x + Math.cos(a) * radius * 0.6, y + 2.5,
                            z + Math.sin(a) * radius * 0.6, 0, 0, 0);
                }
            }
            for (int i = 0; i < Math.round(40 * density); i++) {
                level.addParticle(ParticleTypes.TOTEM_OF_UNDYING, x, y + 1, z,
                        rnd.nextGaussian() * 0.3, 0.3 + rnd.nextDouble() * 0.5, rnd.nextGaussian() * 0.3);
            }
        }
    }

    private static void fireExplode(ClientLevel level, RandomSource rnd, double x, double y, double z, float radius,
                                    float charge, float density, double dist) {
        int n = Math.round((150 + 350 * charge) * density);
        for (int i = 0; i < n; i++) {
            double[] v = unit(rnd);
            double sp = 0.2 + rnd.nextDouble() * (0.5 + charge * 0.9);
            level.addParticle(i % 4 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, x, y + 0.5, z, v[0] * sp, v[1] * sp, v[2] * sp);
        }
        // anillo de fuego por el suelo
        int ring = Math.round((40 + 80 * charge) * density);
        for (int i = 0; i < ring; i++) {
            double a = i * TAU / ring;
            level.addParticle(ParticleTypes.FLAME, x, y + 0.2, z, Math.cos(a) * radius * 0.12, 0.02, Math.sin(a) * radius * 0.12);
            level.addParticle(ParticleTypes.LARGE_SMOKE, x, y + 0.4, z, Math.cos(a) * radius * 0.08, 0.05, Math.sin(a) * radius * 0.08);
        }
        // hongo de humo
        for (int i = 0; i < Math.round((30 + 60 * charge) * density); i++) {
            level.addParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x + rnd.nextGaussian() * radius * 0.3, y + rnd.nextDouble() * 2,
                    z + rnd.nextGaussian() * radius * 0.3, 0, 0.15 + rnd.nextDouble() * 0.1, 0);
        }
        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, x, y + 0.5, z, 0, 0, 0);
        level.addParticle(ParticleTypes.FLASH, x, y + 1, z, 0, 0, 0);
        float prox = (float) Math.max(0.0, 1.0 - dist / (radius * 6.0));
        ClientBlastFx.addShake((2.0F + 5.0F * charge) * prox);
        ClientBlastFx.addFov(8.0F * charge * prox);
        if (charge >= 0.95F && dist < 48) {
            ImpactFrame.trigger(ImpactFrame.FIRE, 0.5F);
        }
    }

    private static void earthHit(ClientLevel level, RandomSource rnd, double x, double y, double z, boolean hitEntity,
                                 int blockId, float density, double dist) {
        BlockState st = Block.stateById(blockId);
        if (st.isAir()) {
            st = Blocks.STONE.defaultBlockState();
        }
        BlockParticleOption opt = new BlockParticleOption(ParticleTypes.BLOCK, st);
        int n = Math.round(120 * density);
        for (int i = 0; i < n; i++) {
            double[] v = unit(rnd);
            double sp = 0.2 + rnd.nextDouble() * 0.7;
            level.addParticle(opt, x, y + 0.3, z, v[0] * sp, Math.abs(v[1]) * sp + 0.2, v[2] * sp);
        }
        for (int i = 0; i < Math.round(30 * density); i++) {
            double[] v = unit(rnd);
            level.addParticle(ParticleTypes.CLOUD, x, y, z, v[0] * 0.4, v[1] * 0.2, v[2] * 0.4);
        }
        level.addParticle(ParticleTypes.EXPLOSION, x, y, z, 0, 0, 0);
        if (hitEntity) {
            level.addParticle(ParticleTypes.SONIC_BOOM, x, y + 0.5, z, 0, 0, 0);
            float prox = (float) Math.max(0.0, 1.0 - dist / 32.0);
            ClientBlastFx.addShake(4.0F * prox);
            if (dist < 40) {
                ImpactFrame.trigger(ImpactFrame.EARTH, 0.5F);
            }
        }
    }

    private static void iceShatter(ClientLevel level, RandomSource rnd, double x, double y, double z, float size, float density) {
        BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState());
        for (int i = 0; i < Math.round(50 * density); i++) {
            double[] v = unit(rnd);
            level.addParticle(i % 3 == 0 ? ParticleTypes.SNOWFLAKE : ice, x + v[0] * size * 0.5, y + v[1] * size * 0.5,
                    z + v[2] * size * 0.5, v[0] * 0.2, v[1] * 0.2 + 0.1, v[2] * 0.2);
        }
    }

    private static void bookLearn(ClientLevel level, RandomSource rnd, double x, double y, double z, Spell spell, float density) {
        int c = spell.color();
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F,
                (c & 255) / 255F), 1.5F);
        for (int i = 0; i < Math.round(120 * density); i++) {
            double a = rnd.nextDouble() * TAU;
            double r = 1.5 + rnd.nextDouble() * 1.5;
            level.addParticle(ParticleTypes.ENCHANT, x + Math.cos(a) * r, y + 0.5 + rnd.nextDouble() * 2, z + Math.sin(a) * r,
                    -Math.cos(a) * r * 0.8, -0.5, -Math.sin(a) * r * 0.8);
        }
        for (int i = 0; i < Math.round(60 * density); i++) {
            double a = i * TAU / 60.0;
            level.addParticle(dust, x + Math.cos(a) * 1.2, y + 0.1 + (i % 10) * 0.25, z + Math.sin(a) * 1.2, 0, 0.08, 0);
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.distanceToSqr(x, y, z) < 4) {
            mc.gameRenderer.displayItemActivation(new net.minecraft.world.item.ItemStack(
                    com.celestialstaff.ModItems.CELESTIAL_STAFF.get()));
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    ModSounds.WHEEL_SELECT.get(), 1.2F, 0.6F));
        }
    }

    private static double[] unit(RandomSource rnd) {
        double theta = rnd.nextDouble() * TAU;
        double yy = rnd.nextDouble() * 2 - 1;
        double ring = Math.sqrt(1 - yy * yy);
        return new double[]{Math.cos(theta) * ring, yy, Math.sin(theta) * ring};
    }
}
