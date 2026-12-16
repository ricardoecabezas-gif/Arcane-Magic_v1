package com.celestialstaff.entity;

import com.celestialstaff.ModEntities;
import com.celestialstaff.ModSounds;
import com.celestialstaff.StaffConfig;
import com.celestialstaff.network.FxPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/**
 * Bola de fuego del báculo. Mientras se carga flota sobre la cabeza del jugador y crece;
 * al soltar sale disparada y al chocar explota dejando fuego y suelo quemado (magma).
 */
public class FireballSpellEntity extends Projectile {

    private static final EntityDataAccessor<Boolean> FLYING =
            SynchedEntityData.defineId(FireballSpellEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> CHARGE =
            SynchedEntityData.defineId(FireballSpellEntity.class, EntityDataSerializers.FLOAT);

    private static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(1.0F, 0.45F, 0.08F), 1.6F);
    private static final DustParticleOptions CORE = new DustParticleOptions(new Vector3f(1.0F, 0.9F, 0.5F), 1.2F);

    private int keepAlive = 6;
    private int flyTicks;
    public int age;

    public FireballSpellEntity(EntityType<? extends FireballSpellEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public static FireballSpellEntity spawn(ServerLevel level, Player owner) {
        FireballSpellEntity e = new FireballSpellEntity(ModEntities.FIREBALL.get(), level);
        e.setOwner(owner);
        e.hold(owner, 0.0F);
        level.addFreshEntity(e);
        return e;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(FLYING, false);
        this.entityData.define(CHARGE, 0.0F);
    }

    public boolean isFlying() {
        return this.entityData.get(FLYING);
    }

    public float charge() {
        return this.entityData.get(CHARGE);
    }

    /** Tamaño visual en bloques (radio). */
    public float visualRadius() {
        return 0.35F + 1.25F * charge();
    }

    // ------------------------------------------------------------------ control

    public void hold(Player owner, float charge) {
        this.keepAlive = 4;
        this.entityData.set(CHARGE, charge);
        this.setPos(owner.getX(), owner.getY() + owner.getBbHeight() + 0.8 + charge * 1.3, owner.getZ());
        this.setDeltaMovement(Vec3.ZERO);
    }

    public void launch(Vec3 dir) {
        this.entityData.set(FLYING, true);
        float speed = 1.1F + 0.5F * (1.0F - charge());
        this.setDeltaMovement(dir.normalize().scale(speed));
        this.hasImpulse = true;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        age++;
        if (!isFlying()) {
            if (level().isClientSide) {
                holdParticles();
            } else if (--keepAlive < 0) {
                fizzle();
            }
            return;
        }

        if (!level().isClientSide) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                this.onHit(hit);
                return;
            }
            if (++flyTicks > 120 || isInWater()) {
                explode();
                return;
            }
        } else {
            flyParticles();
        }
        Vec3 v = getDeltaMovement();
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && target != getOwner();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide && isAlive()) {
            if (result.getType() != HitResult.Type.MISS) {
                Vec3 at = result.getLocation();
                setPos(at.x, at.y, at.z);
            }
            explode();
        }
    }

    private void fizzle() {
        if (level() instanceof ServerLevel sl) {
            FxPacket.send(sl, getX(), getY(), getZ(), 64, new FxPacket(FxPacket.FIZZLE, getX(), getY(), getZ(), 1.0F, 2));
        }
        discard();
    }

    // ------------------------------------------------------------------ explosión

    private void explode() {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        float c = charge();
        double x = getX();
        double y = getY();
        double z = getZ();
        Entity owner = getOwner();
        boolean grief = StaffConfig.FIREBALL_GRIEF.get();

        float power = 1.8F + 2.7F * c;
        level.explode(this, x, y, z, power, grief, grief ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);

        float radius = 2.5F + 3.5F * c;

        // quemadura extra a las entidades cercanas
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, new AABB(x, y, z, x, y, z).inflate(radius),
                e -> e.isAlive() && e != owner);
        float dmg = (float) (StaffConfig.FIREBALL_DAMAGE.get() * (0.35 + 0.65 * c));
        for (LivingEntity e : list) {
            double d = e.distanceToSqr(x, y, z);
            if (d > radius * radius) {
                continue;
            }
            e.setSecondsOnFire(6 + Math.round(6 * c));
            e.hurt(fireSource(level, owner), dmg * (float) (1.0 - Math.sqrt(d) / radius * 0.5));
        }

        if (grief) {
            scorch(level, x, y, z, radius);
        }

        level.playSound(null, x, y, z, ModSounds.FIRE_EXPLODE.get(), SoundSource.PLAYERS, 3.5F + 3.0F * c, 1.0F - 0.2F * c);
        FxPacket.send(level, x, y, z, 128, new FxPacket(FxPacket.FIRE_EXPLODE, x, y, z, radius, Math.round(c * 100)));
        discard();
    }

    private DamageSource fireSource(ServerLevel level, Entity owner) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(DamageTypes.FIREBALL), this, owner);
    }

    /** Suelo quemado: tierra gruesa, magma ("quemaduras" que hacen daño) y fuego encima. */
    private static void scorch(ServerLevel level, double cx, double cy, double cz, float radius) {
        RandomSource rnd = level.random;
        int r = Mth.ceil(radius);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double h2 = dx * dx + dz * dz;
                if (h2 > radius * radius) {
                    continue;
                }
                int x = Mth.floor(cx) + dx;
                int z = Mth.floor(cz) + dz;
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (Math.abs(top - cy) > 5) {
                    continue;
                }
                pos.set(x, top, z);
                BlockState ground = level.getBlockState(pos);
                if (ground.hasBlockEntity() || ground.getDestroySpeed(level, pos) < 0 || !ground.getFluidState().isEmpty()) {
                    continue;
                }
                double edge = Math.sqrt(h2) / radius;
                float roll = rnd.nextFloat();
                boolean soil = ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.BASE_STONE_OVERWORLD)
                        || ground.is(Blocks.GRAVEL);
                if (soil) {
                    if (roll < 0.30F * (1.0 - edge * 0.6)) {
                        level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                    } else if (roll < 0.75F) {
                        level.setBlock(pos, (rnd.nextBoolean() ? Blocks.COARSE_DIRT : Blocks.BLACKSTONE).defaultBlockState(),
                                Block.UPDATE_ALL);
                    }
                }
                BlockPos above = pos.above();
                if (rnd.nextFloat() < 0.45F && level.getBlockState(above).isAir()) {
                    level.setBlock(above, BaseFireBlock.getState(level, above), Block.UPDATE_ALL);
                }
            }
        }
    }

    // ------------------------------------------------------------------ partículas (cliente)

    private void holdParticles() {
        RandomSource rnd = level().random;
        float density = StaffConfig.PARTICLE_DENSITY.get().floatValue();
        float r = visualRadius();
        int n = Math.round((3 + 10 * charge()) * density);
        for (int i = 0; i < n; i++) {
            double[] v = unit(rnd);
            double d = r * (1.4 + rnd.nextDouble() * 2.2);
            // llamas absorbidas hacia el orbe
            level().addParticle(ParticleTypes.FLAME, getX() + v[0] * d, getY() + v[1] * d, getZ() + v[2] * d,
                    -v[0] * d * 0.12, -v[1] * d * 0.12, -v[2] * d * 0.12);
        }
        for (int i = 0; i < Math.round(4 * density); i++) {
            double[] v = unit(rnd);
            level().addParticle(i % 2 == 0 ? EMBER : CORE, getX() + v[0] * r * 0.9, getY() + v[1] * r * 0.9,
                    getZ() + v[2] * r * 0.9, 0, 0.02, 0);
        }
        // anillo de fuego que gira alrededor del orbe
        int ring = Math.round(6 * density);
        for (int i = 0; i < ring; i++) {
            double a = age * 0.35 + i * Math.PI * 2 / ring;
            level().addParticle(ParticleTypes.SMALL_FLAME, getX() + Math.cos(a) * r * 1.5, getY() + Math.sin(age * 0.2) * 0.2,
                    getZ() + Math.sin(a) * r * 1.5, 0, 0, 0);
        }
        if (rnd.nextInt(6) == 0) {
            level().addParticle(ParticleTypes.LAVA, getX(), getY(), getZ(), 0, 0, 0);
        }
    }

    private void flyParticles() {
        RandomSource rnd = level().random;
        float density = StaffConfig.PARTICLE_DENSITY.get().floatValue();
        float r = visualRadius();
        Vec3 v = getDeltaMovement();
        int n = Math.round((6 + 12 * charge()) * density);
        for (int i = 0; i < n; i++) {
            double t = rnd.nextDouble();
            double px = getX() - v.x * t + rnd.nextGaussian() * r * 0.4;
            double py = getY() - v.y * t + rnd.nextGaussian() * r * 0.4;
            double pz = getZ() - v.z * t + rnd.nextGaussian() * r * 0.4;
            level().addParticle(i % 3 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, px, py, pz,
                    -v.x * 0.1, 0.02, -v.z * 0.1);
        }
        level().addParticle(EMBER, getX(), getY(), getZ(), 0, 0, 0);
    }

    private static double[] unit(RandomSource rnd) {
        double theta = rnd.nextDouble() * Math.PI * 2;
        double yy = rnd.nextDouble() * 2 - 1;
        double ring = Math.sqrt(1 - yy * yy);
        return new double[]{Math.cos(theta) * ring, yy, Math.sin(theta) * ring};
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
    public boolean isOnFire() {
        return false;
    }
}
