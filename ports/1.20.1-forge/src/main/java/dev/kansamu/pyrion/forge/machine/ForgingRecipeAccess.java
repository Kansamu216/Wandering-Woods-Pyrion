package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.recipes.forge1201.ForgeForgingRecipe;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;

/** RecipeManager bridge for the Forge 1.20.1 forging table. */
public final class ForgingRecipeAccess {
    private ForgingRecipeAccess() {
    }

    // The port's driven gear belongs to the assembly table, even for fitting recipes.
    static boolean assemblyResult(ItemStack result) {
        var id = BuiltInRegistries.ITEM.getKey(result.getItem());
        return PyrionIds.MOD_ID.equals(id.getNamespace()) && id.getPath().startsWith("driven_");
    }

    static boolean forForge(ForgeForgingRecipe recipe, ItemStack result) {
        if (recipe.ticks() <= 0 || recipe.pyrionCost() < 0 || result.isEmpty()
                || result.getCount() > result.getMaxStackSize() || assemblyResult(result)) return false;
        return !recipe.upgrade() || (result.is(PyrionForgeExtendedRegistries.PRECISION_SAIL_HUB.get().asItem())
                && result.getCount() == 1);
    }

    static boolean validBase(ForgeForgingRecipe recipe, ItemStack stack) {
        return !recipe.upgrade() || stack.is(PyrionForgeMachineRegistries.SAIL_HUB_ITEM);
    }

    static boolean canFeed(ForgingTableBlockEntity table, int slot, ItemStack incoming) {
        Level level = table.getLevel();
        if (level == null || incoming.isEmpty()) return false;
        ItemStack base = slot == 0 ? incoming : table.material(0);
        for (var recipe : level.getRecipeManager().getAllRecipesFor(PyrionForgeRecipeRegistries.FORGING_TYPE.get())) {
            if (slot >= recipe.inputs().size() || !recipe.inputs().get(slot).ingredient().test(incoming)
                    || (!base.isEmpty() && !validBase(recipe, base))
                    || !forForge(recipe, recipe.getResultItem(level.registryAccess()))) continue;
            boolean compatible = true;
            for (int i = 0; i < 4; i++) {
                ItemStack other = table.material(i);
                if (i == slot || other.isEmpty()) continue;
                if (i >= recipe.inputs().size() || !recipe.inputs().get(i).ingredient().test(other)) {
                    compatible = false;
                    break;
                }
            }
            if (compatible) return true;
        }
        return false;
    }

    public static Resolved find(Level level, ItemStack input, ItemStack auxiliary) {
        return find(level, input, auxiliary, ItemStack.EMPTY, ItemStack.EMPTY);
    }

    static Resolved find(Level level, ItemStack input, ItemStack auxiliary, ItemStack third, ItemStack fourth) {
        if (level == null || input.isEmpty()) return null;
        SimpleContainer container = new SimpleContainer(input, auxiliary, third, fourth);
        ForgeForgingRecipe value = null;
        for (var recipe : level.getRecipeManager().getAllRecipesFor(PyrionForgeRecipeRegistries.FORGING_TYPE.get())) {
            if (!recipe.matches(container, level) || !validBase(recipe, input)
                    || !forForge(recipe, recipe.getResultItem(level.registryAccess()))) continue;
            if (value == null || recipe.getId().compareTo(value.getId()) < 0) value = recipe;
        }
        if (value == null) return null;
        ForgeForgingRecipe.Material first = value.inputs().get(0);
        int auxiliaryCount = value.inputs().size() >= 2
                ? value.inputs().get(1).count()
                : 0;
        int[] extra = new int[Math.max(0, value.inputs().size() - 2)];
        for (int i = 0; i < extra.length; i++) extra[i] = value.inputs().get(i + 2).count();
        FluidStack cost = value.pyrionCost() > 0
                ? new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), value.pyrionCost())
                : FluidStack.EMPTY;
        return new Resolved(
                value,
                new WorkshopMachine.ProcessingPlan(
                        value.assemble(container, level.registryAccess()),
                        value.ticks(),
                        first.count(),
                        auxiliaryCount, cost, extra));
    }

    public record Resolved(ForgeForgingRecipe recipe, WorkshopMachine.ProcessingPlan plan) {
    }
}
