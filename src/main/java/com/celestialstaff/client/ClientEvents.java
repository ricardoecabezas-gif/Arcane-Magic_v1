package com.celestialstaff.client;

import com.celestialstaff.CelestialStaffItem;
import com.celestialstaff.CelestialStaffMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** Tecla L (abre la rueda), bloques de hielo alrededor de los congelados. */
@Mod.EventBusSubscriber(modid = CelestialStaffMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientEvents {

    /** id de entidad -> tiempo de juego (cliente) en el que se descongela */
    static final Map<Integer, Long> FROZEN = new HashMap<>();
    private static boolean wasDown;

    private ClientEvents() {
    }

    static boolean holdingStaff(Player p) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (p.getItemInHand(hand).getItem() instanceof CelestialStaffItem) {
                return true;
            }
        }
        return false;
    }

    /**
     * Se lee el estado de la tecla en vez de consumeClick() porque L viene asignada por defecto a
     * "Progresos": así la rueda funciona aunque ambas compartan tecla, y con el báculo en la mano
     * se descarta el click de Progresos para que no se abra esa pantalla.
     */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            FROZEN.clear();
            wasDown = false;
            return;
        }
        boolean down = ClientSetup.WHEEL_KEY.isDown();
        boolean holding = holdingStaff(mc.player);
        if (holding && mc.options.keyAdvancements.getKey().equals(ClientSetup.WHEEL_KEY.getKey())) {
            while (mc.options.keyAdvancements.consumeClick()) {
                // descartado: la L abre la rueda mientras sostienes el báculo
            }
        }
        if (down && !wasDown && holding && mc.screen == null) {
            mc.setScreen(new SpellWheelScreen());
        }
        while (ClientSetup.WHEEL_KEY.consumeClick()) {
            // los clicks ya se manejaron arriba
        }
        wasDown = down;

        long now = mc.level.getGameTime();
        FROZEN.values().removeIf(end -> end < now);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        FROZEN.clear();
    }

    /** Dibuja un bloque de hielo alrededor de las entidades congeladas. */
    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Post<?, ?> event) {
        if (FROZEN.isEmpty()) {
            return;
        }
        LivingEntity e = event.getEntity();
        if (!FROZEN.containsKey(e.getId())) {
            return;
        }
        PoseStack pose = event.getPoseStack();
        float w = e.getBbWidth() + 0.35F;
        float h = e.getBbHeight() + 0.25F;
        pose.pushPose();
        pose.translate(-w / 2.0F, -0.05F, -w / 2.0F);
        pose.scale(w, h, w);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.ICE.defaultBlockState(), pose,
                event.getMultiBufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
