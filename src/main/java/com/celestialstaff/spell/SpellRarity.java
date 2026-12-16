package com.celestialstaff.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Rarezas de los hechizos (se muestran en la rueda, en los libros y en el tooltip). */
public enum SpellRarity {
    COMMON("common", 0xD8D8D8),
    UNCOMMON("uncommon", 0x6CFF7C),
    RARE("rare", 0x55B8FF),
    EPIC("epic", 0xC77DFF),
    LEGENDARY("legendary", 0xFFB830),
    MYTHIC("mythic", 0xFF4F6E);

    private final String key;
    private final int color;

    SpellRarity(String key, int color) {
        this.key = key;
        this.color = color;
    }

    public int color() {
        return color;
    }

    public MutableComponent displayName() {
        return Component.translatable("rarity.celestialstaff." + key).withStyle(s -> s.withColor(color));
    }
}
