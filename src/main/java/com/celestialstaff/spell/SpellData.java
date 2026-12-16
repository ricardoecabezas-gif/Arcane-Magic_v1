package com.celestialstaff.spell;

import com.celestialstaff.StaffConfig;
import com.celestialstaff.network.ModNetwork;
import com.celestialstaff.network.SyncSpellsPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.PacketDistributor;

/**
 * Datos de hechizos del jugador. Se guardan en los datos persistentes del jugador
 * (sobreviven a la muerte y a cambiar de dimensión). En el cliente se lee ClientSpellCache.
 */
public final class SpellData {

    private static final String ROOT = "celestialstaff";
    private static final String UNLOCKED = "Unlocked";
    private static final String MANA = "Mana";
    private static final String COOLDOWNS = "Cooldowns";
    private static final String INIT = "Init";

    private SpellData() {
    }

    public static CompoundTag tag(Player player) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted;
        if (data.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        } else {
            persisted = new CompoundTag();
            data.put(Player.PERSISTED_NBT_TAG, persisted);
        }
        CompoundTag root;
        if (persisted.contains(ROOT, Tag.TAG_COMPOUND)) {
            root = persisted.getCompound(ROOT);
        } else {
            root = new CompoundTag();
            persisted.put(ROOT, root);
        }
        if (!root.getBoolean(INIT)) {
            int mask = 0;
            for (Spell s : Spell.VALUES) {
                if (s.innate()) {
                    mask |= s.bit();
                }
            }
            root.putInt(UNLOCKED, mask);
            root.putFloat(MANA, maxMana());
            root.putBoolean(INIT, true);
        }
        return root;
    }

    public static float maxMana() {
        return StaffConfig.MAX_MANA.get().floatValue();
    }

    // ------------------------------------------------------------------ aprendidos

    public static boolean isUnlocked(Player player, Spell spell) {
        if (player.level().isClientSide) {
            return ClientSpellCache.isUnlocked(spell);
        }
        return (tag(player).getInt(UNLOCKED) & spell.bit()) != 0;
    }

    public static void unlock(ServerPlayer player, Spell spell) {
        CompoundTag t = tag(player);
        t.putInt(UNLOCKED, t.getInt(UNLOCKED) | spell.bit());
        sync(player);
    }

    public static int unlockedMask(Player player) {
        return tag(player).getInt(UNLOCKED);
    }

    // ------------------------------------------------------------------ maná

    public static float mana(Player player) {
        if (player.level().isClientSide) {
            return ClientSpellCache.mana;
        }
        return tag(player).getFloat(MANA);
    }

    public static void setMana(Player player, float value) {
        tag(player).putFloat(MANA, Math.max(0.0F, Math.min(maxMana(), value)));
    }

    public static boolean hasMana(Player player, Spell spell) {
        return player.getAbilities().instabuild || mana(player) >= manaCost(spell);
    }

    public static int manaCost(Spell spell) {
        return Math.round(spell.manaCost() * StaffConfig.MANA_COST_MULTIPLIER.get().floatValue());
    }

    public static void spend(ServerPlayer player, Spell spell) {
        if (!player.getAbilities().instabuild) {
            setMana(player, mana(player) - manaCost(spell));
        }
    }

    // ------------------------------------------------------------------ enfriamientos

    private static long[] cooldownArray(CompoundTag t) {
        long[] arr = t.getLongArray(COOLDOWNS);
        if (arr.length != Spell.VALUES.length) {
            long[] fixed = new long[Spell.VALUES.length];
            System.arraycopy(arr, 0, fixed, 0, Math.min(arr.length, fixed.length));
            arr = fixed;
        }
        return arr;
    }

    public static int cooldownLeft(Player player, Spell spell) {
        long now = player.level().getGameTime();
        if (player.level().isClientSide) {
            return ClientSpellCache.cooldownLeft(spell, now);
        }
        return (int) Math.max(0L, cooldownArray(tag(player))[spell.id()] - now);
    }

    public static void startCooldown(ServerPlayer player, Spell spell) {
        if (player.getAbilities().instabuild) {
            return;
        }
        CompoundTag t = tag(player);
        long[] arr = cooldownArray(t);
        arr[spell.id()] = player.level().getGameTime() + spell.cooldownTicks();
        t.putLongArray(COOLDOWNS, arr);
    }

    // ------------------------------------------------------------------ sincronización

    public static void sync(ServerPlayer player) {
        int[] left = new int[Spell.VALUES.length];
        for (Spell s : Spell.VALUES) {
            left[s.id()] = cooldownLeft(player, s);
        }
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncSpellsPacket(unlockedMask(player), mana(player), maxMana(), left));
    }
}
