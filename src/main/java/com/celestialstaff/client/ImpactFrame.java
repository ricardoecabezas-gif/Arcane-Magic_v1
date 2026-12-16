package com.celestialstaff.client;

import com.celestialstaff.CelestialStaffMod;
import com.celestialstaff.StaffConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * Impact frames estilo anime: durante unas décimas de segundo la pantalla se invierte, se vuelve
 * negra con líneas de velocidad blancas, luego blanca con líneas negras, y se desvanece.
 * Se dibuja como overlay de la GUI (funciona con OptiFine, con o sin shaders).
 */
public final class ImpactFrame {

    public static final int CELESTIAL = 0;
    public static final int STORM = 1;
    public static final int FIRE = 2;
    public static final int EARTH = 3;

    private static final ResourceLocation LINES = new ResourceLocation(CelestialStaffMod.MODID, "textures/gui/impact_lines.png");
    private static final ResourceLocation BURST = new ResourceLocation(CelestialStaffMod.MODID, "textures/gui/impact_burst.png");

    private static final float[][] THEME = {
            {0.35F, 0.8F, 1.0F},   // celestial
            {0.85F, 0.1F, 0.25F},  // tormenta (rojo carmesí, como "Crimson Moon")
            {1.0F, 0.45F, 0.1F},   // fuego
            {0.95F, 0.7F, 0.3F},   // tierra
    };

    private static long start = -1L;
    private static int kind;
    private static float strength;
    private static final Random RANDOM = new Random();

    private ImpactFrame() {
    }

    public static void trigger(int k, float s) {
        if (!StaffConfig.IMPACT_FRAMES.get()) {
            return;
        }
        long now = Util.getMillis();
        // no pisar un impact frame más fuerte que aún se está mostrando
        if (start >= 0 && now - start < duration() && s < strength) {
            return;
        }
        start = now;
        kind = k;
        strength = s;
    }

    private static long duration() {
        return strength >= 0.9F ? 560L : 300L;
    }

    /** IGuiOverlay */
    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        if (start < 0) {
            return;
        }
        long e = Util.getMillis() - start;
        long dur = duration();
        if (e > dur) {
            start = -1L;
            return;
        }
        float[] c = THEME[Math.min(kind, THEME.length - 1)];
        boolean big = strength >= 0.9F;
        // cada "frame" de la animación dura ~45 ms y cambia el ángulo de las líneas
        long frame = e / 45L;
        RANDOM.setSeed(frame * 31L + kind);
        float spin = RANDOM.nextFloat() * 360.0F;

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        if (big) {
            if (e < 70) {
                invert(g, w, h);
                lines(g, w, h, spin, 0.0F, 0.0F, 0.0F, 1.0F);
            } else if (e < 150) {
                quad(g, w, h, 0.0F, 0.0F, 0.0F, 0.95F);
                lines(g, w, h, spin, 1.0F, 1.0F, 1.0F, 1.0F);
                burst(g, w, h, spin, 1.0F, 1.0F, 1.0F, 1.0F, 0.9F);
                lines(g, w, h, spin + 7.0F, c[0], c[1], c[2], 0.8F);
            } else if (e < 220) {
                invert(g, w, h);
                quad(g, w, h, c[0], c[1], c[2], 0.35F);
                burst(g, w, h, spin, 0.0F, 0.0F, 0.0F, 1.0F, 1.3F);
            } else if (e < 300) {
                quad(g, w, h, 1.0F, 1.0F, 1.0F, 1.0F);
                lines(g, w, h, spin, 0.0F, 0.0F, 0.0F, 1.0F);
            } else {
                float a = 1.0F - (e - 300) / (float) (dur - 300);
                quad(g, w, h, 1.0F, 1.0F, 1.0F, a * a);
                lines(g, w, h, spin, c[0], c[1], c[2], a * 0.6F);
            }
        } else {
            if (e < 60) {
                invert(g, w, h);
                lines(g, w, h, spin, 0.0F, 0.0F, 0.0F, 0.9F);
            } else if (e < 130) {
                quad(g, w, h, 0.0F, 0.0F, 0.0F, 0.85F);
                lines(g, w, h, spin, 1.0F, 1.0F, 1.0F, 1.0F);
                burst(g, w, h, spin, c[0], c[1], c[2], 1.0F, 0.6F);
            } else {
                float a = 1.0F - (e - 130) / (float) (dur - 130);
                quad(g, w, h, 1.0F, 1.0F, 1.0F, a * 0.8F);
            }
        }
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableDepthTest();
    }

    // ------------------------------------------------------------------ dibujo

    /** Invierte los colores de lo que ya hay en pantalla (blend 1 - destino). */
    private static void invert(GuiGraphics g, int w, int h) {
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ZERO,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        rawQuad(g.pose(), w, h, 1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.defaultBlendFunc();
    }

    private static void quad(GuiGraphics g, int w, int h, float r, float gr, float b, float a) {
        RenderSystem.defaultBlendFunc();
        rawQuad(g.pose(), w, h, r, gr, b, a);
    }

    private static void rawQuad(PoseStack pose, int w, int h, float r, float g, float b, float a) {
        Matrix4f m = pose.last().pose();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        bb.vertex(m, 0, h, 0).color(r, g, b, a).endVertex();
        bb.vertex(m, w, h, 0).color(r, g, b, a).endVertex();
        bb.vertex(m, w, 0, 0).color(r, g, b, a).endVertex();
        bb.vertex(m, 0, 0, 0).color(r, g, b, a).endVertex();
        BufferUploader.drawWithShader(bb.end());
    }

    private static void lines(GuiGraphics g, int w, int h, float rot, float r, float gr, float b, float a) {
        textured(g, LINES, w, h, rot, r, gr, b, a, (float) Math.hypot(w, h) * 1.15F);
    }

    private static void burst(GuiGraphics g, int w, int h, float rot, float r, float gr, float b, float a, float scale) {
        textured(g, BURST, w, h, rot, r, gr, b, a, Math.min(w, h) * scale);
    }

    private static void textured(GuiGraphics g, ResourceLocation tex, int w, int h, float rot, float r, float gr, float b,
                                 float a, float size) {
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(r, gr, b, a);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(w / 2.0F, h / 2.0F, 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(rot));
        int s = Math.round(size);
        g.blit(tex, -s / 2, -s / 2, s, s, 0.0F, 0.0F, 512, 512, 512, 512);
        pose.popPose();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
