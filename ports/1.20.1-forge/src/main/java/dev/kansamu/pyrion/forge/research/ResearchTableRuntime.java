package dev.kansamu.pyrion.forge.research;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.research.flask.ResearchFieldFlask;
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
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;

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
    private static final String INPUT_SLOTS_TAG = "input_slots";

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
                .filter(recipe -> transformsInput(recipe) || !isCompleted(player, recipe.getId()))
                .filter(recipe -> !recipe.getIngredients().isEmpty())
                .filter(recipe -> recipe.getIngredients().get(0).test(player.getMainHandItem()))
                .sorted(Comparator.comparing(recipe -> recipe.getId().toString()))
                .toList();

        for (ForgeResearchRecipe candidate : candidates) {
            int[] slots = findInputSlots(player, candidate);
            if (slots.length == 0) {
                continue;
            }

            CompoundTag state = state(player);
            // The legacy probe pays at activation. Infusions always settle on the final beat.
            if (deferred(candidate)) {
                state.putIntArray(INPUT_SLOTS_TAG, slots);
            } else {
                state.remove(INPUT_SLOTS_TAG);
                consumeMarkedInputs(player, candidate, slots);
            }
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

        Optional<ForgeResearchRecipe> recipe = findRecipe(level, state.getString(RECIPE_TAG));
        if (recipe.isEmpty() || !level.dimension().location().toString().equals(state.getString(TABLE_DIMENSION_TAG))) {
            clearActive(state, player);
            return false;
        }
        BlockPos tablePos = new BlockPos(
                state.getInt(TABLE_X_TAG), state.getInt(TABLE_Y_TAG), state.getInt(TABLE_Z_TAG));
        if (!level.isLoaded(tablePos)
                || !level.getBlockState(tablePos).is(PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get())) {
            clearActive(state, player);
            return false;
        }

        int progress = state.getInt(PROGRESS_TAG) + 1;
        if (progress < duration(recipe.get())) {
            state.putInt(PROGRESS_TAG, progress);
            writeState(player, state);
            return true;
        }

        boolean hasSlots = state.contains(INPUT_SLOTS_TAG);
        if (deferred(recipe.get()) != hasSlots
                || (hasSlots && !settleInputs(player, recipe.get(), state.getIntArray(INPUT_SLOTS_TAG)))) {
            clearActive(state, player);
            return false;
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

    private static boolean transformsInput(ForgeResearchRecipe recipe) {
        return recipe.getId().getNamespace().equals(PyrionIds.MOD_ID)
                && recipe.getId().getPath().startsWith("research/") && recipe.spec().result().isPresent();
    }

    private static boolean deferred(ForgeResearchRecipe recipe) {
        return transformsInput(recipe) || recipe.spec().cells().stream().anyMatch(cell -> cell.pyrion() > 0);
    }

    private static boolean settleInputs(Player player, ForgeResearchRecipe recipe, int[] slots) {
        if (slots.length != recipe.getIngredients().size() || slots.length == 0) return false;
        var inventory = player.getInventory();
        int[] used = new int[inventory.getContainerSize()];
        // A later missing specimen must cancel even a successful drain of an earlier cell.
        ItemStack[] drained = new ItemStack[slots.length];
        for (int i = 0; i < slots.length; i++) {
            int slot = slots[i];
            if (slot < 0 || slot >= used.length) return false;
            ItemStack stack = inventory.getItem(slot);
            if (++used[slot] > stack.getCount() || !recipe.getIngredients().get(i).test(stack)) return false;
            int cost = recipe.spec().cells().get(i).pyrion();
            if (cost > 0) {
                drained[i] = stack.copy();
                if (!ResearchFieldFlask.drainDose(drained[i], cost, FluidAction.EXECUTE)) return false;
            }
        }
        for (int i = 0; i < slots.length; i++) {
            if (drained[i] != null) inventory.setItem(slots[i], drained[i]);
        }
        consumeMarkedInputs(player, recipe, slots);
        return true;
    }

    private static int[] findInputSlots(Player player, ForgeResearchRecipe recipe) {
        int[] remaining = new int[player.getInventory().getContainerSize()];
        for (int slot = 0; slot < remaining.length; slot++) {
            remaining[slot] = player.getInventory().getItem(slot).getCount();
        }

        int[] slots = new int[recipe.getIngredients().size()];
        int held = player.getInventory().selected;
        slots[0] = held;
        remaining[held]--;
        for (int i = 1; i < recipe.getIngredients().size(); i++) {
            Ingredient ingredient = recipe.getIngredients().get(i);
            int cost = recipe.spec().cells().get(i).pyrion();
            int found = -1;
            for (int slot = 0; slot < remaining.length; slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (remaining[slot] > 0 && ingredient.test(stack)
                        && (cost == 0 || ResearchFieldFlask.drainDose(stack, cost, FluidAction.SIMULATE))) {
                    found = slot;
                    break;
                }
            }
            if (found < 0) {
                return new int[0];
            }
            remaining[found]--;
            slots[i] = found;
        }
        return slots;
    }

    private static void consumeMarkedInputs(Player player, ForgeResearchRecipe recipe, int[] slots) {
        List<ItemStack> returns = new ArrayList<>();
        for (int index = 0; index < recipe.spec().cells().size(); index++) {
            boolean replaceOrigin = index == 0 && transformsInput(recipe);
            if (!replaceOrigin && !recipe.spec().cells().get(index).consume()) continue;
            ItemStack consumed = player.getInventory().removeItem(slots[index], 1);
            if (replaceOrigin) continue;
            ItemStack remainder = consumed.getCraftingRemainingItem();
            // Four ported regional vials are still plain items, unlike the tide vial.
            if (remainder.isEmpty() && (consumed.is(PyrionForgeContentCoverageRegistries.ECHO_VIAL.get())
                    || consumed.is(PyrionForgeContentCoverageRegistries.CINDER_VIAL.get())
                    || consumed.is(PyrionForgeContentCoverageRegistries.RIME_VIAL.get())
                    || consumed.is(PyrionForgeContentCoverageRegistries.DRIFT_VIAL.get()))) {
                remainder = new ItemStack(PyrionForgeRegistries.SEALED_VIAL.get());
            }
            if (!remainder.isEmpty()) returns.add(remainder);
        }
        returns.forEach(stack -> ItemHandlerHelper.giveItemToPlayer(player, stack));
    }

    private static void finishResearch(Player player, CompoundTag state, ForgeResearchRecipe recipe) {
        CompoundTag completed = state.getCompound(COMPLETED_TAG);
        completed.putBoolean(recipe.getId().toString(), true);
        state.put(COMPLETED_TAG, completed);
        clearActive(state, player);
        SurvivalProgressionRuntime.markResearchCompleted(player);

        ItemStack result = recipe.getResultItem(player.level().registryAccess());
        if (!result.isEmpty()) ItemHandlerHelper.giveItemToPlayer(player, result);
    }

    private static void clearActive(CompoundTag state, Player player) {
        state.putBoolean(ACTIVE_TAG, false);
        state.remove(RECIPE_TAG);
        state.remove(INPUT_SLOTS_TAG);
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
