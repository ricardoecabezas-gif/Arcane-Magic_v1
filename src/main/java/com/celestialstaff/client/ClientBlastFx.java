package com.celestialstaff.client;

import com.celestialstaff.BlastManager;
import com.celestialstaff.CelestialStaffMod;
import com.celestialstaff.ModSounds;
import com.celestialstaff.StaffConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Todos los efectos visuales de las explosiones grandes (Estallido Celestial y Tormenta del Juicio).
 * Un solo paquete del servidor => miles de partículas sin saturar la red.
 * Usa solo partículas y eventos vanilla/Forge, por eso es compatible con OptiFine.
 */
@Mod.EventBusSubscriber(modid = CelestialStaffMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientBlastFx {

    private static final double TAU = Math.PI * 2.0D;

    /** Paleta por estilo: [blanco, principal, oscuro, transición desde, transición hasta]. */
    private static final class Palette {
        final DustParticleOptions white;
        final DustParticleOptions main;
        final DustParticleOptions deep;
        final DustColorTransitionOptions fade;

        Palette(Vector3f white, Vector3f main, Vector3f deep, Vector3f from, Vector3f to) {
            this.white = new DustParticleOptions(white, 2.8F);
            this.main = new DustParticleOptions(main, 2.4F);
            this.deep = new DustParticleOptions(deep, 3.2F);
            this.fade = new DustColorTransitionOptions(from, to, 3.0F);
        }
    }

    private static final Palette CELESTIAL = new Palette(new Vector3f(0.92F, 0.97F, 1.0F), new Vector3f(0.30F, 0.75F, 1.0F),
            new Vector3f(0.12F, 0.35F, 1.0F), new Vector3f(0.6F, 0.9F, 1.0F), new Vector3f(0.1F, 0.2F, 0.9F));
    private static final Palette STORM = new Palette(new Vector3f(1.0F, 0.97F, 0.9F), new Vector3f(0.72F, 0.45F, 1.0F),
            new Vector3f(0.45F, 0.15F, 0.9F), new Vector3f(1.0F, 0.85F, 0.4F), new Vector3f(0.55F, 0.2F, 1.0F));

    private static final List<Fx> ACTIVE = new ArrayList<>();

    private static float shake = 0.0F;
    private static float fovPunch = 0.0F;

    private static final class Fx {
        final double x;
        final double y;
        final double z;
        final int radius;
        final int delay;
        final int style;
        final int expand;
        final Palette pal;
        final boolean storm;
        int age = 0;

        Fx(double x, double y, double z, int radius, int delay, int style) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.radius = radius;
            this.delay = delay;
            this.style = style;
            this.expand = BlastManager.expandTicks(style, radius);
            this.storm = style == BlastManager.STYLE_STORM;
            this.pal = storm ? STORM : CELESTIAL;
        }

        int total() {
            return delay + expand + (storm ? 140 : 90);
        }

        /** Escala para que las explosiones enormes tengan más partículas (con límite). */
        float scale() {
            return Math.min(2.2F, radius / 25.0F);
        }
    }

    private ClientBlastFx() {
    }

    /** Llamado desde BlastPacket (solo cliente). */
    public static void addBlast(double x, double y, double z, int radius, int delay, int style) {
        Fx fx = new Fx(x, y, z, radius, delay, style);
        ACTIVE.add(fx);
        if (fx.storm) {
            // "Crimson Moon": su segundo golpe cae justo cuando explota (STORM_DELAY ticks después)
            playBig(ModSounds.STORM_IMPACT.get(), fx, 1.0F);
            ImpactFrame.trigger(ImpactFrame.STORM, 0.6F);
            addShake(3.0F * proximity(fx));
        }
    }

    public static void addShake(float amount) {
        if (StaffConfig.SCREEN_SHAKE.get()) {
            shake = Math.max(shake, amount);
        }
    }

    public static void addFov(float amount) {
        if (StaffConfig.SCREEN_SHAKE.get()) {
            fovPunch = Math.max(fovPunch, amount);
        }
    }

    /** Sonido sin atenuación (se oye completo aunque estés lejos), con volumen según la distancia. */
    private static void playBig(SoundEvent sound, Fx fx, float pitch) {
        float prox = proximity(fx);
        float vol = 0.35F + 0.65F * prox;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound.getLocation(), SoundSource.PLAYERS,
                vol, pitch, RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D, true));
    }

    // ------------------------------------------------------------------ eventos

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            ACTIVE.clear();
            shake = 0.0F;
            fovPunch = 0.0F;
            return;
        }
        if (mc.isPaused()) {
            return;
        }

        shake *= 0.93F;
        if (shake < 0.02F) {
            shake = 0.0F;
        }
        fovPunch *= 0.88F;
        if (fovPunch < 0.05F) {
            fovPunch = 0.0F;
        }

        Iterator<Fx> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Fx fx = it.next();
            tickFx(level, mc, fx);
            fx.age++;
            if (fx.age > fx.total()) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shake <= 0.0F) {
            return;
        }
        double t = System.currentTimeMillis() / 1000.0D;
        event.setYaw(event.getYaw() + (float) (Math.sin(t * 41.0D) * shake * 0.35D));
        event.setPitch(event.getPitch() + (float) (Math.sin(t * 53.0D + 1.7D) * shake * 0.5D));
        event.setRoll(event.getRoll() + (float) (Math.sin(t * 37.0D + 3.1D) * shake * 0.6D));
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (fovPunch > 0.0F) {
            event.setFOV(event.getFOV() + fovPunch);
        }
    }

    // ------------------------------------------------------------------ línea de tiempo

    private static void tickFx(ClientLevel level, Minecraft mc, Fx fx) {
        float density = StaffConfig.PARTICLE_DENSITY.get().floatValue();
        RandomSource rnd = level.random;

        if (fx.age < fx.delay) {
            inhale(level, rnd, fx, density);
            return;
        }
        int t = fx.age - fx.delay;
        if (t == 0) {
            boom(level, mc, rnd, fx, density);
        }
        if (t < fx.expand) {
            expand(level, rnd, fx, density, t);
        }
        int pillarTicks = fx.storm ? 70 : 46;
        if (t < pillarTicks) {
            pillar(level, rnd, fx, density, t, pillarTicks);
        }
        if (t < (fx.storm ? 50 : 20)) {
            lightning(level, rnd, fx, density);
        }
        if (t >= 20 && t < fx.expand + (fx.storm ? 130 : 80)) {
            afterglow(level, rnd, fx, density, t);
        }
    }

    /** Antes del impacto: toda la energía es absorbida hacia el centro. */
    private static void inhale(ClientLevel level, RandomSource rnd, Fx fx, float density) {
        float progress = (fx.age + 1) / (float) Math.max(1, fx.delay);
        addShake((fx.storm ? 3.5F : 1.8F) * progress * proximity(fx));

        float sc = fx.storm ? 1.8F : 1.0F;
        int n = Math.round((20.0F + 40.0F * progress) * density * sc);
        double reach = fx.storm ? 22.0D : 10.0D;
        for (int i = 0; i < n; i++) {
            double theta = rnd.nextDouble() * TAU;
            double phi = Math.acos(2.0D * rnd.nextDouble() - 1.0D);
            double d = 7.0D + rnd.nextDouble() * reach;
            double ox = d * Math.sin(phi) * Math.cos(theta);
            double oy = Math.abs(d * Math.cos(phi)) * 0.7D + 1.0D;
            double oz = d * Math.sin(phi) * Math.sin(theta);
            level.addParticle(ParticleTypes.END_ROD, fx.x + ox, fx.y + oy, fx.z + oz,
                    -ox * 0.085D, -(oy - 1.5D) * 0.085D, -oz * 0.085D);
        }
        double coreR = 2.5D * (1.0D - progress) + 0.4D;
        for (int i = 0; i < Math.round(12 * density * sc); i++) {
            level.addParticle(i % 2 == 0 ? fx.pal.white : fx.pal.main,
                    fx.x + rnd.nextGaussian() * coreR * 0.5D,
                    fx.y + 1.5D + rnd.nextGaussian() * coreR * 0.5D,
                    fx.z + rnd.nextGaussian() * coreR * 0.5D, 0.0D, 0.0D, 0.0D);
        }
        if (fx.storm && fx.age % 3 == 0) {
            lightning(level, rnd, fx, density);
        }
    }

    /** El instante del impacto: destello, estallido esférico, anillos sónicos. */
    private static void boom(ClientLevel level, Minecraft mc, RandomSource rnd, Fx fx, float density) {
        float prox = proximity(fx);
        addShake((fx.storm ? 14.0F : 9.0F) * prox);
        addFov((fx.storm ? 30.0F : 22.0F) * prox);
        ImpactFrame.trigger(fx.storm ? ImpactFrame.STORM : ImpactFrame.CELESTIAL, 1.0F);
        if (fx.storm) {
            playBig(ModSounds.STORM_EXPLOSION.get(), fx, 1.0F);
        }

        double cx = fx.x;
        double cy = fx.y + 1.0D;
        double cz = fx.z;
        float sc = fx.scale();

        for (int i = 0; i < 6 * sc; i++) {
            level.addParticle(ParticleTypes.FLASH,
                    cx + (rnd.nextDouble() - 0.5D) * 4.0D * sc, cy + rnd.nextDouble() * 4.0D * sc,
                    cz + (rnd.nextDouble() - 0.5D) * 4.0D * sc, 0.0D, 0.0D, 0.0D);
        }
        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, cx, cy, cz, 0.0D, 0.0D, 0.0D);
        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, cx, cy + 3.0D, cz, 0.0D, 0.0D, 0.0D);
        level.addParticle(ParticleTypes.SONIC_BOOM, cx, cy, cz, 0.0D, 0.0D, 0.0D);
        int rings = fx.storm ? 16 : 8;
        for (int i = 0; i < rings; i++) {
            double a = i * TAU / rings;
            double rr = 7.0D * sc;
            level.addParticle(ParticleTypes.SONIC_BOOM, cx + Math.cos(a) * rr, cy + 2.0D, cz + Math.sin(a) * rr,
                    0.0D, 0.0D, 0.0D);
        }

        int sparks = Math.round(650 * density * sc);
        for (int i = 0; i < sparks; i++) {
            double[] v = randomUnit(rnd);
            double sp = (0.35D + rnd.nextDouble() * 1.9D) * Math.sqrt(sc);
            level.addParticle(ParticleTypes.END_ROD, cx, cy, cz, v[0] * sp, v[1] * sp, v[2] * sp);
        }
        int dust = Math.round(450 * density * sc);
        for (int i = 0; i < dust; i++) {
            double[] v = randomUnit(rnd);
            double sp = (0.15D + rnd.nextDouble() * 0.95D) * Math.sqrt(sc);
            level.addParticle(i % 2 == 0 ? fx.pal.main : fx.pal.deep, cx, cy, cz, v[0] * sp, v[1] * sp, v[2] * sp);
        }
        if (fx.storm) {
            int el = Math.round(300 * density);
            for (int i = 0; i < el; i++) {
                double[] v = randomUnit(rnd);
                double sp = 0.5D + rnd.nextDouble() * 2.5D;
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, v[0] * sp, v[1] * sp, v[2] * sp);
            }
        }
        int smoke = Math.round(120 * density * sc);
        for (int i = 0; i < smoke; i++) {
            double[] v = randomUnit(rnd);
            level.addParticle(ParticleTypes.LARGE_SMOKE, cx, cy - 0.5D, cz,
                    v[0] * 0.7D * sc, Math.abs(v[1]) * 0.25D, v[2] * 0.7D * sc);
        }
    }

    /** Onda expansiva: anillo en el suelo + cúpula de energía + escombros + bolas de fuego. */
    private static void expand(ClientLevel level, RandomSource rnd, Fx fx, float density, int t) {
        double r = BlastManager.shellRadius(fx.radius, t + 1, fx.expand);
        if (r < 0.5D) {
            return;
        }
        float cap = fx.storm ? 360.0F : 230.0F;

        int ringN = Math.round(Math.min(cap, (float) (TAU * r / 0.65D)) * density);
        for (int i = 0; i < ringN; i++) {
            double a = rnd.nextDouble() * TAU;
            double ca = Math.cos(a);
            double sa = Math.sin(a);
            double x = fx.x + ca * r;
            double z = fx.z + sa * r;
            double y = groundY(level, x, z, fx.y);

            level.addParticle(fx.pal.white, x, y + 0.3D + rnd.nextDouble() * 1.2D, z,
                    ca * 0.28D, 0.04D + rnd.nextDouble() * 0.16D, sa * 0.28D);
            if ((i & 1) == 0) {
                level.addParticle(fx.pal.main, x, y + 0.2D, z, ca * 0.2D, 0.2D + rnd.nextDouble() * 0.2D, sa * 0.2D);
            }
            if (i % 3 == 0) {
                level.addParticle(ParticleTypes.CLOUD, x, y + 0.5D, z, ca * 0.55D, 0.22D, sa * 0.55D);
            }
            if (i % 4 == 0) {
                BlockState below = level.getBlockState(BlockPos.containing(x, y - 1.0D, z));
                if (!below.isAir()) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, below), x, y + 0.6D, z,
                            ca * 0.35D, 0.45D + rnd.nextDouble() * 0.8D, sa * 0.35D);
                }
            }
            if (i % (fx.storm ? 3 : 7) == 0) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y + 0.8D, z, ca * 0.5D, 0.3D, sa * 0.5D);
            }
        }

        int domeN = Math.round(Math.min(fx.storm ? 260.0F : 150.0F, (float) (2.0D * Math.PI * r * r / 12.0D)) * density);
        for (int i = 0; i < domeN; i++) {
            double theta = rnd.nextDouble() * TAU;
            double yy = rnd.nextDouble();
            double ring = Math.sqrt(1.0D - yy * yy);
            double ux = Math.cos(theta) * ring;
            double uz = Math.sin(theta) * ring;
            level.addParticle(fx.pal.fade, fx.x + ux * r, fx.y + 0.3D + yy * r, fx.z + uz * r,
                    ux * 0.12D, yy * 0.12D, uz * 0.12D);
        }

        if (t % 3 == 0) {
            int balls = fx.storm ? 8 : 4;
            for (int i = 0; i < balls; i++) {
                double a = rnd.nextDouble() * TAU;
                double x = fx.x + Math.cos(a) * r * 0.9D;
                double z = fx.z + Math.sin(a) * r * 0.9D;
                level.addParticle(ParticleTypes.EXPLOSION_EMITTER, x, groundY(level, x, z, fx.y) + 1.0D, z,
                        0.0D, 0.0D, 0.0D);
            }
        }
    }

    /** Columna de luz que sube al cielo y se va adelgazando. */
    private static void pillar(ClientLevel level, RandomSource rnd, Fx fx, float density, int t, int pillarTicks) {
        double fade = 1.0D - t / (double) pillarTicks;
        double width = (0.7D + 2.6D * fade) * (fx.storm ? 2.5D : 1.0D);
        double height = fx.storm ? 160.0D : 90.0D;
        int n = Math.round(45 * density * (fx.storm ? 2.0F : 1.0F));
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * TAU;
            double rr = Math.sqrt(rnd.nextDouble()) * width;
            double yy = fx.y + Math.pow(rnd.nextDouble(), 1.6D) * height;
            double x = fx.x + Math.cos(a) * rr;
            double z = fx.z + Math.sin(a) * rr;
            double up = 0.5D + rnd.nextDouble() * 0.6D;
            if (i % 3 == 0) {
                level.addParticle(ParticleTypes.END_ROD, x, yy, z, 0.0D, up, 0.0D);
            } else if (i % 3 == 1) {
                level.addParticle(fx.pal.main, x, yy, z, 0.0D, up * 0.5D, 0.0D);
            } else {
                level.addParticle(fx.pal.white, fx.x + Math.cos(a) * rr * 0.4D, yy, fx.z + Math.sin(a) * rr * 0.4D,
                        0.0D, up * 0.5D, 0.0D);
            }
        }
        for (int i = 0; i < Math.round(n / 3.0F); i++) {
            double a = rnd.nextDouble() * TAU;
            double rr = Math.sqrt(rnd.nextDouble()) * 4.0D * fade * (fx.storm ? 2.0D : 1.0D);
            level.addParticle(fx.pal.deep, fx.x + Math.cos(a) * rr, fx.y + rnd.nextDouble() * 3.0D,
                    fx.z + Math.sin(a) * rr, 0.0D, 0.3D, 0.0D);
        }
    }

    /** Rayos en zigzag del cielo al suelo. */
    private static void lightning(ClientLevel level, RandomSource rnd, Fx fx, float density) {
        int bolts = (density >= 0.5F ? 2 : 1) * (fx.storm ? 2 : 1);
        for (int b = 0; b < bolts; b++) {
            double ang = rnd.nextDouble() * TAU;
            double dist = Math.sqrt(rnd.nextDouble()) * fx.radius * 0.8D;
            double x = fx.x + Math.cos(ang) * dist;
            double z = fx.z + Math.sin(ang) * dist;
            double ground = groundY(level, x, z, fx.y);
            for (double y = fx.y + (fx.storm ? 60.0D : 45.0D); y > ground; y -= 1.0D) {
                x += (rnd.nextDouble() - 0.5D) * 1.5D;
                z += (rnd.nextDouble() - 0.5D) * 1.5D;
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, 0.0D, 0.0D, 0.0D);
                if (rnd.nextInt(5) == 0) {
                    level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0D, 0.0D, 0.0D);
                }
            }
        }
    }

    /** Polvo de estrellas cayendo + columnas de humo en el cráter. */
    private static void afterglow(ClientLevel level, RandomSource rnd, Fx fx, float density, int t) {
        int n = Math.round(30 * density * (fx.storm ? 2.0F : 1.0F));
        for (int i = 0; i < n; i++) {
            double theta = rnd.nextDouble() * TAU;
            double yy = rnd.nextDouble();
            double ring = Math.sqrt(1.0D - yy * yy);
            double dist = fx.radius * Math.cbrt(rnd.nextDouble());
            double x = fx.x + Math.cos(theta) * ring * dist;
            double y = fx.y + yy * Math.min(dist, 40.0D) * 0.8D + 0.5D;
            double z = fx.z + Math.sin(theta) * ring * dist;
            level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0D, -0.04D, 0.0D);
            if (i % 2 == 0) {
                level.addParticle(ParticleTypes.WHITE_ASH, x, y, z, 0.0D, -0.02D, 0.0D);
            }
        }
        if (t % 2 == 0) {
            for (int i = 0; i < (fx.storm ? 5 : 2); i++) {
                double a = rnd.nextDouble() * TAU;
                double d = Math.sqrt(rnd.nextDouble()) * fx.radius * 0.8D;
                double x = fx.x + Math.cos(a) * d;
                double z = fx.z + Math.sin(a) * d;
                level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, groundY(level, x, z, fx.y) + 0.2D, z,
                        0.0D, 0.06D, 0.0D);
            }
        }
    }

    // ------------------------------------------------------------------ utilidades

    private static double groundY(ClientLevel level, double x, double z, double centerY) {
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return Mth.clamp((double) h, centerY - 6.0D, centerY + 10.0D);
    }

    /** 1 = encima de la explosión, 0 = a más de radio*4 bloques. */
    private static float proximity(Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return 0.0F;
        }
        double dx = mc.player.getX() - fx.x;
        double dy = mc.player.getY() - fx.y;
        double dz = mc.player.getZ() - fx.z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return (float) Mth.clamp(1.0D - d / (Math.max(25, fx.radius) * 4.0D), 0.0D, 1.0D);
    }

    private static double[] randomUnit(RandomSource rnd) {
        double theta = rnd.nextDouble() * TAU;
        double yy = rnd.nextDouble() * 2.0D - 1.0D;
        double ring = Math.sqrt(1.0D - yy * yy);
        return new double[]{Math.cos(theta) * ring, yy, Math.sin(theta) * ring};
    }
}
