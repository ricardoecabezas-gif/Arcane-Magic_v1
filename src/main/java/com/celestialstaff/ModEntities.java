package com.celestialstaff;

import com.celestialstaff.entity.EarthSpikeEntity;
import com.celestialstaff.entity.FireballSpellEntity;
import com.celestialstaff.entity.IceSpikeEntity;
import com.celestialstaff.entity.MagicCircleEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, CelestialStaffMod.MODID);

    public static final RegistryObject<EntityType<MagicCircleEntity>> MAGIC_CIRCLE = ENTITIES.register("magic_circle",
            () -> EntityType.Builder.<MagicCircleEntity>of(MagicCircleEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.1F).clientTrackingRange(12).updateInterval(1).noSave().fireImmune()
                    .build(CelestialStaffMod.MODID + ":magic_circle"));

    public static final RegistryObject<EntityType<FireballSpellEntity>> FIREBALL = ENTITIES.register("spell_fireball",
            () -> EntityType.Builder.<FireballSpellEntity>of(FireballSpellEntity::new, MobCategory.MISC)
                    .sized(0.8F, 0.8F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune()
                    .build(CelestialStaffMod.MODID + ":spell_fireball"));

    public static final RegistryObject<EntityType<EarthSpikeEntity>> EARTH_SPIKE = ENTITIES.register("earth_spike",
            () -> EntityType.Builder.<EarthSpikeEntity>of(EarthSpikeEntity::new, MobCategory.MISC)
                    .sized(0.9F, 0.9F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune()
                    .build(CelestialStaffMod.MODID + ":earth_spike"));

    public static final RegistryObject<EntityType<IceSpikeEntity>> ICE_SPIKE = ENTITIES.register("ice_spike",
            () -> EntityType.Builder.<IceSpikeEntity>of(IceSpikeEntity::new, MobCategory.MISC)
                    .sized(0.6F, 0.6F).clientTrackingRange(8).updateInterval(20).noSave().fireImmune()
                    .build(CelestialStaffMod.MODID + ":ice_spike"));

    private ModEntities() {
    }
}
