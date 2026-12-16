package com.celestialstaff.spell;

import com.celestialstaff.ModSounds;
import com.celestialstaff.network.FreezePacket;
import com.celestialstaff.network.FxPacket;
import com.celestialstaff.network.ModNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Enemigos congelados por los picos de hielo: no se mueven, no atacan y se ven dentro de un bloque de hielo. */
public final class FreezeManager {

    private static final Map<LivingEntity, Integer> FROZEN = new LinkedHashMap<>();

    private FreezeManager() {
    }

    public static void freeze(LivingEntity e, int ticks) {
        Integer prev = FROZEN.get(e);
        if (prev != null && prev >= ticks) {
            return;
        }
        FROZEN.put(e, ticks);
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks + 5, 9, false, false, true));
        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks + 5, 9, false, false, true));
        e.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, ticks + 5, 4, false, false, true));
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e), new FreezePacket(e.getId(), ticks));
    }

    public static boolean isFrozen(LivingEntity e) {
        return FROZEN.containsKey(e);
    }

    static void tick() {
        if (FROZEN.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<LivingEntity, Integer>> it = FROZEN.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Integer> en = it.next();
            LivingEntity e = en.getKey();
            int left = en.getValue() - 1;
            if (!e.isAlive() || e.isRemoved()) {
                it.remove();
                continue;
            }
            if (left <= 0) {
                it.remove();
                thaw(e);
                continue;
            }
            en.setValue(left);

            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(0.0, Math.min(0.0, v.y), 0.0);
            if (e instanceof Player) {
                e.hurtMarked = true;
            }
            if (e instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.setTarget(null);
            }
            // efecto de escarcha vanilla (tiembla y se ve congelado)
            e.setTicksFrozen(Math.max(e.getTicksFrozen(), e.getTicksRequiredToFreeze() + 2));
        }
    }

    private static void thaw(LivingEntity e) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e), new FreezePacket(e.getId(), 0));
        if (e.level() instanceof ServerLevel sl) {
            sl.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.ICE_SHATTER.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            FxPacket.send(sl, e.getX(), e.getY(), e.getZ(), 64,
                    new FxPacket(FxPacket.ICE_SHATTER, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), e.getBbWidth() + 0.4F, 0));
        }
    }

    static void clear() {
        FROZEN.clear();
    }
}
