package com.celestialstaff.client;

import com.celestialstaff.CelestialStaffItem;
import com.celestialstaff.CelestialStaffMod;
import com.celestialstaff.StaffConfig;
import com.celestialstaff.spell.ClientSpellCache;
import com.celestialstaff.spell.Spell;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** HUD pequeño (abajo a la izquierda) con el hechizo elegido, su enfriamiento y la barra de maná. */
public final class SpellHud {

    private static final ResourceLocation HALO = new ResourceLocation(CelestialStaffMod.MODID, "textures/gui/halo.png");

    private SpellHud() {
    }

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !StaffConfig.SHOW_HUD.get()) {
            return;
        }
        ItemStack staff = ItemStack.EMPTY;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack st = mc.player.getItemInHand(hand);
            if (st.getItem() instanceof CelestialStaffItem) {
                staff = st;
                break;
            }
        }
        if (staff.isEmpty()) {
            return;
        }
        Spell spell = CelestialStaffItem.getSpell(staff);
        long gameTime = mc.level != null ? mc.level.getGameTime() : 0L;
        int cd = ClientSpellCache.cooldownLeft(spell, gameTime);
        boolean unlocked = ClientSpellCache.isUnlocked(spell);

        int x = 8;
        int y = h - 44;
        int c = spell.color();
        float r = ((c >> 16) & 255) / 255.0F;
        float gg = ((c >> 8) & 255) / 255.0F;
        float b = (c & 255) / 255.0F;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.setShaderColor(r, gg, b, 0.7F);
        g.blit(HALO, x - 8, y - 8, 40, 40, 0.0F, 0.0F, 128, 128, 128, 128);
        RenderSystem.defaultBlendFunc();
        float shade = unlocked && cd == 0 ? 1.0F : 0.4F;
        RenderSystem.setShaderColor(shade, shade, shade, 1.0F);
        g.blit(new ResourceLocation(CelestialStaffMod.MODID, "textures/gui/icon_" + spell.key() + ".png"),
                x, y, 24, 24, 0.0F, 0.0F, 64, 64, 64, 64);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        g.drawString(mc.font, spell.displayName(), x + 30, y + 2, c);
        Component sub;
        if (!unlocked) {
            sub = Component.translatable("gui.celestialstaff.locked");
        } else if (cd > 0) {
            sub = Component.literal(String.format("⌛ %.1fs", cd / 20.0F));
        } else {
            sub = Component.literal("L: ").append(Component.translatable("gui.celestialstaff.change"));
        }
        g.drawString(mc.font, sub, x + 30, y + 13, cd > 0 || !unlocked ? 0xFF7070 : 0x9A9AB0);

        int barW = 80;
        int by = y + 28;
        g.fill(x - 1, by - 1, x + barW + 1, by + 4, 0xAA000010);
        int fill = Math.round(barW * Mth.clamp(ClientSpellCache.mana / Math.max(1.0F, ClientSpellCache.maxMana), 0.0F, 1.0F));
        g.fillGradient(x, by, x + fill, by + 3, 0xFF7FD8FF, 0xFF3A62FF);
        g.drawString(mc.font, Math.round(ClientSpellCache.mana) + "", x + barW + 4, by - 3, 0xB8E4FF);
    }
}
