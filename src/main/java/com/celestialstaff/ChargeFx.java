package com.celestialstaff;

import com.celestialstaff.spell.Spell;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * Partículas alrededor del jugador mientras carga un hechizo. Solo se llama del lado cliente
 * (Level#addParticle no hace nada en el servidor). Los círculos mágicos son entidades aparte.
 */
public final class ChargeFx {

    private static final double TAU = Math.PI * 2.0;

    private static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.30F, 0.75F, 1.0F), 1.3F);
    private static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(0.12F, 0.35F, 1.0F), 1.6F);
    private static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(0.95F, 0.98F, 1.0F), 1.0F);
    private static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.45F, 1.0F, 0.55F), 1.2F);
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.88F, 0.45F), 1.0F);
    private static final DustParticleOptions ICE = new DustParticleOptions(new Vector3f(0.7F, 0.93F, 1.0F), 1.1F);
    private static final DustParticleOptions EARTH = new DustParticleOptions(new Vector3f(0.75F, 0.55F, 0.3F), 1.4F);
    private static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.7F, 0.45F, 1.0F), 1.4F);

    private ChargeFx() {
    }

    public static void tick(Level level, LivingEntity e, Spell spell, float progress, int charged) {
        float density = StaffConfig.PARTICLE_DENSITY.get().floatValue();
        switch (spell) {
            case CELESTIAL -> celestial(level, e, progress, charged, density);
            case HEAL -> heal(level, e, progress, charged, density);
            case FIREBALL -> fire(level, e, progress, density);
            case ICE -> ice(level, e, progress, charged, density);
            case EARTH -> earth(level, e, progress, density);
            case STORM -> storm(level, e, progress, charged, density);
        }
    }

    /** Hilos de energía que viajan desde lejos hacia un punto (estilo "absorber maná"). */
    private static void streams(Level level, RandomSource rnd, double px, double py, double pz, double tx, double ty, double tz,
                                int n, ParticleOptions opt, double spread) {
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * TAU;
            double d = spread * (0.6 + rnd.nextDouble() * 0.8);
            double sx = px + Math.cos(a) * d;
            double sz = pz + Math.sin(a) * d;
            double sy = py + rnd.nextDouble() * 2.5;
            level.addParticle(opt, sx, sy, sz, (tx - sx) * 0.085, (ty - sy) * 0.085, (tz - sz) * 0.085);
        }
    }

    private static void celestial(Level level, LivingEntity e, float progress, int charged, float density) {
        RandomSource rnd = level.random;
        double px = e.getX();
        double py = e.getY();
        double pz = e.getZ();
        double h = e.getBbHeight();
        double headY = py + h + 0.9;

        streams(level, rnd, px, py, pz, px, headY, pz, Math.round((1 + 7 * progress) * density), ParticleTypes.END_ROD, 4.0);

        // orbe de energía sobre la cabeza que crece con la carga
        double orbR = 0.12 + 0.55 * progress;
        int orbN = Math.round((2 + 8 * progress) * density);
        for (int i = 0; i < orbN; i++) {
            double dx = rnd.nextGaussian();
            double dy = rnd.nextGaussian();
            double dz = rnd.nextGaussian();
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1.0E-4;
            double r = orbR * (0.4 + 0.6 * rnd.nextDouble());
            level.addParticle(i % 3 == 0 ? WHITE : CYAN, px + dx / len * r, headY + dy / len * r, pz + dz / len * r, 0, 0, 0);
        }
        if (rnd.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, px + (rnd.nextDouble() - 0.5) * orbR * 3.0,
                    headY + (rnd.nextDouble() - 0.5) * orbR * 3.0, pz + (rnd.nextDouble() - 0.5) * orbR * 3.0, 0, 0, 0);
        }
        if (progress >= 1.0F) {
            for (int k = 0; k < 3; k++) {
                double a = charged * 0.4 + k * (TAU / 3.0);
                double yy = py + (charged * 0.12 + k * 0.7) % 2.4;
                level.addParticle(ParticleTypes.END_ROD, px + Math.cos(a) * 0.9, yy, pz + Math.sin(a) * 0.9, 0, 0.03, 0);
            }
            if (charged % 10 == 0) {
                for (int i = 0; i < 24; i++) {
                    double a = i * (TAU / 24.0);
                    level.addParticle(BLUE, px + Math.cos(a) * 0.6, py + 0.15, pz + Math.sin(a) * 0.6,
                            Math.cos(a) * 0.25, 0.01, Math.sin(a) * 0.25);
                }
            }
        }
    }

    private static void heal(Level level, LivingEntity e, float progress, int charged, float density) {
        RandomSource rnd = level.random;
        double px = e.getX();
        double py = e.getY();
        double pz = e.getZ();
        // doble hélice de luz verde y dorada que sube
        for (int k = 0; k < 2; k++) {
            double a = charged * 0.3 + k * Math.PI;
            double r = 0.9 + 0.3 * progress;
            double yy = py + (charged * 0.08) % 2.2;
            level.addParticle(k == 0 ? GREEN : GOLD, px + Math.cos(a) * r, yy, pz + Math.sin(a) * r, 0, 0.02, 0);
        }
        int n = Math.round((1 + 4 * progress) * density);
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * TAU;
            double r = rnd.nextDouble() * 2.5;
            level.addParticle(ParticleTypes.END_ROD, px + Math.cos(a) * r, py + 0.1, pz + Math.sin(a) * r, 0, 0.04 + 0.05 * progress, 0);
        }
        if (rnd.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.HEART, px + rnd.nextGaussian() * 0.5, py + e.getBbHeight() + 0.3,
                    pz + rnd.nextGaussian() * 0.5, 0, 0.05, 0);
        }
    }

    private static void fire(Level level, LivingEntity e, float progress, float density) {
        RandomSource rnd = level.random;
        double px = e.getX();
        double py = e.getY();
        double pz = e.getZ();
        double orbY = py + e.getBbHeight() + 0.8 + progress * 1.3;
        streams(level, rnd, px, py, pz, px, orbY, pz, Math.round((1 + 5 * progress) * density), ParticleTypes.FLAME, 3.5);
        if (rnd.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, px + rnd.nextGaussian() * 0.6, py + 0.1, pz + rnd.nextGaussian() * 0.6, 0, 0.05, 0);
        }
    }

    private static void ice(Level level, LivingEntity e, float progress, int charged, float density) {
        RandomSource rnd = level.random;
        double px = e.getX();
        double py = e.getY();
        double pz = e.getZ();
        // ventisca que gira alrededor del jugador
        int n = Math.round((2 + 8 * progress) * density);
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * TAU;
            double r = 1.0 + rnd.nextDouble() * 1.8;
            double yy = py + rnd.nextDouble() * 2.2;
            double sp = 0.15 + 0.25 * progress;
            level.addParticle(i % 2 == 0 ? ParticleTypes.SNOWFLAKE : ICE, px + Math.cos(a) * r, yy, pz + Math.sin(a) * r,
                    -Math.sin(a) * sp, 0.0, Math.cos(a) * sp);
        }
        if (charged % 6 == 0) {
            level.addParticle(ParticleTypes.ITEM_SNOWBALL, px + rnd.nextGaussian(), py + 0.2, pz + rnd.nextGaussian(), 0, 0.1, 0);
        }
    }

    private static void earth(Level level, LivingEntity e, float progress, float density) {
        RandomSource rnd = level.random;
        double px = e.getX();
        double py = e.getY();
        double pz = e.getZ();
        int n = Math.round((1 + 3 * progress) * density);
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * TAU;
            double r = 0.6 + rnd.nextDouble() * 1.5;
            level.addParticle(EARTH, px + Math.cos(a) * r, py + 0.1, pz + Math.sin(a) * r, 0, 0.06 + 0.1 * progress, 0);
        }
    }

    private static void storm(Level level, LivingEntity e, float progress, int charged, float density) {
        RandomSource rnd = level.random;
        double px = e.getX();
        double py = e.getY();
        double pz = e.getZ();
        double top = py + e.getBbHeight() + 0.5;
        // chispas que recorren el báculo / el cuerpo
        int n = Math.round((2 + 6 * progress) * density);
        for (int i = 0; i < n; i++) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, px + rnd.nextGaussian() * 0.5, py + rnd.nextDouble() * 2.2,
                    pz + rnd.nextGaussian() * 0.5, rnd.nextGaussian() * 0.1, rnd.nextGaussian() * 0.1, rnd.nextGaussian() * 0.1);
        }
        // energía violeta que sube al cielo
        for (int k = 0; k < 3; k++) {
            double a = charged * 0.35 + k * (TAU / 3.0);
            level.addParticle(VIOLET, px + Math.cos(a) * 1.2, py + 0.2, pz + Math.sin(a) * 1.2, 0, 0.25 + progress * 0.4, 0);
        }
        if (progress > 0.5F && rnd.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.END_ROD, px, top, pz, rnd.nextGaussian() * 0.05, 0.8, rnd.nextGaussian() * 0.05);
        }
    }
}
