package com.celestialstaff;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/** Ingrediente simple con una línea de descripción (Vara Cromada, Corazón Marino Cristalizado). */
public class TooltipItem extends Item {

    private final boolean glint;

    public TooltipItem(Properties properties, boolean glint) {
        super(properties);
        this.glint = glint;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return glint || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        var key = ForgeRegistries.ITEMS.getKey(this);
        if (key != null) {
            tooltip.add(Component.translatable("item." + key.getNamespace() + "." + key.getPath() + ".desc")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
