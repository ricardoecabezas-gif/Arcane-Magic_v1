package com.celestialstaff;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CelestialStaffMod.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + CelestialStaffMod.MODID))
                    .icon(() -> new ItemStack(ModItems.CELESTIAL_STAFF.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.CELESTIAL_STAFF.get());
                        output.accept(ModItems.CHROME_ROD.get());
                        output.accept(ModItems.ARCANE_HEART.get());
                        output.accept(ModItems.SPELL_BOOK_HEAL.get());
                        output.accept(ModItems.SPELL_BOOK_FIRE.get());
                        output.accept(ModItems.SPELL_BOOK_ICE.get());
                        output.accept(ModItems.SPELL_BOOK_EARTH.get());
                        output.accept(ModItems.SPELL_BOOK_STORM.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
