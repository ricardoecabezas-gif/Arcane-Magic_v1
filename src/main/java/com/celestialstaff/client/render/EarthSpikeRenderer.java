package com.celestialstaff.client.render;

import com.celestialstaff.entity.EarthSpikeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Trozo de tierra que gira y se transforma en un pico de roca (hecho con el bloque arrancado del suelo). */
public class EarthSpikeRenderer extends EntityRenderer<EarthSpikeEntity> {

    /** Bloques del "trozo de suelo" (forma irregular). */
    private static final float[][] CHUNK = {
            {0, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0},
            {1, -1, 1}, {-1, -1, -1}, {1, 1, -1}, {-1, 0, 1}};

    private final BlockRenderDispatcher blocks;

    public EarthSpikeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.blocks = ctx.getBlockRenderDispatcher();
        this.shadowRadius = 0.6F;
    }

    @Override
    public void render(EarthSpikeEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        if (e.state() == EarthSpikeEntity.CRUMBLE) {
            return;
        }
        BlockState st = e.block();
        float spin = Mth.lerp(pt, e.spinO, e.spin);
        float m = e.morph();
        float length = 3.6F * m;
        float base = 1.0F * m;

        pose.pushPose();
        if (e.state() == EarthSpikeEntity.FLY) {
            Vec3 d = e.direction();
            float yawR = (float) Math.atan2(d.x, d.z);
            float pitchR = (float) Math.asin(Mth.clamp(d.y, -1.0, 1.0));
            pose.mulPose(Axis.YP.rotation(yawR));
            pose.mulPose(Axis.XP.rotation((float) (Math.PI / 2.0) - pitchR));
            pose.mulPose(Axis.YP.rotationDegrees(spin));
            pose.translate(0.0F, -length * 0.5F, 0.0F);
            RenderUtil.spike(pose, buf, blocks, i -> st, length, base, 7, light, 14.0F);
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(spin));
            // un leve bamboleo mientras gira
            pose.mulPose(Axis.XP.rotationDegrees(Mth.sin((e.age + pt) * 0.5F) * 6.0F * (1.0F - m)));
            float s = 0.62F * (1.0F - m);
            if (s > 0.02F) {
                for (float[] o : CHUNK) {
                    pose.pushPose();
                    pose.translate(o[0] * s - s / 2.0F, o[1] * s - s / 2.0F, o[2] * s - s / 2.0F);
                    pose.scale(s, s, s);
                    blocks.renderSingleBlock(st, pose, buf, light, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }
            }
            if (m > 0.0F) {
                pose.translate(0.0F, -length * 0.35F, 0.0F);
                RenderUtil.spike(pose, buf, blocks, i -> st, length, base, 7, light, 14.0F);
            }
        }
        pose.popPose();
        super.render(e, yaw, pt, pose, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(EarthSpikeEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
