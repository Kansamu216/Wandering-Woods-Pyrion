package dev.kansamu.pyrion.forge.starter;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Locale;
import java.util.Map;

/**
 * Server-owned progress ledger for the Forge survival route.
 *
 * <p>The ledger deliberately lives under vanilla persisted player data. That
 * keeps the route stable across autosaves, reconnects, deaths and player clone
 * events without adding a world-specific capability or changing worldgen.</p>
 */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SurvivalProgressionRuntime {
    public static final String ROOT_TAG = "pyrion_survival_progression";
    public static final String VERSION_TAG = "version";
    public static final String PHASE_TAG = "phase";
    public static final String STARTED_TAG = "started";
    public static final String GUIDE_RECEIVED_TAG = "guide_received";
    public static final String GUIDE_OPENED_TAG = "guide_opened";
    public static final String RESEARCH_STARTED_TAG = "research_started";
    public static final String RESEARCH_COMPLETED_TAG = "research_completed";
    public static final String REGION_TAG = "regions";
    public static final String BOSS_TAG = "bosses";
    public static final String LAST_REGION_TAG = "last_region";
    public static final String LAST_BOSS_TAG = "last_boss";
    public static final String WORKSHOP_RETURNED_TAG = "workshop_returned";

    public static final int CURRENT_VERSION = 1;

    private static final Map<String, String> BIOME_TO_REGION = Map.ofEntries(
            Map.entry("highwood", "woodland"),
            Map.entry("ridgewood", "woodland"),
            Map.entry("forest_bank", "woodland"),
            Map.entry("forest_edge", "woodland"),
            Map.entry("flooded_valley", "woodland"),
            Map.entry("fig_bank", "woodland"),
            Map.entry("plum_glade", "woodland"),
            Map.entry("banyan_grove", "woodland"),
            Map.entry("firefly_wood", "woodland"),
            Map.entry("glowroot_grotto", "woodland"),
            Map.entry("hanging_forest", "woodland"),
            Map.entry("underriver", "woodland"),
            Map.entry("elan", "elan"),
            Map.entry("elan_heights", "elan"),
            Map.entry("sova", "sova"),
            Map.entry("sova_glacier", "sova"),
            Map.entry("lossa", "lossa"),
            Map.entry("lossa_rift", "lossa"),
            Map.entry("sinter_springs", "geothermal_canyon"),
            Map.entry("geothermal_canyon", "geothermal_canyon"));

    private SurvivalProgressionRuntime() {
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            return;
        }
        markStarted(player);
        syncGuideReceived(player);
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        CompoundTag oldData = event.getOriginal().getPersistentData();
        CompoundTag oldPersistent = oldData.getCompound(Player.PERSISTED_NBT_TAG);
        if (!oldPersistent.contains(ROOT_TAG)) {
            return;
        }

        CompoundTag newData = event.getEntity().getPersistentData();
        CompoundTag newPersistent = newData.getCompound(Player.PERSISTED_NBT_TAG);
        newPersistent.put(ROOT_TAG, oldPersistent.getCompound(ROOT_TAG).copy());
        newData.put(Player.PERSISTED_NBT_TAG, newPersistent);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide
                || event.player.tickCount % 20 != 0) {
            return;
        }
        syncGuideReceived(event.player);
        scanCurrentRegion(event.player);
    }

    public static void markStarted(Player player) {
        CompoundTag state = state(player);
        state.putBoolean(STARTED_TAG, true);
        advancePhase(state, 1);
        writeState(player, state);
    }

    public static void markGuideReceived(Player player) {
        CompoundTag state = state(player);
        state.putBoolean(GUIDE_RECEIVED_TAG, true);
        advancePhase(state, 1);
        writeState(player, state);
    }

    public static void markGuideOpened(Player player) {
        CompoundTag state = state(player);
        state.putBoolean(GUIDE_RECEIVED_TAG, true);
        state.putBoolean(GUIDE_OPENED_TAG, true);
        advancePhase(state, 2);
        writeState(player, state);
    }

    public static void markResearchStarted(Player player) {
        CompoundTag state = state(player);
        state.putBoolean(RESEARCH_STARTED_TAG, true);
        advancePhase(state, 2);
        writeState(player, state);
    }

    public static void markResearchCompleted(Player player) {
        CompoundTag state = state(player);
        state.putBoolean(RESEARCH_STARTED_TAG, true);
        state.putBoolean(RESEARCH_COMPLETED_TAG, true);
        advancePhase(state, 3);
        writeState(player, state);
    }

    public static void markWorkshopReturned(Player player) {
        CompoundTag state = state(player);
        state.putBoolean(WORKSHOP_RETURNED_TAG, true);
        advancePhase(state, 6);
        writeState(player, state);
    }

    public static void markBossCompletion(Player player, String bossId) {
        String normalized = normalizeId(bossId, "boss");
        CompoundTag state = state(player);
        CompoundTag bosses = state.getCompound(BOSS_TAG);
        bosses.putBoolean(normalized, true);
        state.put(BOSS_TAG, bosses);
        state.putString(LAST_BOSS_TAG, normalized);
        advancePhase(state, 5);
        writeState(player, state);
    }

    public static void markRegionEntered(Player player, String regionId) {
        String normalized = normalizeId(regionId, "region");
        CompoundTag state = state(player);
        CompoundTag regions = state.getCompound(REGION_TAG);
        regions.putBoolean(normalized, true);
        state.put(REGION_TAG, regions);
        state.putString(LAST_REGION_TAG, normalized);
        advancePhase(state, 4);
        writeState(player, state);
    }

    public static boolean hasStarted(Player player) {
        return state(player).getBoolean(STARTED_TAG);
    }

    public static boolean hasGuideReceived(Player player) {
        return state(player).getBoolean(GUIDE_RECEIVED_TAG);
    }

    public static boolean hasGuideOpened(Player player) {
        return state(player).getBoolean(GUIDE_OPENED_TAG);
    }

    public static boolean hasResearchStarted(Player player) {
        return state(player).getBoolean(RESEARCH_STARTED_TAG);
    }

    public static boolean hasResearchCompleted(Player player) {
        return state(player).getBoolean(RESEARCH_COMPLETED_TAG);
    }

    public static boolean hasRegion(Player player, String regionId) {
        return state(player).getCompound(REGION_TAG).getBoolean(normalizeId(regionId, "region"));
    }

    public static boolean hasBoss(Player player, String bossId) {
        return state(player).getCompound(BOSS_TAG).getBoolean(normalizeId(bossId, "boss"));
    }

    public static boolean hasAnyBoss(Player player) {
        return !state(player).getCompound(BOSS_TAG).isEmpty();
    }

    public static boolean hasReturnedToWorkshop(Player player) {
        return state(player).getBoolean(WORKSHOP_RETURNED_TAG);
    }

    public static int phase(Player player) {
        return state(player).getInt(PHASE_TAG);
    }

    public static boolean isClosedLoop(Player player) {
        CompoundTag state = state(player);
        return state.getBoolean(STARTED_TAG)
                && state.getBoolean(GUIDE_RECEIVED_TAG)
                && state.getBoolean(GUIDE_OPENED_TAG)
                && state.getBoolean(RESEARCH_COMPLETED_TAG)
                && !state.getCompound(REGION_TAG).isEmpty()
                && !state.getCompound(BOSS_TAG).isEmpty()
                && state.getBoolean(WORKSHOP_RETURNED_TAG);
    }

    private static void syncGuideReceived(Player player) {
        CompoundTag persistent = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        boolean marker = persistent.getBoolean("pyrion_received_journal")
                || player.getInventory().countItem(PyrionForgeExtendedRegistries.WORKSHOP_GUIDE.get()) > 0;
        if (marker && !hasGuideReceived(player)) {
            markGuideReceived(player);
        }
    }

    // The outer sea is outside the playable map and grants no exploration credit.
    static String regionForBiome(ResourceLocation biome) {
        return PyrionIds.MOD_ID.equals(biome.getNamespace()) ? BIOME_TO_REGION.get(biome.getPath()) : null;
    }

    private static void scanCurrentRegion(Player player) {
        if (!(player.level() instanceof ServerLevel level)
                || !level.dimension().location().toString().equals(PyrionIds.MOD_ID + ":wandering_woods")) {
            return;
        }
        level.getBiome(player.blockPosition()).unwrapKey().ifPresent(key -> {
            String region = regionForBiome(key.location());
            if (region != null && !region.equals(state(player).getString(LAST_REGION_TAG))) {
                markRegionEntered(player, region);
            }
        });
    }

    private static CompoundTag state(Player player) {
        CompoundTag persistent = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag state = persistent.getCompound(ROOT_TAG);
        state.putInt(VERSION_TAG, CURRENT_VERSION);
        persistent.put(ROOT_TAG, state);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persistent);
        return state;
    }

    private static void writeState(Player player, CompoundTag state) {
        CompoundTag persistent = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persistent.put(ROOT_TAG, state.copy());
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persistent);
    }

    private static void advancePhase(CompoundTag state, int phase) {
        state.putInt(PHASE_TAG, Math.max(state.getInt(PHASE_TAG), phase));
    }

    private static String normalizeId(String value, String kind) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(kind + " id cannot be blank");
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
