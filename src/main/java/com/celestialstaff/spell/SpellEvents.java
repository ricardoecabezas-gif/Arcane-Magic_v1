package com.celestialstaff.spell;

import com.celestialstaff.CelestialStaffMod;
import com.celestialstaff.ModItems;
import com.celestialstaff.StaffConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

/** Maná (regeneración + sincronización), copia de datos al morir, inmunidad a tus propios rayos y libros en cofres. */
@Mod.EventBusSubscriber(modid = CelestialStaffMod.MODID)
public final class SpellEvents {

    private SpellEvents() {
    }

    // ------------------------------------------------------------------ maná

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) {
            return;
        }
        float max = SpellData.maxMana();
        float mana = SpellData.mana(sp);
        if (mana < max) {
            SpellData.setMana(sp, mana + StaffConfig.MANA_REGEN.get().floatValue() / 20.0F);
        } else if (mana > max) {
            SpellData.setMana(sp, max);
        }
        if (sp.tickCount % 10 == 0) {
            SpellData.sync(sp);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SpellData.sync(sp);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SpellData.sync(sp);
        }
    }

    @SubscribeEvent
    public static void onChangeDim(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SpellData.sync(sp);
        }
    }

    /** Los hechizos aprendidos se conservan al morir. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        Player oldP = event.getOriginal();
        Player newP = event.getEntity();
        CompoundTag oldData = oldP.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (oldData.contains("celestialstaff")) {
            CompoundTag persisted = newP.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            persisted.put("celestialstaff", oldData.getCompound("celestialstaff").copy());
            newP.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        }
    }

    /** Tus propios rayos de la Tormenta del Juicio no te dañan. */
    @SubscribeEvent
    public static void onLightning(EntityStruckByLightningEvent event) {
        if (event.getLightning().getCause() != null && event.getLightning().getCause() == event.getEntity()) {
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ libros en cofres

    private static final Set<String> COMMON_CHESTS = Set.of(
            "chests/simple_dungeon", "chests/abandoned_mineshaft", "chests/desert_pyramid", "chests/jungle_temple",
            "chests/pillager_outpost", "chests/ruined_portal", "chests/shipwreck_treasure", "chests/buried_treasure",
            "chests/igloo_chest", "chests/underwater_ruin_big", "chests/village/village_temple",
            "chests/village/village_cartographer");

    private static final Set<String> RARE_CHESTS = Set.of(
            "chests/stronghold_library", "chests/stronghold_corridor", "chests/woodland_mansion", "chests/ancient_city",
            "chests/bastion_treasure", "chests/end_city_treasure", "chests/nether_bridge", "chests/bastion_other");

    @SubscribeEvent
    public static void onLootLoad(LootTableLoadEvent event) {
        if (!StaffConfig.BOOKS_IN_CHESTS.get()) {
            return;
        }
        ResourceLocation id = event.getName();
        if (!"minecraft".equals(id.getNamespace())) {
            return;
        }
        boolean common = COMMON_CHESTS.contains(id.getPath());
        boolean rare = RARE_CHESTS.contains(id.getPath());
        if (!common && !rare) {
            return;
        }
        //                         vacío  sanación  fuego  hielo  tierra  tormenta
        int[] w = common ? new int[]{56, 16, 11, 11, 5, 1} : new int[]{30, 14, 14, 14, 12, 6};
        LootPool pool = LootPool.lootPool()
                .name("celestialstaff_spell_books")
                .setRolls(ConstantValue.exactly(1))
                .add(EmptyLootItem.emptyItem().setWeight(w[0]))
                .add(LootItem.lootTableItem(ModItems.SPELL_BOOK_HEAL.get()).setWeight(w[1]))
                .add(LootItem.lootTableItem(ModItems.SPELL_BOOK_FIRE.get()).setWeight(w[2]))
                .add(LootItem.lootTableItem(ModItems.SPELL_BOOK_ICE.get()).setWeight(w[3]))
                .add(LootItem.lootTableItem(ModItems.SPELL_BOOK_EARTH.get()).setWeight(w[4]))
                .add(LootItem.lootTableItem(ModItems.SPELL_BOOK_STORM.get()).setWeight(w[5]))
                .build();
        event.getTable().addPool(pool);
    }
}
