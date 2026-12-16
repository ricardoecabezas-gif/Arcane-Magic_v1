package com.celestialstaff.network;

import com.celestialstaff.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> jugador: hechizos aprendidos, maná y enfriamientos restantes. */
public record SyncSpellsPacket(int unlockedMask, float mana, float maxMana, int[] cooldownsLeft) {

    public static void encode(SyncSpellsPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.unlockedMask);
        buf.writeFloat(msg.mana);
        buf.writeFloat(msg.maxMana);
        buf.writeVarIntArray(msg.cooldownsLeft);
    }

    public static SyncSpellsPacket decode(FriendlyByteBuf buf) {
        return new SyncSpellsPacket(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readVarIntArray());
    }

    public static void handle(SyncSpellsPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientPacketHandlers.sync(msg)));
        ctx.get().setPacketHandled(true);
    }
}
