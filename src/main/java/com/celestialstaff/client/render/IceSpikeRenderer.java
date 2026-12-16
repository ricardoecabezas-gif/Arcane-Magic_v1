package com.celestialstaff.client.render;

import com.celestialstaff.entity.IceSpikeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Pico de hielo que brota del suelo (con un pequeño rebote) y se hunde al romperse. */
public class IceSpikeRenderer extends EntityRenderer<IceSpikeEntity> {

    private static final BlockState BLUE = Blocks.BLUE_ICE.defaultBlockState();
    private static final BlockState PACKED = Blocks.PACKED_ICE.defaultBlockState();
    private static final BlockState ICE = Blocks.ICE.defaultBlockState();

    private final BlockRenderDispatcher blocks;

    public IceSpikeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.blocks = ctx.getBlockRenderDispatcher();
        this.shadowRadius = 0.3F;
    }

    @Override
    public void render(IceSpikeEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        float age = e.age + pt;
        float rise = Mth.clamp(age / IceSpikeEntity.RISE_TICKS, 0.0F, 1.0F);
        // "ease out back": sale disparado y rebota un poco
        float c = 1.9F;
        float eased = 1.0F + (c + 1.0F) * (float) Math.pow(rise - 1.0F, 3) + c * (float) Math.pow(rise - 1.0F, 2);
        float left = e.life() - age;
        float end = Mth.clamp(left / IceSpikeEntity.SHATTER_TICKS, 0.0F, 1.0F);
        float h = e.height() * eased;
        if (h <= 0.02F || end <= 0.0F) {
            return;
        }
        int segments = Math.max(3, Math.round(e.height() * 2.2F));

        pose.pushPose();
        pose.translate(0.0F, -0.35F - (1.0F - end) * h, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(e.tiltX()));
        pose.mulPose(Axis.ZP.rotationDegrees(e.tiltZ()));
        pose.mulPose(Axis.YP.rotationDegrees((e.getId() * 47) % 360));
        float base = 0.45F + e.height() * 0.17F;
        int glow = Math.max(light, LightTexture.pack(12, 15));
        RenderUtil.spike(pose, buf, blocks, i -> i < segments * 0.3F ? BLUE : (i < segments * 0.65F ? PACKED : ICE),
                h + 0.35F, base, segments, glow, 9.0F);
        pose.popPose();

        // brillo azul en la base
        pose.pushPose();
        pose.translate(0.0F, 0.03F, 0.0F);
        float ga = 0.35F * end * rise;
        RenderUtil.flat(pose, buf, MagicCircleRenderer.GLOW, base * 3.2F, 0.0F, 0.4F * ga, 0.75F * ga, 1.0F * ga);
        pose.popPose();
        super.render(e, yaw, pt, pose, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(IceSpikeEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
