package com.celestialstaff.network;

import com.celestialstaff.CelestialStaffItem;
import com.celestialstaff.ModSounds;
import com.celestialstaff.spell.Spell;
import com.celestialstaff.spell.SpellData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: el jugador eligió un hechizo en la rueda. */
public record SelectSpellPacket(int spellId) {

    public static void encode(SelectSpellPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.spellId);
    }

    public static SelectSpellPacket decode(FriendlyByteBuf buf) {
        return new SelectSpellPacket(buf.readVarInt());
    }

    public static void handle(SelectSpellPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.spellId < 0 || msg.spellId >= Spell.VALUES.length) {
                return;
            }
            Spell spell = Spell.byId(msg.spellId);
            if (!SpellData.isUnlocked(player, spell)) {
                return;
            }
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.getItem() instanceof CelestialStaffItem) {
                    if (player.isUsingItem() && player.getUsedItemHand() == hand) {
                        player.stopUsingItem();
                    }
                    CelestialStaffItem.setSpell(stack, spell);
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                            ModSounds.WHEEL_SELECT.get(), SoundSource.PLAYERS, 0.5F, 1.0F);
                    return;
                }
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
