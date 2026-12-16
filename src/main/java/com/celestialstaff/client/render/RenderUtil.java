package com.celestialstaff.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.function.IntFunction;

/** Utilidades de dibujo: quads aditivos (círculos, brillos, rayos de luz) y picos hechos de bloques. */
public final class RenderUtil {

    private RenderUtil() {
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float vv,
                          float r, float g, float b) {
        vc.vertex(m, x, y, z).color(r, g, b, 1.0F).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(n, 0.0F, 1.0F, 0.0F).endVertex();
    }

    /** Quad horizontal (plano XZ) centrado, girado "deg" grados, por ambas caras. Textura aditiva. */
    public static void flat(PoseStack pose, MultiBufferSource buf, ResourceLocation tex, float size, float deg,
                            float r, float g, float b) {
        if (r + g + b <= 0.003F) {
            return;
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(deg));
        VertexConsumer vc = buf.getBuffer(RenderType.eyes(tex));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float h = size / 2.0F;
        v(vc, m, n, -h, 0, -h, 0, 0, r, g, b);
        v(vc, m, n, -h, 0, h, 0, 1, r, g, b);
        v(vc, m, n, h, 0, h, 1, 1, r, g, b);
        v(vc, m, n, h, 0, -h, 1, 0, r, g, b);
        // cara de abajo
        v(vc, m, n, h, 0, -h, 1, 0, r, g, b);
        v(vc, m, n, h, 0, h, 1, 1, r, g, b);
        v(vc, m, n, -h, 0, h, 0, 1, r, g, b);
        v(vc, m, n, -h, 0, -h, 0, 0, r, g, b);
        pose.popPose();
    }

    /** Quad en el plano XY (usar tras orientar a cámara), por ambas caras. */
    public static void billboard(PoseStack pose, MultiBufferSource buf, ResourceLocation tex, float size, float deg,
                                 float r, float g, float b) {
        if (r + g + b <= 0.003F) {
            return;
        }
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(deg));
        VertexConsumer vc = buf.getBuffer(RenderType.eyes(tex));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float h = size / 2.0F;
        v(vc, m, n, -h, -h, 0, 0, 1, r, g, b);
        v(vc, m, n, h, -h, 0, 1, 1, r, g, b);
        v(vc, m, n, h, h, 0, 1, 0, r, g, b);
        v(vc, m, n, -h, h, 0, 0, 0, r, g, b);
        v(vc, m, n, -h, h, 0, 0, 0, r, g, b);
        v(vc, m, n, h, h, 0, 1, 0, r, g, b);
        v(vc, m, n, h, -h, 0, 1, 1, r, g, b);
        v(vc, m, n, -h, -h, 0, 0, 1, r, g, b);
        pose.popPose();
    }

    /** Columna de luz: varios planos verticales cruzados (se ve volumétrica con mezcla aditiva). */
    public static void pillar(PoseStack pose, MultiBufferSource buf, ResourceLocation tex, float radius, float height,
                              float deg, float r, float g, float b) {
        if (height <= 0.01F || r + g + b <= 0.003F) {
            return;
        }
        VertexConsumer vc = buf.getBuffer(RenderType.eyes(tex));
        int planes = 4;
        for (int i = 0; i < planes; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(deg + i * (180.0F / planes)));
            Matrix4f m = pose.last().pose();
            Matrix3f n = pose.last().normal();
            v(vc, m, n, -radius, 0, 0, 0, 1, r, g, b);
            v(vc, m, n, radius, 0, 0, 1, 1, r, g, b);
            v(vc, m, n, radius, height, 0, 1, 0, r, g, b);
            v(vc, m, n, -radius, height, 0, 0, 0, r, g, b);
            v(vc, m, n, -radius, height, 0, 0, 0, r, g, b);
            v(vc, m, n, radius, height, 0, 1, 0, r, g, b);
            v(vc, m, n, radius, 0, 0, 1, 1, r, g, b);
            v(vc, m, n, -radius, 0, 0, 0, 1, r, g, b);
            pose.popPose();
        }
    }

    /**
     * Pico afilado hecho de bloques escalados: cada segmento es más angosto y un poco girado.
     * El pico va de y=0 (base) a y=length (punta).
     */
    public static void spike(PoseStack pose, MultiBufferSource buf, BlockRenderDispatcher br, IntFunction<BlockState> stateFor,
                             float length, float baseWidth, int segments, int light, float twist) {
        if (length <= 0.01F || baseWidth <= 0.01F) {
            return;
        }
        float segH = length / segments;
        for (int i = 0; i < segments; i++) {
            float t = i / (float) segments;
            float w = baseWidth * (float) Math.pow(1.0F - t, 0.85F) + 0.05F;
            pose.pushPose();
            pose.translate(0.0F, i * segH, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(i * twist));
            pose.translate(-w / 2.0F, 0.0F, -w / 2.0F);
            pose.scale(w, segH * 1.05F, w);
            br.renderSingleBlock(stateFor.apply(i), pose, buf, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
