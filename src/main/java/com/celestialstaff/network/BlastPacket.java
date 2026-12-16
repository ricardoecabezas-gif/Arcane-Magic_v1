package com.celestialstaff.network;

import com.celestialstaff.client.ClientBlastFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> clientes cercanos: "empieza una explosión aquí". El cliente dibuja todos los efectos. */
public record BlastPacket(double x, double y, double z, int radius, int delay, int style) {

    public static void encode(BlastPacket msg, FriendlyByteBuf buf) {
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeVarInt(msg.radius);
        buf.writeVarInt(msg.delay);
        buf.writeVarInt(msg.style);
    }

    public static BlastPacket decode(FriendlyByteBuf buf) {
        return new BlastPacket(buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(BlastPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientBlastFx.addBlast(msg.x, msg.y, msg.z, msg.radius, msg.delay, msg.style)));
        ctx.get().setPacketHandled(true);
    }
}
