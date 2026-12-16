package com.celestialstaff.network;

import com.celestialstaff.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> clientes: la entidad queda encerrada en hielo durante "ticks" (0 = se descongela). */
public record FreezePacket(int entityId, int ticks) {

    public static void encode(FreezePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeVarInt(msg.ticks);
    }

    public static FreezePacket decode(FriendlyByteBuf buf) {
        return new FreezePacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(FreezePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientPacketHandlers.freeze(msg)));
        ctx.get().setPacketHandled(true);
    }
}
