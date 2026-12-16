package com.celestialstaff.client.render;

import com.celestialstaff.CelestialStaffMod;
import com.celestialstaff.entity.MagicCircleEntity;
import com.celestialstaff.spell.Spell;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Dibuja los círculos mágicos: anillo de runas + geometría interior girando en sentidos opuestos + brillo + pilar. */
public class MagicCircleRenderer extends EntityRenderer<MagicCircleEntity> {

    static final ResourceLocation RUNES = tex("circle_runes");
    static final ResourceLocation GEO_A = tex("circle_geo_a");
    static final ResourceLocation GEO_B = tex("circle_geo_b");
    static final ResourceLocation GLOW = tex("glow");
    static final ResourceLocation BEAM = tex("beam");

    /** colores [principal, secundario] por hechizo */
    private static final float[][][] COLORS = {
            {{0.45F, 0.85F, 1.0F}, {0.8F, 0.95F, 1.0F}},   // celestial
            {{0.4F, 1.0F, 0.5F}, {1.0F, 0.9F, 0.5F}},      // sanación
            {{1.0F, 0.42F, 0.1F}, {1.0F, 0.8F, 0.3F}},     // fuego
            {{0.55F, 0.85F, 1.0F}, {0.9F, 0.97F, 1.0F}},   // hielo
            {{1.0F, 0.68F, 0.28F}, {0.85F, 0.55F, 0.25F}}, // tierra
            {{0.68F, 0.4F, 1.0F}, {1.0F, 0.82F, 0.35F}},   // tormenta
    };

    static ResourceLocation tex(String name) {
        return new ResourceLocation(CelestialStaffMod.MODID, "textures/entity/" + name + ".png");
    }

    public MagicCircleRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(MagicCircleEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        float age = e.age + pt;
        float r = Mth.lerp(pt, e.radiusO, e.radiusC);
        float progress = e.progress();
        float fadeIn = Mth.clamp(age / 8.0F, 0.0F, 1.0F);
        float burst = e.isBursting() ? Mth.clamp((e.burstAge + pt) / MagicCircleEntity.BURST_TICKS, 0.0F, 1.0F) : 0.0F;
        float alpha = fadeIn * (1.0F - burst * burst) * (0.6F + 0.4F * progress) * (0.88F + 0.12F * Mth.sin(age * 0.35F));
        if (burst > 0.0F) {
            alpha *= 1.0F + 1.5F * (1.0F - burst); // destello al estallar
        }
        float scale = 1.0F + burst * 0.6F;
        Spell s = e.style();
        float[] c1 = COLORS[s.id()][0];
        float[] c2 = COLORS[s.id()][1];
        float dir = e.isSky() && (e.getId() & 1) == 1 ? -1.0F : 1.0F;
        float rot = age * (1.5F + 7.0F * progress) * dir;

        pose.pushPose();
        pose.translate(0.0F, 0.02F, 0.0F);
        float glowA = alpha * 0.35F;
        RenderUtil.flat(pose, buf, GLOW, r * 2.8F * scale, 0.0F, c1[0] * glowA, c1[1] * glowA, c1[2] * glowA);
        pose.translate(0.0F, 0.01F, 0.0F);
        RenderUtil.flat(pose, buf, RUNES, r * 2.0F * scale, rot, c1[0] * alpha, c1[1] * alpha, c1[2] * alpha);
        pose.translate(0.0F, 0.01F, 0.0F);
        ResourceLocation inner = switch (s) {
            case HEAL, ICE, EARTH -> GEO_B;
            default -> GEO_A;
        };
        float a2 = alpha * 0.9F;
        RenderUtil.flat(pose, buf, inner, r * 1.56F * scale, -rot * 1.6F, c2[0] * a2, c2[1] * a2, c2[2] * a2);
        if (s == Spell.STORM || s == Spell.CELESTIAL || progress >= 1.0F) {
            pose.translate(0.0F, 0.01F, 0.0F);
            ResourceLocation third = inner == GEO_A ? GEO_B : GEO_A;
            float a3 = alpha * 0.7F;
            RenderUtil.flat(pose, buf, third, r * 0.78F * scale, rot * 2.4F, c1[0] * a3, c1[1] * a3, c1[2] * a3);
        }
        pose.popPose();

        float pillar = e.pillar();
        if (pillar > 0.0F) {
            float pa = alpha * 0.8F;
            float grow = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
            RenderUtil.pillar(pose, buf, BEAM, Math.max(0.6F, r * 0.45F) * scale, pillar * grow, rot * 0.5F,
                    c2[0] * pa, c2[1] * pa, c2[2] * pa);
            float ia = alpha;
            RenderUtil.pillar(pose, buf, BEAM, Math.max(0.3F, r * 0.18F) * scale, pillar * grow, -rot, ia, ia, ia);
        }
        super.render(e, yaw, pt, pose, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(MagicCircleEntity e) {
        return RUNES;
    }
}
