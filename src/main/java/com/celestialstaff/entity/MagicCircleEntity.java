package com.celestialstaff.entity;

import com.celestialstaff.ModEntities;
import com.celestialstaff.StaffConfig;
import com.celestialstaff.spell.Spell;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Círculo mágico estilo anime (solo visual). Lo dibuja MagicCircleRenderer con texturas aditivas.
 * Lo controla el servidor: mientras alguien llame a keepAlive() sigue activo; si no, hace un
 * "estallido" (crece y se desvanece) y desaparece.
 */
public class MagicCircleEntity extends Entity {

    private static final EntityDataAccessor<Integer> STYLE =
            SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS =
            SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PROGRESS =
            SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PILLAR =
            SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> BURSTING =
            SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SKY =
            SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int BURST_TICKS = 16;

    public int age;
    public int burstAge;
    private int keepAlive = 6;
    private boolean holding;

    // interpolación en el cliente
    public float radiusO;
    public float radiusC;

    public MagicCircleEntity(EntityType<? extends MagicCircleEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public static MagicCircleEntity spawn(ServerLevel level, Vec3 pos, Spell style, float radius) {
        MagicCircleEntity e = new MagicCircleEntity(ModEntities.MAGIC_CIRCLE.get(), level);
        e.setPos(pos.x, pos.y, pos.z);
        e.entityData.set(STYLE, style.id());
        e.entityData.set(RADIUS, radius);
        level.addFreshEntity(e);
        return e;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(STYLE, 0);
        this.entityData.define(RADIUS, 2.0F);
        this.entityData.define(PROGRESS, 0.0F);
        this.entityData.define(PILLAR, 0.0F);
        this.entityData.define(BURSTING, false);
        this.entityData.define(SKY, false);
    }

    // ------------------------------------------------------------------ control (servidor)

    public void keepAlive() {
        if (!holding) {
            this.keepAlive = 4;
        }
    }

    /** Se queda activo "ticks" ticks más sin que nadie lo mantenga (luego estalla solo). */
    public void holdFor(int ticks) {
        this.holding = true;
        this.keepAlive = ticks;
    }

    public boolean isHolding() {
        return holding;
    }

    public void setRadius(float r) {
        this.entityData.set(RADIUS, r);
    }

    public void setProgress(float p) {
        this.entityData.set(PROGRESS, p);
    }

    public void setPillar(float h) {
        this.entityData.set(PILLAR, h);
    }

    public void setSky(boolean sky) {
        this.entityData.set(SKY, sky);
    }

    public void burst() {
        this.entityData.set(BURSTING, true);
    }

    public void follow(Vec3 pos) {
        this.setPos(pos.x, pos.y, pos.z);
    }

    // ------------------------------------------------------------------ getters

    public Spell style() {
        return Spell.byId(this.entityData.get(STYLE));
    }

    public float radius() {
        return this.entityData.get(RADIUS);
    }

    public float progress() {
        return this.entityData.get(PROGRESS);
    }

    public float pillar() {
        return this.entityData.get(PILLAR);
    }

    public boolean isBursting() {
        return this.entityData.get(BURSTING);
    }

    public boolean isSky() {
        return this.entityData.get(SKY);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        age++;
        if (age == 1) {
            radiusO = radiusC = radius() * 0.2F;
        }
        radiusO = radiusC;
        radiusC += (radius() - radiusC) * 0.3F;

        if (!level().isClientSide) {
            if (!isBursting()) {
                if (--keepAlive <= 0) {
                    burst();
                }
            } else if (++burstAge > BURST_TICKS) {
                discard();
            }
            return;
        }
        if (isBursting()) {
            burstAge++;
        }
        clientParticles();
    }

    private static final Vector3f[] PRIMARY = {
            new Vector3f(0.45F, 0.85F, 1.0F), new Vector3f(0.45F, 1.0F, 0.55F), new Vector3f(1.0F, 0.45F, 0.12F),
            new Vector3f(0.6F, 0.9F, 1.0F), new Vector3f(1.0F, 0.7F, 0.3F), new Vector3f(0.7F, 0.45F, 1.0F)};

    private void clientParticles() {
        float density = StaffConfig.PARTICLE_DENSITY.get().floatValue();
        RandomSource rnd = level().random;
        float r = radiusC;
        Spell s = style();
        ParticleOptions dust = new DustParticleOptions(PRIMARY[s.id()], 1.2F);
        double x = getX();
        double y = getY();
        double z = getZ();
        if (isBursting()) {
            if (burstAge == 1) {
                int n = Math.round(60 * density);
                for (int i = 0; i < n; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    level().addParticle(ParticleTypes.END_ROD, x + Math.cos(a) * r, y + 0.1, z + Math.sin(a) * r,
                            Math.cos(a) * 0.15, 0.05 + rnd.nextDouble() * 0.15, Math.sin(a) * 0.15);
                }
            }
            return;
        }

        // chispas que suben desde el borde del círculo
        int n = Math.max(1, Math.round((2 + r * 0.8F) * density));
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double rr = r * (0.85 + rnd.nextDouble() * 0.15);
            level().addParticle(dust, x + Math.cos(a) * rr, y + 0.05, z + Math.sin(a) * rr, 0, 0.02, 0);
            if (rnd.nextInt(3) == 0) {
                level().addParticle(ParticleTypes.END_ROD, x + Math.cos(a) * rr, y + 0.1, z + Math.sin(a) * rr,
                        0, 0.03 + rnd.nextDouble() * 0.06 * (1 + progress()), 0);
            }
        }

        switch (s) {
            case HEAL -> {
                if (rnd.nextInt(2) == 0) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    double rr = rnd.nextDouble() * r;
                    level().addParticle(ParticleTypes.HAPPY_VILLAGER, x + Math.cos(a) * rr, y + 0.2, z + Math.sin(a) * rr, 0, 0, 0);
                    level().addParticle(ParticleTypes.CHERRY_LEAVES, x + Math.cos(a) * rr, y + 2.5, z + Math.sin(a) * rr, 0, 0, 0);
                }
            }
            case FIREBALL -> {
                double a = rnd.nextDouble() * Math.PI * 2;
                level().addParticle(ParticleTypes.FLAME, x + Math.cos(a) * r, y + 0.05, z + Math.sin(a) * r, 0, 0.04, 0);
            }
            case ICE -> {
                double a = rnd.nextDouble() * Math.PI * 2;
                double rr = rnd.nextDouble() * r;
                level().addParticle(ParticleTypes.SNOWFLAKE, x + Math.cos(a) * rr, y + 0.1, z + Math.sin(a) * rr,
                        0, 0.05, 0);
            }
            case STORM -> stormParticles(rnd, density, x, y, z, r);
            default -> {
            }
        }
    }

    /** Vórtice de nubes, lluvia intensa y arcos eléctricos sobre el círculo de la tormenta. */
    private void stormParticles(RandomSource rnd, float density, double x, double y, double z, float r) {
        if (isSky()) {
            return;
        }
        float p = progress();
        // vórtice de nubes oscuras
        int clouds = Math.round((3 + 10 * p) * density);
        double cloudY = y + 26.0;
        for (int i = 0; i < clouds; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double rr = 3 + rnd.nextDouble() * (r * 1.6 + 6);
            double px = x + Math.cos(a) * rr;
            double pz = z + Math.sin(a) * rr;
            double sp = 0.25 + 0.5 * p;
            level().addParticle(ParticleTypes.LARGE_SMOKE, px, cloudY + rnd.nextGaussian() * 1.5, pz,
                    -Math.sin(a) * sp - Math.cos(a) * 0.05, 0.0, Math.cos(a) * sp - Math.sin(a) * 0.05);
        }
        // lluvia torrencial
        int rain = Math.round((10 + 40 * p) * density);
        for (int i = 0; i < rain; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double rr = Math.sqrt(rnd.nextDouble()) * (r * 1.8 + 8);
            double px = x + Math.cos(a) * rr;
            double pz = z + Math.sin(a) * rr;
            level().addParticle(ParticleTypes.FALLING_WATER, px, y + 6 + rnd.nextDouble() * 14, pz, 0, -1.2, 0);
            if (i % 3 == 0) {
                level().addParticle(ParticleTypes.SPLASH, px, y + 0.1, pz, 0, 0.1, 0);
            }
        }
        // arcos eléctricos del cielo al círculo
        if (rnd.nextFloat() < 0.15F + 0.5F * p) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double rr = rnd.nextDouble() * r;
            double bx = x + Math.cos(a) * rr;
            double bz = z + Math.sin(a) * rr;
            for (double yy = cloudY; yy > y; yy -= 0.8) {
                bx += (rnd.nextDouble() - 0.5) * 1.1;
                bz += (rnd.nextDouble() - 0.5) * 1.1;
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, bx, yy, bz, 0, 0, 0);
            }
        }
        // energía que sube en espiral
        for (int k = 0; k < 2; k++) {
            double a = age * 0.25 + k * Math.PI;
            double rr = r * 0.6;
            level().addParticle(ParticleTypes.END_ROD, x + Math.cos(a) * rr, y + 0.3, z + Math.sin(a) * rr, 0, 0.3 + p * 0.5, 0);
        }
    }

    // ------------------------------------------------------------------ varios

    @Override
    public AABB getBoundingBoxForCulling() {
        float r = radius() + 2.0F;
        return new AABB(getX() - r, getY() - 1.0, getZ() - r, getX() + r, getY() + Math.max(2.0F, pillar()) + 30.0, getZ() + r);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0 * 256.0;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
