package com.celestialstaff;

import com.celestialstaff.network.FxPacket;
import com.celestialstaff.spell.Spell;
import com.celestialstaff.spell.SpellData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Libro de hechizo: click derecho con él en la mano para aprender la habilidad (el libro se consume). */
public class SpellBookItem extends Item {

    private final Spell spell;

    public SpellBookItem(Spell spell, Properties properties) {
        super(properties);
        this.spell = spell;
    }

    public Spell spell() {
        return spell;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId(stack)).withStyle(s -> s.withColor(spell.rarity().color()));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (SpellData.isUnlocked(player, spell)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.celestialstaff.already_known", spell.displayName())
                        .withStyle(ChatFormatting.YELLOW), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        ServerPlayer sp = (ServerPlayer) player;
        SpellData.unlock(sp, spell);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        ServerLevel sl = (ServerLevel) level;
        sl.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.SPELL_LEARN.get(), SoundSource.PLAYERS, 1.4F, 1.0F);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 0.8F);
        FxPacket.send(sl, player.getX(), player.getY(), player.getZ(), 64,
                new FxPacket(FxPacket.BOOK_LEARN, player.getX(), player.getY(), player.getZ(), 0.0F, spell.id()));

        sp.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 20));
        sp.connection.send(new ClientboundSetTitleTextPacket(Component.literal("✦ ").append(spell.displayName()).append(" ✦")));
        sp.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.celestialstaff.learned_sub")
                .withStyle(ChatFormatting.GRAY)));
        player.displayClientMessage(Component.translatable("message.celestialstaff.learned", spell.displayName())
                .withStyle(ChatFormatting.LIGHT_PURPLE), false);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(spell.rarity().displayName());
        tooltip.add(Component.translatable("tooltip.celestialstaff.book_spell", spell.displayName()));
        tooltip.add(spell.description().withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.celestialstaff.mana_cost", SpellData.manaCost(spell))
                .withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("tooltip.celestialstaff.book_use").withStyle(ChatFormatting.DARK_PURPLE,
                ChatFormatting.ITALIC));
    }
}
