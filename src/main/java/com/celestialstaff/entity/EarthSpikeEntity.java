package com.celestialstaff.entity;

import com.celestialstaff.ModEntities;
import com.celestialstaff.ModSounds;
import com.celestialstaff.StaffConfig;
import com.celestialstaff.network.FxPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lanza de tierra: un trozo del suelo sale frente al jugador, gira cada vez más rápido,
 * se transforma en un pico puntiagudo y al soltar se lanza (12 de daño = 6 corazones).
 */
public class EarthSpikeEntity extends Projectile {

    public static final int HOLD = 0;
    public static final int FLY = 1;
    public static final int CRUMBLE = 2;

    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(EarthSpikeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> PROGRESS =
            SynchedEntityData.defineId(EarthSpikeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<BlockState> BLOCK =
            SynchedEntityData.defineId(EarthSpikeEntity.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Rotations> DIR =
            SynchedEntityData.defineId(EarthSpikeEntity.class, EntityDataSerializers.ROTATIONS);

    private Vec3 anchor = Vec3.ZERO;
    private int keepAlive = 6;
    private int flyTicks;
    private int crumbleTicks;
    public int age;

    // giro (solo cliente)
    public float spin;
    public float spinO;
    private float spinSpeed;

    public EarthSpikeEntity(EntityType<? extends EarthSpikeEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    /** Arranca un trozo de suelo frente al jugador. */
    public static EarthSpikeEntity spawn(ServerLevel level, Player owner) {
        Vec3 look = owner.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 front = owner.position().add(flat.scale(2.8));

        // buscar el suelo frente al jugador
        BlockPos base = BlockPos.containing(front.x, owner.getY() + 2, front.z);
        BlockState sample = Blocks.DIRT.defaultBlockState();
        BlockPos ground = null;
        for (int i = 0; i < 7; i++) {
            BlockPos p = base.below(i);
            BlockState st = level.getBlockState(p);
            if (!st.isAir() && st.isSolidRender(level, p)) {
                ground = p;
                sample = st;
                break;
            }
        }
        if (sample.hasBlockEntity() || sample.getRenderShape() != RenderShape.MODEL
                || (ground != null && sample.getDestroySpeed(level, ground) < 0)) {
            sample = Blocks.STONE.defaultBlockState();
        }
        double groundY = ground != null ? ground.getY() + 1.0 : owner.getY();

        if (ground != null && StaffConfig.EARTH_TAKES_GROUND.get()) {
            ripGround(level, ground);
        }

        EarthSpikeEntity e = new EarthSpikeEntity(ModEntities.EARTH_SPIKE.get(), level);
        e.setOwner(owner);
        e.anchor = new Vec3(front.x, groundY - 0.6, front.z);
        e.setPos(e.anchor.x, e.anchor.y, e.anchor.z);
        e.entityData.set(BLOCK, sample);
        level.addFreshEntity(e);
        level.playSound(null, front.x, groundY, front.z, ModSounds.EARTH_RUMBLE.get(), SoundSource.PLAYERS, 1.6F, 1.0F);
        return e;
    }

    /** Quita un "+" de bloques de la superficie (el trozo de suelo que sale volando). */
    private static void ripGround(ServerLevel level, BlockPos center) {
        int[][] offs = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] o : offs) {
            BlockPos p = center.offset(o[0], 0, o[1]);
            BlockState st = level.getBlockState(p);
            float hardness = st.getDestroySpeed(level, p);
            if (st.isAir() || st.hasBlockEntity() || hardness < 0 || hardness > 10 || !st.getFluidState().isEmpty()) {
                continue;
            }
            if (!level.getBlockState(p.above()).isAir()) {
                continue;
            }
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(STATE, HOLD);
        this.entityData.define(PROGRESS, 0.0F);
        this.entityData.define(BLOCK, Blocks.DIRT.defaultBlockState());
        this.entityData.define(DIR, new Rotations(0, 1, 0));
    }

    public int state() {
        return this.entityData.get(STATE);
    }

    public float progress() {
        return this.entityData.get(PROGRESS);
    }

    public BlockState block() {
        return this.entityData.get(BLOCK);
    }

    public Vec3 direction() {
        Rotations r = this.entityData.get(DIR);
        return new Vec3(r.getX(), r.getY(), r.getZ());
    }

    /** 0 = trozo de tierra, 1 = pico completo. */
    public float morph() {
        if (state() != HOLD) {
            return 1.0F;
        }
        return Mth.clamp((progress() - 0.45F) / 0.55F, 0.0F, 1.0F);
    }

    // ------------------------------------------------------------------ control (servidor)

    public void hold(float progress) {
        this.keepAlive = 4;
        this.entityData.set(PROGRESS, progress);
        double rise = Math.min(1.0, progress / 0.35) * 2.3;
        double bob = Math.sin(age * 0.3) * 0.08 * progress;
        this.setPos(anchor.x, anchor.y + rise + bob, anchor.z);
    }

    public void launch(Vec3 dir) {
        Vec3 d = dir.normalize();
        this.entityData.set(DIR, new Rotations((float) d.x, (float) d.y, (float) d.z));
        this.entityData.set(STATE, FLY);
        this.setDeltaMovement(d.scale(2.4));
        this.hasImpulse = true;
    }

    public void crumble() {
        if (state() != CRUMBLE) {
            this.entityData.set(STATE, CRUMBLE);
            this.setDeltaMovement(0, -0.1, 0);
            if (level() instanceof ServerLevel sl) {
                sl.playSound(null, getX(), getY(), getZ(), Blocks.GRAVEL.defaultBlockState().getSoundType().getBreakSound(),
                        SoundSource.PLAYERS, 1.2F, 0.7F);
            }
        }
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        age++;
        int st = state();
        if (level().isClientSide) {
            clientTick(st);
        }

        if (st == HOLD) {
            if (!level().isClientSide && --keepAlive < 0) {
                crumble();
            }
            return;
        }
        if (st == CRUMBLE) {
            if (!level().isClientSide && ++crumbleTicks > 6) {
                discard();
            }
            return;
        }

        // vuelo
        if (!level().isClientSide) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                this.onHit(hit);
                return;
            }
            if (++flyTicks > 80) {
                shatter(false);
                return;
            }
        }
        Vec3 v = getDeltaMovement();
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
    }

    private void clientTick(int st) {
        spinO = spin;
        float target = switch (st) {
            case HOLD -> 4.0F + 46.0F * progress();
            case FLY -> 55.0F;
            default -> 0.0F;
        };
        spinSpeed += (target - spinSpeed) * 0.2F;
        spin += spinSpeed;

        RandomSource rnd = level().random;
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, block());
        float density = StaffConfig.PARTICLE_DENSITY.get().floatValue();
        if (st == HOLD) {
            float p = progress();
            // tierra que se desprende mientras gira
            for (int i = 0; i < Math.round((1 + 5 * p) * density); i++) {
                double a = rnd.nextDouble() * Math.PI * 2;
                double r = 0.7 + rnd.nextDouble() * 0.4;
                level().addParticle(dust, getX() + Math.cos(a) * r, getY() + rnd.nextDouble() * 1.4 - 0.4,
                        getZ() + Math.sin(a) * r, -Math.sin(a) * 0.3 * p, 0.05, Math.cos(a) * 0.3 * p);
            }
            if (p > 0.45F && rnd.nextInt(2) == 0) {
                // anillo de viento por el giro
                for (int i = 0; i < 6; i++) {
                    double a = spin * 0.05 + i * Math.PI / 3;
                    level().addParticle(ParticleTypes.CLOUD, getX() + Math.cos(a) * 1.3, getY() + 0.4,
                            getZ() + Math.sin(a) * 1.3, -Math.sin(a) * 0.15, 0.0, Math.cos(a) * 0.15);
                }
            }
            if (age < 12) {
                for (int i = 0; i < 6; i++) {
                    level().addParticle(dust, getX() + rnd.nextGaussian() * 0.8, getY() - 0.2,
                            getZ() + rnd.nextGaussian() * 0.8, 0, 0.3, 0);
                }
            }
        } else if (st == FLY) {
            Vec3 v = getDeltaMovement();
            for (int i = 0; i < Math.round(5 * density); i++) {
                double t = rnd.nextDouble();
                level().addParticle(i % 2 == 0 ? dust : ParticleTypes.CLOUD,
                        getX() - v.x * t + rnd.nextGaussian() * 0.2, getY() - v.y * t + rnd.nextGaussian() * 0.2,
                        getZ() - v.z * t + rnd.nextGaussian() * 0.2, 0, 0, 0);
            }
        } else {
            for (int i = 0; i < 12; i++) {
                level().addParticle(dust, getX() + rnd.nextGaussian() * 0.5, getY() + rnd.nextGaussian() * 0.5,
                        getZ() + rnd.nextGaussian() * 0.5, 0, -0.1, 0);
            }
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && target != getOwner();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity owner = getOwner();
        float dmg = StaffConfig.EARTH_DAMAGE.get().floatValue();
        target.hurt(level().damageSources().indirectMagic(this, owner), dmg);
        if (target instanceof LivingEntity living) {
            Vec3 d = getDeltaMovement().normalize();
            living.knockback(1.6, -d.x, -d.z);
        }
        setPos(result.getLocation().x, result.getLocation().y, result.getLocation().z);
        shatter(true);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        Vec3 at = result.getLocation();
        setPos(at.x, at.y, at.z);
        shatter(false);
    }

    private void shatter(boolean hitEntity) {
        if (!(level() instanceof ServerLevel sl) || !isAlive()) {
            return;
        }
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.IMPACT_HIT.get(), SoundSource.PLAYERS,
                hitEntity ? 2.5F : 1.6F, hitEntity ? 1.0F : 1.2F);
        sl.playSound(null, getX(), getY(), getZ(), block().getSoundType().getBreakSound(), SoundSource.PLAYERS, 2.0F, 0.6F);
        FxPacket.send(sl, getX(), getY(), getZ(), 96, new FxPacket(FxPacket.EARTH_HIT, getX(), getY(), getZ(),
                hitEntity ? 1.0F : 0.0F, Block.getId(block())));
        discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160.0 * 160.0;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
    }
}
