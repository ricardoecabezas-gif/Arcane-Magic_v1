package com.celestialstaff;

import com.celestialstaff.spell.Spell;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CelestialStaffMod.MODID);

    public static final RegistryObject<Item> CELESTIAL_STAFF = ITEMS.register("celestial_staff",
            () -> new CelestialStaffItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    /** Vara Cromada: palo + lingote de hierro. */
    public static final RegistryObject<Item> CHROME_ROD = ITEMS.register("chrome_rod",
            () -> new TooltipItem(new Item.Properties().rarity(Rarity.UNCOMMON), false));

    /** Corazón Marino Cristalizado: corazón del mar + diamante. */
    public static final RegistryObject<Item> ARCANE_HEART = ITEMS.register("arcane_heart",
            () -> new TooltipItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE), true));

    public static final RegistryObject<Item> SPELL_BOOK_HEAL = book("spell_book_heal", Spell.HEAL);
    public static final RegistryObject<Item> SPELL_BOOK_FIRE = book("spell_book_fire", Spell.FIREBALL);
    public static final RegistryObject<Item> SPELL_BOOK_ICE = book("spell_book_ice", Spell.ICE);
    public static final RegistryObject<Item> SPELL_BOOK_EARTH = book("spell_book_earth", Spell.EARTH);
    public static final RegistryObject<Item> SPELL_BOOK_STORM = book("spell_book_storm", Spell.STORM);

    private static RegistryObject<Item> book(String name, Spell spell) {
        return ITEMS.register(name, () -> new SpellBookItem(spell, new Item.Properties().stacksTo(16)));
    }

    private ModItems() {
    }
}
