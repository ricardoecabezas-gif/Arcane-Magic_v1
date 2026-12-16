package com.celestialstaff;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, CelestialStaffMod.MODID);

    // báculo / estallido celestial
    public static final RegistryObject<SoundEvent> STAFF_BLAST = register("staff_blast");
    public static final RegistryObject<SoundEvent> STAFF_HUM = register("staff_hum");
    public static final RegistryObject<SoundEvent> STAFF_PULSE = register("staff_pulse");
    public static final RegistryObject<SoundEvent> STAFF_READY = register("staff_ready");
    public static final RegistryObject<SoundEvent> STAFF_FIZZLE = register("staff_fizzle");

    // rueda / libros
    public static final RegistryObject<SoundEvent> WHEEL_OPEN = register("wheel_open");
    public static final RegistryObject<SoundEvent> WHEEL_TICK = register("wheel_tick");
    public static final RegistryObject<SoundEvent> WHEEL_SELECT = register("wheel_select");
    public static final RegistryObject<SoundEvent> SPELL_DENY = register("spell_deny");
    public static final RegistryObject<SoundEvent> SPELL_LEARN = register("spell_learn");

    // hechizos
    public static final RegistryObject<SoundEvent> HEAL_CAST = register("heal_cast");
    public static final RegistryObject<SoundEvent> FIRE_CHARGE = register("fire_charge");
    public static final RegistryObject<SoundEvent> FIRE_LAUNCH = register("fire_launch");
    public static final RegistryObject<SoundEvent> FIRE_EXPLODE = register("fire_explode");
    public static final RegistryObject<SoundEvent> ICE_CAST = register("ice_cast");
    public static final RegistryObject<SoundEvent> ICE_SPIKE = register("ice_spike");
    public static final RegistryObject<SoundEvent> ICE_SHATTER = register("ice_shatter");
    public static final RegistryObject<SoundEvent> EARTH_RUMBLE = register("earth_rumble");
    public static final RegistryObject<SoundEvent> EARTH_SPIN = register("earth_spin");
    public static final RegistryObject<SoundEvent> EARTH_LAUNCH = register("earth_launch");
    public static final RegistryObject<SoundEvent> IMPACT_HIT = register("impact_hit");
    public static final RegistryObject<SoundEvent> STORM_CHARGE = register("storm_charge");
    /** "Crimson Moon": suena en el impact frame de la Tormenta del Juicio. */
    public static final RegistryObject<SoundEvent> STORM_IMPACT = register("storm_impact");
    /** Explosión de Megumin (recortada desde el segundo 7). */
    public static final RegistryObject<SoundEvent> STORM_EXPLOSION = register("storm_explosion");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name,
                () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(CelestialStaffMod.MODID, name)));
    }

    private ModSounds() {
    }
}
