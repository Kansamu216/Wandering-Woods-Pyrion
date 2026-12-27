package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.recipes.forge1201.ForgeForgingRecipe;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Optional;

/** RecipeManager bridge for the Forge 1.20.1 forging table. */
public final class ForgingRecipeAccess {
    private ForgingRecipeAccess() {
    }

    /**
     * Resolves recipes that fit the existing two material slots. The output
     * slot remains reserved for completed work, so three and four-material
     * plans deliberately fall back to the legacy machine contract for now.
     */
    public static Resolved find(Level level, ItemStack input, ItemStack auxiliary) {
        if (level == null || input.isEmpty()) {
            return null;
        }

        int slotCount = auxiliary.isEmpty() ? 1 : 2;
        SimpleContainer container = new SimpleContainer(slotCount);
        container.setItem(0, input.copy());
        if (slotCount == 2) {
            container.setItem(1, auxiliary.copy());
        }

        Optional<ForgeForgingRecipe> recipe = level.getRecipeManager().getRecipeFor(
                PyrionForgeRecipeRegistries.FORGING_TYPE.get(), container, level);
        if (recipe.isEmpty()) {
            return null;
        }

        ForgeForgingRecipe value = recipe.get();
        ForgeForgingRecipe.Material first = value.inputs().get(0);
        int auxiliaryCount = value.inputs().size() == 2
                ? value.inputs().get(1).count()
                : 0;
        return new Resolved(
                value,
                new WorkshopMachine.ProcessingPlan(
                        value.getResultItem(level.registryAccess()),
                        value.ticks(),
                        first.count(),
                        auxiliaryCount));
    }

    public record Resolved(ForgeForgingRecipe recipe, WorkshopMachine.ProcessingPlan plan) {
    }
}
