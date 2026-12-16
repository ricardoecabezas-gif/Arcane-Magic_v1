package com.celestialstaff.entity;

import com.celestialstaff.ModEntities;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Pico de hielo que brota del suelo (visual). El daño y la congelación los aplica SpellCasting. */
public class IceSpikeEntity extends Entity {

    private static final EntityDataAccessor<Float> HEIGHT =
            SynchedEntityData.defineId(IceSpikeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TILT_X =
            SynchedEntityData.defineId(IceSpikeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TILT_Z =
            SynchedEntityData.defineId(IceSpikeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE =
            SynchedEntityData.defineId(IceSpikeEntity.class, EntityDataSerializers.INT);

    public static final int RISE_TICKS = 4;
    public static final int SHATTER_TICKS = 6;

    public int age;

    public IceSpikeEntity(EntityType<? extends IceSpikeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public static IceSpikeEntity spawn(ServerLevel level, double x, double y, double z, float height, int life) {
        IceSpikeEntity e = new IceSpikeEntity(ModEntities.ICE_SPIKE.get(), level);
        RandomSource rnd = level.random;
        e.setPos(x, y, z);
        e.entityData.set(HEIGHT, height);
        e.entityData.set(TILT_X, (rnd.nextFloat() - 0.5F) * 36.0F);
        e.entityData.set(TILT_Z, (rnd.nextFloat() - 0.5F) * 36.0F);
        e.entityData.set(LIFE, life);
        level.addFreshEntity(e);
        return e;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(HEIGHT, 2.0F);
        this.entityData.define(TILT_X, 0.0F);
        this.entityData.define(TILT_Z, 0.0F);
        this.entityData.define(LIFE, 60);
    }

    public float height() {
        return this.entityData.get(HEIGHT);
    }

    public float tiltX() {
        return this.entityData.get(TILT_X);
    }

    public float tiltZ() {
        return this.entityData.get(TILT_Z);
    }

    public int life() {
        return this.entityData.get(LIFE);
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        if (level().isClientSide) {
            RandomSource rnd = level().random;
            if (age == 1) {
                BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
                for (int i = 0; i < 14; i++) {
                    level().addParticle(i % 2 == 0 ? ice : ParticleTypes.SNOWFLAKE,
                            getX() + rnd.nextGaussian() * 0.4, getY() + 0.2, getZ() + rnd.nextGaussian() * 0.4,
                            rnd.nextGaussian() * 0.15, 0.25 + rnd.nextDouble() * 0.3, rnd.nextGaussian() * 0.15);
                }
            }
            if (rnd.nextInt(8) == 0) {
                level().addParticle(ParticleTypes.SNOWFLAKE, getX() + rnd.nextGaussian() * 0.3,
                        getY() + rnd.nextDouble() * height(), getZ() + rnd.nextGaussian() * 0.3, 0, 0.01, 0);
            }
            if (age == life() - SHATTER_TICKS) {
                BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState());
                for (int i = 0; i < 18; i++) {
                    level().addParticle(ice, getX() + rnd.nextGaussian() * 0.3, getY() + rnd.nextDouble() * height(),
                            getZ() + rnd.nextGaussian() * 0.3, 0, 0, 0);
                }
            }
        } else if (age >= life()) {
            discard();
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.0, height() + 1.0, 1.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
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
