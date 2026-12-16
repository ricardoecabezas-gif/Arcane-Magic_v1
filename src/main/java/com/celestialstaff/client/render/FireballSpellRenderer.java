package com.celestialstaff.client.render;

import com.celestialstaff.entity.FireballSpellEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Orbe de fuego: varias capas aditivas mirando a la cámara, girando a distinta velocidad. */
public class FireballSpellRenderer extends EntityRenderer<FireballSpellEntity> {

    private static final ResourceLocation ORB = MagicCircleRenderer.tex("fire_orb");
    private static final ResourceLocation GLOW = MagicCircleRenderer.GLOW;

    public FireballSpellRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(FireballSpellEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        float age = e.age + pt;
        float r = e.visualRadius();
        float flicker = 0.9F + 0.1F * Mth.sin(age * 1.7F) + 0.05F * Mth.sin(age * 4.3F);
        float grow = Mth.clamp(age / 5.0F, 0.0F, 1.0F);
        r *= grow;

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        RenderUtil.billboard(pose, buf, GLOW, r * 5.0F * flicker, 0.0F, 0.9F * 0.55F, 0.35F * 0.55F, 0.05F * 0.55F);
        RenderUtil.billboard(pose, buf, ORB, r * 2.7F * flicker, age * 7.0F, 1.0F, 0.85F, 0.8F);
        RenderUtil.billboard(pose, buf, ORB, r * 2.1F, -age * 11.0F, 0.9F, 0.7F, 0.5F);
        RenderUtil.billboard(pose, buf, GLOW, r * 1.3F, 0.0F, 1.0F, 0.95F, 0.75F);
        pose.popPose();
        super.render(e, yaw, pt, pose, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FireballSpellEntity e) {
        return ORB;
    }
}
