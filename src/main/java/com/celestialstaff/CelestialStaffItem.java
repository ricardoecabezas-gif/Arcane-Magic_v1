package com.celestialstaff;

import com.celestialstaff.spell.Spell;
import com.celestialstaff.spell.SpellCasting;
import com.celestialstaff.spell.SpellData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Báculo Celestial.
 * L = rueda de hechizos. Mantener click derecho = cargar el hechizo elegido. Soltar = lanzarlo.
 */
public class CelestialStaffItem extends Item {

    private static final String SPELL_TAG = "Spell";

    public CelestialStaffItem(Properties properties) {
        super(properties);
    }

    public static Spell getSpell(ItemStack stack) {
        if (stack.hasTag() && stack.getTag().contains(SPELL_TAG)) {
            return Spell.byId(stack.getTag().getInt(SPELL_TAG));
        }
        return Spell.CELESTIAL;
    }

    public static void setSpell(ItemStack stack, Spell spell) {
        stack.getOrCreateTag().putInt(SPELL_TAG, spell.id());
    }

    // SPEAR = en tercera persona levanta el brazo con el báculo en alto mientras carga
    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Spell spell = getSpell(stack);

        Component problem = null;
        if (!SpellData.isUnlocked(player, spell)) {
            problem = Component.translatable("message.celestialstaff.locked", spell.displayName());
        } else if (SpellData.cooldownLeft(player, spell) > 0) {
            float secs = SpellData.cooldownLeft(player, spell) / 20.0F;
            problem = Component.translatable("message.celestialstaff.cooldown", spell.displayName(),
                    String.format("%.1f", secs));
        } else if (!SpellData.hasMana(player, spell)) {
            problem = Component.translatable("message.celestialstaff.no_mana", SpellData.manaCost(spell));
        }
        if (problem != null) {
            if (!level.isClientSide) {
                player.displayClientMessage(problem.copy().withStyle(ChatFormatting.RED), true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.SPELL_DENY.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
            }
            return InteractionResultHolder.fail(stack);
        }

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        Spell spell = getSpell(stack);
        int charged = getUseDuration(stack) - remaining;
        float progress = Mth.clamp(charged / (float) spell.fullChargeTicks(), 0.0F, 1.0F);

        if (level.isClientSide) {
            ChargeFx.tick(level, entity, spell, progress, charged);
            return;
        }
        if (!(entity instanceof ServerPlayer player)) {
            return;
        }
        SpellCasting.tick(player, spell, charged);
        if (charged % 2 == 0) {
            player.displayClientMessage(buildBar(spell, progress, charged >= spell.minChargeTicks()), true);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        Spell spell = getSpell(stack);
        int charged = getUseDuration(stack) - timeLeft;
        player.displayClientMessage(Component.empty(), true);

        if (!SpellData.hasMana(player, spell)) {
            SpellCasting.cancel(player);
            player.displayClientMessage(Component.translatable("message.celestialstaff.no_mana", SpellData.manaCost(spell))
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (SpellCasting.release(player, spell, charged)) {
            SpellData.spend(player, spell);
            SpellData.startCooldown(player, spell);
            SpellData.sync(player);
        }
    }

    private static Component buildBar(Spell spell, float progress, boolean canCast) {
        if (progress >= 1.0F) {
            return Component.translatable("message.celestialstaff.ready", spell.displayName())
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        }
        int total = 20;
        int filled = Math.round(progress * total);
        int color = spell.color();
        return Component.literal("█".repeat(filled)).withStyle(s -> s.withColor(canCast ? color : 0x888888))
                .append(Component.literal("█".repeat(total - filled)).withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(" " + Math.round(progress * 100.0F) + "%").withStyle(ChatFormatting.WHITE));
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        Spell spell = getSpell(stack);
        tooltip.add(Component.translatable("tooltip.celestialstaff.selected", spell.displayName()));
        tooltip.add(Component.translatable("tooltip.celestialstaff.rarity", spell.rarity().displayName()));
        tooltip.add(Component.translatable("tooltip.celestialstaff.line1").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.celestialstaff.line2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.celestialstaff.line3").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
