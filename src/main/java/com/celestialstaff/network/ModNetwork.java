package com.celestialstaff.network;

import com.celestialstaff.CelestialStaffMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class ModNetwork {

    private static final String PROTOCOL = "2";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CelestialStaffMod.MODID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals);

    private ModNetwork() {
    }

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, BlastPacket.class,
                BlastPacket::encode, BlastPacket::decode, BlastPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, SyncSpellsPacket.class,
                SyncSpellsPacket::encode, SyncSpellsPacket::decode, SyncSpellsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, FreezePacket.class,
                FreezePacket::encode, FreezePacket::decode, FreezePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, FxPacket.class,
                FxPacket::encode, FxPacket::decode, FxPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, SelectSpellPacket.class,
                SelectSpellPacket::encode, SelectSpellPacket::decode, SelectSpellPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
}
