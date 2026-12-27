package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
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
    private static boolean forForge(Level level, ForgeForgingRecipe recipe) {
        var id = BuiltInRegistries.ITEM.getKey(recipe.getResultItem(level.registryAccess()).getItem());
        return !PyrionIds.MOD_ID.equals(id.getNamespace()) || !id.getPath().startsWith("driven_");
    }

    static boolean canFeed(ForgingTableBlockEntity table, int slot, ItemStack incoming) {
        Level level = table.getLevel();
        if (level == null || incoming.isEmpty()) return false;
        for (var recipe : level.getRecipeManager().getAllRecipesFor(PyrionForgeRecipeRegistries.FORGING_TYPE.get())) {
            if (slot >= recipe.inputs().size() || !recipe.inputs().get(slot).ingredient().test(incoming)
                    || !forForge(level, recipe)) continue;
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
        var recipe = level.getRecipeManager().getRecipeFor(
                PyrionForgeRecipeRegistries.FORGING_TYPE.get(), container, level);
        if (recipe.isEmpty() || !forForge(level, recipe.get())) return null;

        ForgeForgingRecipe value = recipe.get();
        ForgeForgingRecipe.Material first = value.inputs().get(0);
        int auxiliaryCount = value.inputs().size() >= 2
                ? value.inputs().get(1).count()
                : 0;
        int[] extra = new int[Math.max(0, value.inputs().size() - 2)];
        for (int i = 0; i < extra.length; i++) extra[i] = value.inputs().get(i + 2).count();
        // Keep the port's existing one/two-material contract. Extended plans require liquid.
        FluidStack cost = extra.length > 0 && value.pyrionCost() > 0
                ? new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), value.pyrionCost())
                : FluidStack.EMPTY;
        return new Resolved(
                value,
                new WorkshopMachine.ProcessingPlan(
                        value.getResultItem(level.registryAccess()),
                        value.ticks(),
                        first.count(),
                        auxiliaryCount, cost, extra));
    }

    public record Resolved(ForgeForgingRecipe recipe, WorkshopMachine.ProcessingPlan plan) {
    }
}
