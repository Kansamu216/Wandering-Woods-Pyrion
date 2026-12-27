package dev.kansamu.pyrion.forge.machine;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** RecipeManager bridge for the Forge 1.20.1 kiln. */
public final class KilnRecipeAccess {
    private KilnRecipeAccess() {
    }

    public static WorkshopMachine.ProcessingPlan find(Level level, ItemStack input, ItemStack auxiliary) {
        if (level == null || input.isEmpty() || !auxiliary.is(Items.COAL)) {
            return null;
        }

        SimpleContainer container = new SimpleContainer(input.copyWithCount(1));
        var recipes = level.getRecipeManager();
        var smelting = recipes.getRecipeFor(RecipeType.SMELTING, container, level);
        if (smelting.isPresent()) {
            var recipe = smelting.get();
            return new WorkshopMachine.ProcessingPlan(
                    recipe.getResultItem(level.registryAccess()),
                    recipe.getCookingTime(),
                    1,
                    1);
        }

        var blasting = recipes.getRecipeFor(RecipeType.BLASTING, container, level);
        if (blasting.isPresent()) {
            var recipe = blasting.get();
            return new WorkshopMachine.ProcessingPlan(
                    recipe.getResultItem(level.registryAccess()),
                    recipe.getCookingTime(),
                    1,
                    1);
        }
        return null;
    }

    public static boolean hasRecipe(Level level, ItemStack input) {
        if (level == null || input.isEmpty()) {
            return false;
        }
        SimpleContainer container = new SimpleContainer(input.copyWithCount(1));
        var recipes = level.getRecipeManager();
        return recipes.getRecipeFor(RecipeType.SMELTING, container, level).isPresent()
                || recipes.getRecipeFor(RecipeType.BLASTING, container, level).isPresent();
    }
}
