package com.celestialstaff.spell;

import com.celestialstaff.StaffConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Hechizos del báculo. El orden es el orden de la rueda (empieza arriba y va en sentido horario).
 * El ordinal se guarda en el báculo y se usa como "estilo" de los círculos mágicos.
 */
public enum Spell {
    CELESTIAL("celestial", 0x6CD8FF, SpellRarity.MYTHIC, 70, true),
    HEAL("heal", 0x7CFF9A, SpellRarity.UNCOMMON, 20, false),
    FIREBALL("fire", 0xFF7A2E, SpellRarity.RARE, 25, false),
    ICE("ice", 0x9EE6FF, SpellRarity.RARE, 25, false),
    EARTH("earth", 0xE0A550, SpellRarity.EPIC, 30, false),
    STORM("storm", 0xB07CFF, SpellRarity.LEGENDARY, 100, false);

    public static final Spell[] VALUES = values();

    private final String key;
    private final int color;
    private final SpellRarity rarity;
    private final int manaCost;
    private final boolean innate;

    Spell(String key, int color, SpellRarity rarity, int manaCost, boolean innate) {
        this.key = key;
        this.color = color;
        this.rarity = rarity;
        this.manaCost = manaCost;
        this.innate = innate;
    }

    public static Spell byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : CELESTIAL;
    }

    public int id() {
        return ordinal();
    }

    public String key() {
        return key;
    }

    public int color() {
        return color;
    }

    public SpellRarity rarity() {
        return rarity;
    }

    public int manaCost() {
        return manaCost;
    }

    /** Viene aprendido con el báculo (no necesita libro). */
    public boolean innate() {
        return innate;
    }

    public int bit() {
        return 1 << ordinal();
    }

    /** Ticks para la carga completa. */
    public int fullChargeTicks() {
        return switch (this) {
            case CELESTIAL -> StaffConfig.CHARGE_TICKS.get();
            case HEAL -> 24;
            case FIREBALL -> 50;
            case ICE -> 30;
            case EARTH -> 45;
            case STORM -> StaffConfig.STORM_CHARGE_TICKS.get();
        };
    }

    /** Ticks mínimos para que el hechizo salga al soltar (si no, se apaga). */
    public int minChargeTicks() {
        return switch (this) {
            case CELESTIAL, HEAL, EARTH -> fullChargeTicks();
            case FIREBALL, ICE -> 8;
            case STORM -> Math.round(fullChargeTicks() * 0.4F);
        };
    }

    public int cooldownTicks() {
        return switch (this) {
            case CELESTIAL -> StaffConfig.COOLDOWN_TICKS.get();
            case HEAL -> 160;
            case FIREBALL -> 50;
            case ICE -> 90;
            case EARTH -> 70;
            case STORM -> StaffConfig.STORM_COOLDOWN_TICKS.get();
        };
    }

    public MutableComponent displayName() {
        return Component.translatable("spell.celestialstaff." + key).withStyle(s -> s.withColor(color));
    }

    public MutableComponent description() {
        return Component.translatable("spell.celestialstaff." + key + ".desc");
    }
}
