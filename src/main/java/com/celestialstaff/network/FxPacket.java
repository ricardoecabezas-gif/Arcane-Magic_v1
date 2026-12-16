package com.celestialstaff.network;

import com.celestialstaff.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Servidor -> clientes cercanos: efecto visual puntual (curación, explosión de fuego, impacto...). */
public record FxPacket(int type, double x, double y, double z, float a, int b) {

    public static final int HEAL_BURST = 0;
    public static final int FIRE_EXPLODE = 1;
    public static final int EARTH_HIT = 2;
    public static final int ICE_SHATTER = 3;
    public static final int BOOK_LEARN = 4;
    public static final int FIZZLE = 5;
    public static final int STORM_RELEASE = 6;

    public static void send(ServerLevel level, double x, double y, double z, double range, FxPacket packet) {
        ModNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                x, y, z, range, level.dimension())), packet);
    }

    public static void encode(FxPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.type);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeFloat(msg.a);
        buf.writeVarInt(msg.b);
    }

    public static FxPacket decode(FriendlyByteBuf buf) {
        return new FxPacket(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readVarInt());
    }

    public static void handle(FxPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientPacketHandlers.fx(msg)));
        ctx.get().setPacketHandled(true);
    }
}
