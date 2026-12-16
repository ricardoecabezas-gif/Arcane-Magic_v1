package com.celestialstaff.client;

import com.celestialstaff.CelestialStaffItem;
import com.celestialstaff.CelestialStaffMod;
import com.celestialstaff.ModSounds;
import com.celestialstaff.network.ModNetwork;
import com.celestialstaff.network.SelectSpellPacket;
import com.celestialstaff.spell.ClientSpellCache;
import com.celestialstaff.spell.Spell;
import com.celestialstaff.spell.SpellData;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * Rueda de hechizos (tecla L con el báculo en la mano).
 * Mueve el ratón hacia el hechizo que quieras: click, o suelta la L, para elegirlo.
 * También funcionan las teclas 1-6. ESC para salir sin cambiar.
 */
public class SpellWheelScreen extends Screen {

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(CelestialStaffMod.MODID, "textures/gui/" + name + ".png");
    }

    private static final ResourceLocation RING = tex("wheel_ring");
    private static final ResourceLocation RING_GLOW = tex("wheel_glow");
    private static final ResourceLocation HEX = tex("wheel_hex");
    private static final ResourceLocation HEX_GLOW = tex("wheel_hex_glow");
    private static final ResourceLocation SEAL = tex("wheel_seal");
    private static final ResourceLocation SECTOR = tex("wheel_sector");
    private static final ResourceLocation HALO = tex("halo");
    private static final ResourceLocation VIGNETTE = tex("vignette");
    private static final ResourceLocation LOCK = tex("lock");
    private static final ResourceLocation[] ICONS = new ResourceLocation[Spell.VALUES.length];

    static {
        for (Spell s : Spell.VALUES) {
            ICONS[s.id()] = tex("icon_" + s.key());
        }
    }

    private final long openTime;
    private int hovered = -1;
    private int lastHovered = -1;
    private final Spell current;
    private long denyTime = -1L;

    public SpellWheelScreen() {
        super(Component.translatable("screen.celestialstaff.wheel"));
        this.openTime = Util.getMillis();
        this.current = currentSpell();
    }

    private static Spell currentSpell() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack st = mc.player.getItemInHand(hand);
                if (st.getItem() instanceof CelestialStaffItem) {
                    return CelestialStaffItem.getSpell(st);
                }
            }
        }
        return Spell.CELESTIAL;
    }

    @Override
    protected void init() {
        super.init();
        if (minecraft != null && Util.getMillis() - openTime < 100) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.WHEEL_OPEN.get(), 1.0F, 0.7F));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ geometría

    private float radius(float open) {
        return Math.min(width, height) * 0.33F * (0.7F + 0.3F * open);
    }

    private static float angleOf(int i) {
        return (float) Math.toRadians(-90.0 + i * (360.0 / Spell.VALUES.length));
    }

    private int hoverAt(double mx, double my, float r) {
        double dx = mx - width / 2.0;
        double dy = my - height / 2.0;
        if (dx * dx + dy * dy < (r * 0.22) * (r * 0.22)) {
            return -1;
        }
        double ang = Math.toDegrees(Math.atan2(dy, dx)) + 90.0; // 0 = arriba
        ang = (ang % 360.0 + 360.0) % 360.0;
        double step = 360.0 / Spell.VALUES.length;
        return (int) Math.round(ang / step) % Spell.VALUES.length;
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = (Util.getMillis() - openTime) / 1000.0F;
        float open = Mth.clamp(t / 0.22F, 0.0F, 1.0F);
        open = 1.0F - (1.0F - open) * (1.0F - open) * (1.0F - open);
        float cx = width / 2.0F;
        float cy = height / 2.0F;
        float r = radius(open);

        hovered = hoverAt(mouseX, mouseY, r);
        if (hovered != lastHovered) {
            if (hovered >= 0 && minecraft != null) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.WHEEL_TICK.get(), 1.0F + hovered * 0.06F, 0.5F));
            }
            lastHovered = hovered;
        }
        Spell focus = hovered >= 0 ? Spell.byId(hovered) : current;
        float[] col = rgb(focus.color());
        float pulse = 0.85F + 0.15F * Mth.sin(t * 6.0F);

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();

        // fondo
        drawRot(g, VIGNETTE, 256, cx, cy, Math.max(width, height) * 1.6F, 0.0F, 1.0F, 1.0F, 1.0F, open, false);
        drawRot(g, HALO, 128, cx, cy, r * 1.45F, 0.0F, 0.02F, 0.01F, 0.06F, 0.75F * open, false);

        // capas del círculo mágico (aditivas, giran en sentidos opuestos)
        drawRot(g, RING_GLOW, 512, cx, cy, r * 2.55F, t * 8.0F, col[0], col[1], col[2], 0.55F * open * pulse, true);
        drawRot(g, RING, 512, cx, cy, r * 2.4F, t * 8.0F, mix(col[0]), mix(col[1]), mix(col[2]), 0.95F * open, true);
        drawRot(g, HEX_GLOW, 512, cx, cy, r * 1.8F, -t * 12.0F, col[0], col[1], col[2], 0.45F * open, true);
        drawRot(g, HEX, 512, cx, cy, r * 1.75F, -t * 12.0F, mix(col[0]), mix(col[1]), mix(col[2]), 0.85F * open, true);
        drawRot(g, SEAL, 512, cx, cy, r * 0.7F, t * 30.0F, col[0], col[1], col[2], 0.22F * open, true);

        // sector resaltado
        if (hovered >= 0) {
            float deg = hovered * (360.0F / Spell.VALUES.length);
            drawRot(g, SECTOR, 256, cx, cy, r * 2.36F, deg, col[0], col[1], col[2], 0.75F * open * pulse, true);
        }

        // fondo oscuro en el centro para que se lea el texto
        drawRot(g, HALO, 128, cx, cy, r * 1.35F, 0.0F, 0.0F, 0.0F, 0.02F, 0.92F * open, false);

        // íconos
        long gameTime = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0L;
        for (Spell s : Spell.VALUES) {
            int i = s.id();
            double a = angleOf(i);
            float ix = cx + (float) Math.cos(a) * r * 0.85F;
            float iy = cy + (float) Math.sin(a) * r * 0.85F;
            boolean unlocked = ClientSpellCache.isUnlocked(s);
            boolean hov = i == hovered;
            boolean sel = s == current;
            float[] sc = rgb(s.color());
            float size = (hov ? 46.0F : 34.0F) * (0.6F + 0.4F * open);

            drawRot(g, HALO, 128, ix, iy, size * 1.5F, 0.0F, 0.0F, 0.0F, 0.02F, 0.6F * open, false);
            if (hov || sel) {
                drawRot(g, HALO, 128, ix, iy, size * (hov ? 2.4F : 1.8F), 0.0F, sc[0], sc[1], sc[2],
                        (hov ? 0.9F : 0.45F) * open * (hov ? pulse : 1.0F), true);
            }
            float shade = unlocked ? 1.0F : 0.28F;
            drawRot(g, ICONS[i], 64, ix, iy, size, 0.0F, shade, shade, unlocked ? shade : 0.34F, open, false);
            if (!unlocked) {
                drawRot(g, LOCK, 32, ix + size * 0.28F, iy + size * 0.28F, size * 0.55F, 0.0F, 1.0F, 1.0F, 1.0F, open, false);
            } else {
                int cd = ClientSpellCache.cooldownLeft(s, gameTime);
                if (cd > 0) {
                    String txt = String.format("%.0fs", Math.ceil(cd / 20.0));
                    g.drawCenteredString(font, txt, Math.round(ix), Math.round(iy + size * 0.5F + 2), 0xFF8080);
                }
            }
            if (sel) {
                g.drawCenteredString(font, "◆", Math.round(ix), Math.round(iy - size * 0.5F - 10), s.color());
            }
        }

        // texto central
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        drawCenter(g, focus, cx, cy, open);

        // maná abajo
        int manaY = Math.round(cy + r * 1.26F);
        String manaTxt = "✦ " + Component.translatable("gui.celestialstaff.mana").getString() + " "
                + Math.round(ClientSpellCache.mana) + " / " + Math.round(ClientSpellCache.maxMana) + " ✦";
        g.drawCenteredString(font, manaTxt, Math.round(cx), manaY, 0xB8E4FF);
        int barW = Math.round(r * 0.9F);
        int bx = Math.round(cx - barW / 2.0F);
        int by = manaY + 12;
        g.fill(bx - 1, by - 1, bx + barW + 1, by + 4, 0xAA000010);
        int fillW = Math.round(barW * Mth.clamp(ClientSpellCache.mana / Math.max(1.0F, ClientSpellCache.maxMana), 0.0F, 1.0F));
        g.fillGradient(bx, by, bx + fillW, by + 3, 0xFF7FD8FF, 0xFF3A62FF);

        // título
        g.drawCenteredString(font, Component.translatable("gui.celestialstaff.wheel_hint").withStyle(ChatFormatting.GRAY),
                Math.round(cx), Math.round(cy - r * 1.26F - 10), 0xAAAAAA);

        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableDepthTest();
    }

    private void drawCenter(GuiGraphics g, Spell focus, float cx, float cy, float open) {
        boolean unlocked = ClientSpellCache.isUnlocked(focus);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy - 14, 0);
        pose.scale(1.6F * open, 1.6F * open, 1.0F);
        g.drawCenteredString(font, focus.displayName(), 0, -4, focus.color());
        pose.popPose();

        g.drawCenteredString(font, focus.rarity().displayName(), Math.round(cx), Math.round(cy + 2), focus.rarity().color());
        if (unlocked) {
            g.drawCenteredString(font, Component.translatable("gui.celestialstaff.cost", SpellData.manaCost(focus)),
                    Math.round(cx), Math.round(cy + 14), 0x9FD8FF);
        } else {
            boolean flash = denyTime > 0 && Util.getMillis() - denyTime < 600 && (Util.getMillis() / 100) % 2 == 0;
            g.drawCenteredString(font, Component.translatable("gui.celestialstaff.locked"),
                    Math.round(cx), Math.round(cy + 14), flash ? 0xFFFFFF : 0xFF6060);
        }
        // descripción corta
        Component desc = focus.description();
        int maxW = Math.round(radius(open) * 1.1F);
        var lines = font.split(desc, maxW);
        int y = Math.round(cy + 28);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            g.drawCenteredString(font, lines.get(i), Math.round(cx), y, 0xC8C8D8);
            y += 10;
        }
    }

    /** Dibuja una textura cuadrada centrada en (x,y), girada, teñida y con alfa (aditiva o normal). */
    private static void drawRot(GuiGraphics g, ResourceLocation tex, int texSize, float x, float y, float size, float deg,
                                float r, float gr, float b, float a, boolean additive) {
        RenderSystem.enableBlend();
        if (additive) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.setShaderColor(r, gr, b, a);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0F);
        if (deg != 0.0F) {
            pose.mulPose(Axis.ZP.rotationDegrees(deg));
        }
        int s = Math.max(1, Math.round(size));
        g.blit(tex, -s / 2, -s / 2, s, s, 0.0F, 0.0F, texSize, texSize, texSize, texSize);
        pose.popPose();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.defaultBlendFunc();
    }

    private static float mix(float c) {
        return 0.55F + 0.45F * c;
    }

    private static float[] rgb(int color) {
        return new float[]{((color >> 16) & 255) / 255.0F, ((color >> 8) & 255) / 255.0F, (color & 255) / 255.0F};
    }

    // ------------------------------------------------------------------ input

    private void choose(int index) {
        if (index < 0 || index >= Spell.VALUES.length || minecraft == null) {
            return;
        }
        Spell s = Spell.byId(index);
        if (!ClientSpellCache.isUnlocked(s)) {
            denyTime = Util.getMillis();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SPELL_DENY.get(), 1.0F, 0.8F));
            return;
        }
        ModNetwork.CHANNEL.sendToServer(new SelectSpellPacket(s.id()));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.WHEEL_SELECT.get(), 1.0F, 0.7F));
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.translatable("message.celestialstaff.selected", s.displayName()), true);
        }
        onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (hovered >= 0) {
            choose(hovered);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode < GLFW.GLFW_KEY_1 + Spell.VALUES.length) {
            choose(keyCode - GLFW.GLFW_KEY_1);
            return true;
        }
        // volver a pulsar L sin apuntar a nada cierra la rueda
        if (ClientSetup.WHEEL_KEY.matches(keyCode, scanCode) && Util.getMillis() - openTime > 250) {
            if (hovered >= 0) {
                choose(hovered);
            } else {
                onClose();
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        // mantener L, mover el ratón y soltar = elegir
        if (ClientSetup.WHEEL_KEY.matches(keyCode, scanCode) && hovered >= 0 && Util.getMillis() - openTime > 150) {
            choose(hovered);
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }
}
