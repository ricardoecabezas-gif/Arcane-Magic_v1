package com.celestialstaff.client;

import com.celestialstaff.CelestialStaffMod;
import com.celestialstaff.ModEntities;
import com.celestialstaff.client.render.EarthSpikeRenderer;
import com.celestialstaff.client.render.FireballSpellRenderer;
import com.celestialstaff.client.render.IceSpikeRenderer;
import com.celestialstaff.client.render.MagicCircleRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Registro de cosas solo-cliente: tecla L, renderers de entidades y overlays (HUD + impact frames). */
@Mod.EventBusSubscriber(modid = CelestialStaffMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {

    public static final KeyMapping WHEEL_KEY = new KeyMapping("key.celestialstaff.wheel", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_L, "key.categories.celestialstaff");

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onKeys(RegisterKeyMappingsEvent event) {
        event.register(WHEEL_KEY);
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.MAGIC_CIRCLE.get(), MagicCircleRenderer::new);
        event.registerEntityRenderer(ModEntities.FIREBALL.get(), FireballSpellRenderer::new);
        event.registerEntityRenderer(ModEntities.EARTH_SPIKE.get(), EarthSpikeRenderer::new);
        event.registerEntityRenderer(ModEntities.ICE_SPIKE.get(), IceSpikeRenderer::new);
    }

    @SubscribeEvent
    public static void onOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "spell_hud", SpellHud::render);
        event.registerAboveAll("impact_frame", ImpactFrame::render);
    }
}
