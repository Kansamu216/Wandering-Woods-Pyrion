package dev.kansamu.pyrion.forge.research;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.starter.SurvivalProgressionRuntime;
import dev.kansamu.pyrion.recipes.forge1201.ForgeResearchRecipe;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Server-authoritative runtime for the Forge research table.
 *
 * <p>The 1.20.1 port keeps the research table as a coverage block, so the
 * session is stored in the player's persisted data. This also makes the
 * state survive a server reload without adding a second block-entity or
 * changing the existing registration surface.</p>
 */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ResearchTableRuntime {
    public static final String ROOT_TAG = "pyrion_research";
    public static final String ACTIVE_TAG = "active";
    public static final String RECIPE_TAG = "recipe";
    public static final String PROGRESS_TAG = "progress";
    public static final String STARTED_TAG = "started";
    public static final String TABLE_DIMENSION_TAG = "table_dimension";
    public static final String TABLE_X_TAG = "table_x";
    public static final String TABLE_Y_TAG = "table_y";
    public static final String TABLE_Z_TAG = "table_z";
    public static final String COMPLETED_TAG = "completed";

    private ResearchTableRuntime() {
    }

    @SubscribeEvent
    public static void onResearchTableRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
                || event.getLevel().isClientSide
                || !event.getLevel().getBlockState(event.getPos()).is(PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get())) {
            return;
        }

        if (SurvivalProgressionRuntime.hasAnyBoss(event.getEntity())) {
            SurvivalProgressionRuntime.markWorkshopReturned(event.getEntity());
        }
        beginResearch(event.getEntity(), event.getPos());
        ResearchTableMenu.open(event.getEntity(), event.getPos());
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.player.level().isClientSide) {
            tickResearch(event.player);
        }
    }

    /** Starts the first eligible recipe whose first cell matches the held item. */
    public static boolean beginResearch(Player player, BlockPos tablePos) {
        if (!(player.level() instanceof ServerLevel level)
                || !level.getBlockState(tablePos).is(PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get())
                || hasActiveResearch(player)) {
            return false;
        }

        List<ForgeResearchRecipe> candidates = level.getRecipeManager()
                .getAllRecipesFor(PyrionForgeRecipeRegistries.RESEARCH_TYPE.get())
                .stream()
                .filter(recipe -> !isCompleted(player, recipe.getId()))
                .filter(recipe -> !recipe.getIngredients().isEmpty())
                .filter(recipe -> recipe.getIngredients().get(0).test(player.getMainHandItem()))
                .sorted(Comparator.comparing(recipe -> recipe.getId().toString()))
                .toList();

        for (ForgeResearchRecipe candidate : candidates) {
            List<Integer> slots = findInputSlots(player, candidate);
            if (slots.isEmpty()) {
                continue;
            }

            consumeMarkedInputs(player, candidate, slots);
            CompoundTag state = state(player);
            state.putBoolean(ACTIVE_TAG, true);
            state.putString(RECIPE_TAG, candidate.getId().toString());
            state.putInt(PROGRESS_TAG, 0);
            state.putLong(STARTED_TAG, level.getGameTime());
            state.putString(TABLE_DIMENSION_TAG, level.dimension().location().toString());
            state.putInt(TABLE_X_TAG, tablePos.getX());
            state.putInt(TABLE_Y_TAG, tablePos.getY());
            state.putInt(TABLE_Z_TAG, tablePos.getZ());
            writeState(player, state);
            SurvivalProgressionRuntime.markResearchStarted(player);
            return true;
        }
        return false;
    }

    /** Advances one server tick and completes the recipe when its beat timeline ends. */
    public static boolean tickResearch(Player player) {
        CompoundTag state = state(player);
        if (!state.getBoolean(ACTIVE_TAG) || !(player.level() instanceof ServerLevel level)) {
            return false;
        }

        if (!level.dimension().location().toString().equals(state.getString(TABLE_DIMENSION_TAG))) {
            return false;
        }
        BlockPos tablePos = new BlockPos(
                state.getInt(TABLE_X_TAG), state.getInt(TABLE_Y_TAG), state.getInt(TABLE_Z_TAG));
        if (!level.getBlockState(tablePos).is(PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get())) {
            clearActive(state, player);
            return false;
        }

        Optional<ForgeResearchRecipe> recipe = findRecipe(level, state.getString(RECIPE_TAG));
        if (recipe.isEmpty()) {
            return false;
        }

        int progress = state.getInt(PROGRESS_TAG) + 1;
        if (progress < duration(recipe.get())) {
            state.putInt(PROGRESS_TAG, progress);
            writeState(player, state);
            return true;
        }

        finishResearch(player, state, recipe.get());
        return true;
    }

    public static boolean hasActiveResearch(Player player) {
        return state(player).getBoolean(ACTIVE_TAG);
    }

    public static int progress(Player player) {
        return state(player).getInt(PROGRESS_TAG);
    }

    public static int activeDuration(Player player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return 1;
        }
        return findRecipe(level, state(player).getString(RECIPE_TAG))
                .map(ResearchTableRuntime::duration)
                .orElse(1);
    }

    public static int duration(ForgeResearchRecipe recipe) {
        return recipe.spec().beats().stream()
                .mapToInt(beat -> beat.tick() + beat.duration())
                .max()
                .orElse(1);
    }

    public static boolean isCompleted(Player player, ResourceLocation recipeId) {
        return state(player).getCompound(COMPLETED_TAG).getBoolean(recipeId.toString());
    }

    private static Optional<ForgeResearchRecipe> findRecipe(ServerLevel level, String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        try {
            ResourceLocation recipeId = ResourceLocation.tryParse(id);
            if (recipeId == null) {
                return Optional.empty();
            }
            return level.getRecipeManager().byKey(recipeId)
                    .filter(ForgeResearchRecipe.class::isInstance)
                    .map(ForgeResearchRecipe.class::cast);
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }

    private static List<Integer> findInputSlots(Player player, ForgeResearchRecipe recipe) {
        int[] remaining = new int[player.getInventory().getContainerSize()];
        for (int slot = 0; slot < remaining.length; slot++) {
            remaining[slot] = player.getInventory().getItem(slot).getCount();
        }

        List<Integer> slots = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            int found = -1;
            for (int slot = 0; slot < remaining.length; slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (remaining[slot] > 0 && ingredient.test(stack)) {
                    found = slot;
                    break;
                }
            }
            if (found < 0) {
                return List.of();
            }
            remaining[found]--;
            slots.add(found);
        }
        return slots;
    }

    private static void consumeMarkedInputs(Player player, ForgeResearchRecipe recipe, List<Integer> slots) {
        for (int index = 0; index < recipe.spec().cells().size(); index++) {
            if (!recipe.spec().cells().get(index).consume()) {
                continue;
            }
            int slot = slots.get(index);
            player.getInventory().getItem(slot).shrink(1);
        }
    }

    private static void finishResearch(Player player, CompoundTag state, ForgeResearchRecipe recipe) {
        CompoundTag completed = state.getCompound(COMPLETED_TAG);
        completed.putBoolean(recipe.getId().toString(), true);
        state.put(COMPLETED_TAG, completed);
        clearActive(state, player);
        SurvivalProgressionRuntime.markResearchCompleted(player);

        ItemStack result = recipe.getResultItem(player.level().registryAccess());
        if (!result.isEmpty()) {
            ItemStack reward = result.copy();
            if (!player.addItem(reward) && !reward.isEmpty()) {
                player.drop(reward, false);
            }
        }
    }

    private static void clearActive(CompoundTag state, Player player) {
        state.putBoolean(ACTIVE_TAG, false);
        state.remove(RECIPE_TAG);
        state.remove(PROGRESS_TAG);
        state.remove(STARTED_TAG);
        state.remove(TABLE_DIMENSION_TAG);
        state.remove(TABLE_X_TAG);
        state.remove(TABLE_Y_TAG);
        state.remove(TABLE_Z_TAG);
        writeState(player, state);
    }

    private static CompoundTag state(Player player) {
        CompoundTag persistent = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag state = persistent.getCompound(ROOT_TAG);
        persistent.put(ROOT_TAG, state);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persistent);
        return state;
    }

    private static void writeState(Player player, CompoundTag state) {
        CompoundTag persistent = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persistent.put(ROOT_TAG, state.copy());
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persistent);
    }
}
