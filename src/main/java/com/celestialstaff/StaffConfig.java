package com.celestialstaff;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Archivos generados:
 *  - config/celestialstaff-common.toml  (gameplay, vive en el servidor)
 *  - config/celestialstaff-client.toml  (solo efectos visuales)
 */
public final class StaffConfig {

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    // ---- estallido celestial (habilidad original)
    public static final ForgeConfigSpec.IntValue BLAST_RADIUS;
    public static final ForgeConfigSpec.IntValue CHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue COOLDOWN_TICKS;
    public static final ForgeConfigSpec.BooleanValue DESTROY_BLOCKS;
    public static final ForgeConfigSpec.DoubleValue MAX_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue CENTER_ON_TARGET;
    public static final ForgeConfigSpec.IntValue TARGET_RANGE;
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_VISUALS;

    // ---- maná
    public static final ForgeConfigSpec.DoubleValue MAX_MANA;
    public static final ForgeConfigSpec.DoubleValue MANA_REGEN;
    public static final ForgeConfigSpec.DoubleValue MANA_COST_MULTIPLIER;

    // ---- hechizos
    public static final ForgeConfigSpec.DoubleValue HEAL_AMOUNT;
    public static final ForgeConfigSpec.IntValue HEAL_RADIUS;
    public static final ForgeConfigSpec.DoubleValue FIREBALL_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue FIREBALL_GRIEF;
    public static final ForgeConfigSpec.DoubleValue ICE_DAMAGE;
    public static final ForgeConfigSpec.IntValue ICE_FREEZE_SECONDS;
    public static final ForgeConfigSpec.DoubleValue EARTH_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue EARTH_TAKES_GROUND;
    public static final ForgeConfigSpec.IntValue STORM_RADIUS;
    public static final ForgeConfigSpec.IntValue STORM_CHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue STORM_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue STORM_MAX_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue STORM_DESTROY_BLOCKS;
    public static final ForgeConfigSpec.BooleanValue STORM_CHANGES_WEATHER;
    public static final ForgeConfigSpec.IntValue STORM_RANGE;

    // ---- libros
    public static final ForgeConfigSpec.BooleanValue BOOKS_IN_CHESTS;

    // ---- client
    public static final ForgeConfigSpec.DoubleValue PARTICLE_DENSITY;
    public static final ForgeConfigSpec.BooleanValue SCREEN_SHAKE;
    public static final ForgeConfigSpec.BooleanValue IMPACT_FRAMES;
    public static final ForgeConfigSpec.BooleanValue SHOW_HUD;

    static {
        ForgeConfigSpec.Builder common = new ForgeConfigSpec.Builder();
        common.push("staff");

        BLAST_RADIUS = common
                .comment("Estallido Celestial: radio en bloques. 25 = zona de 50x50 bloques.")
                .defineInRange("blastRadius", 25, 5, 50);
        CHARGE_TICKS = common
                .comment("Estallido Celestial: ticks de carga (20 ticks = 1 segundo).")
                .defineInRange("chargeTicks", 60, 10, 400);
        COOLDOWN_TICKS = common
                .comment("Estallido Celestial: enfriamiento en ticks.")
                .defineInRange("cooldownTicks", 200, 0, 20 * 600);
        DESTROY_BLOCKS = common
                .comment("Estallido Celestial: si es false solo hace daño y efectos, sin destruir bloques.")
                .define("destroyBlocks", true);
        MAX_DAMAGE = common
                .comment("Estallido Celestial: daño en el centro (baja hasta ~40% en el borde). 1 corazón = 2.")
                .defineInRange("maxDamage", 100.0D, 0.0D, 10000.0D);
        CENTER_ON_TARGET = common
                .comment("Estallido Celestial: false = sale desde ti. true = explota donde estés mirando.")
                .define("centerOnTarget", false);
        TARGET_RANGE = common
                .comment("Alcance máximo (bloques) si centerOnTarget = true.")
                .defineInRange("targetRange", 48, 5, 128);
        LIGHTNING_VISUALS = common
                .comment("Rayos decorativos (sin fuego ni daño) durante las explosiones grandes.")
                .define("lightningVisuals", true);
        common.pop();

        common.push("mana");
        MAX_MANA = common.comment("Maná máximo del jugador.")
                .defineInRange("maxMana", 100.0D, 10.0D, 10000.0D);
        MANA_REGEN = common.comment("Maná que se recupera por segundo.")
                .defineInRange("manaRegenPerSecond", 4.0D, 0.0D, 1000.0D);
        MANA_COST_MULTIPLIER = common.comment("Multiplicador del coste de maná de todos los hechizos (0 = gratis).")
                .defineInRange("manaCostMultiplier", 1.0D, 0.0D, 10.0D);
        common.pop();

        common.push("spells");
        HEAL_AMOUNT = common.comment("Sanación: vida curada (2 = 1 corazón).")
                .defineInRange("healAmount", 16.0D, 1.0D, 1000.0D);
        HEAL_RADIUS = common.comment("Sanación: radio en el que también se cura a aliados (jugadores y mascotas).")
                .defineInRange("healRadius", 6, 0, 32);
        FIREBALL_DAMAGE = common.comment("Bola de fuego: daño extra por quemadura con la carga completa.")
                .defineInRange("fireballDamage", 14.0D, 0.0D, 1000.0D);
        FIREBALL_GRIEF = common.comment("Bola de fuego: rompe bloques, deja fuego y suelo quemado (magma).")
                .define("fireballGrief", true);
        ICE_DAMAGE = common.comment("Picos de hielo: daño de cada pico.")
                .defineInRange("iceDamage", 6.0D, 0.0D, 1000.0D);
        ICE_FREEZE_SECONDS = common.comment("Picos de hielo: segundos que quedan congelados los enemigos (carga completa).")
                .defineInRange("iceFreezeSeconds", 5, 1, 60);
        EARTH_DAMAGE = common.comment("Lanza de tierra: daño al impactar (12 = 6 corazones, ignora armadura).")
                .defineInRange("earthDamage", 12.0D, 0.0D, 1000.0D);
        EARTH_TAKES_GROUND = common.comment("Lanza de tierra: arranca de verdad un trozo del suelo (deja un hoyo).")
                .define("earthTakesGround", true);
        STORM_RADIUS = common.comment("Tormenta del Juicio: radio de la explosión. 75 = zona de 150x150 bloques.")
                .defineInRange("stormRadius", 75, 10, 100);
        STORM_CHARGE_TICKS = common.comment("Tormenta del Juicio: ticks para la carga completa.")
                .defineInRange("stormChargeTicks", 200, 40, 1200);
        STORM_COOLDOWN_TICKS = common.comment("Tormenta del Juicio: enfriamiento en ticks.")
                .defineInRange("stormCooldownTicks", 600, 0, 20 * 3600);
        STORM_MAX_DAMAGE = common.comment("Tormenta del Juicio: daño en el centro de la explosión.")
                .defineInRange("stormMaxDamage", 150.0D, 0.0D, 10000.0D);
        STORM_DESTROY_BLOCKS = common.comment("Tormenta del Juicio: la explosión destruye bloques (cráter de 150x150).")
                .define("stormDestroyBlocks", true);
        STORM_CHANGES_WEATHER = common.comment("Tormenta del Juicio: cargarla pone el clima en tormenta.")
                .define("stormChangesWeather", true);
        STORM_RANGE = common.comment("Tormenta del Juicio: distancia máxima a la que se puede apuntar el círculo.")
                .defineInRange("stormRange", 64, 8, 160);
        BOOKS_IN_CHESTS = common.comment("Los libros de hechizos aparecen en cofres de estructuras.")
                .define("booksInChests", true);
        common.pop();
        COMMON_SPEC = common.build();

        ForgeConfigSpec.Builder client = new ForgeConfigSpec.Builder();
        client.push("effects");
        PARTICLE_DENSITY = client
                .comment("Multiplicador de partículas. Baja este valor (0.3) si te va lento.")
                .defineInRange("particleDensity", 1.0D, 0.1D, 2.0D);
        SCREEN_SHAKE = client
                .comment("Temblor de cámara y golpe de FOV con las explosiones.")
                .define("screenShake", true);
        IMPACT_FRAMES = client
                .comment("Impact frames estilo anime (destellos e inversión de color). Desactívalo si eres fotosensible.")
                .define("impactFrames", true);
        SHOW_HUD = client
                .comment("Muestra el hechizo elegido y la barra de maná al sostener el báculo.")
                .define("showHud", true);
        client.pop();
        CLIENT_SPEC = client.build();
    }

    private StaffConfig() {
    }
}
