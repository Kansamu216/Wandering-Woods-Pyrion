package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

// JEI examples only. The recipe manager keeps the single dynamic recipe.
final class SeasoningDisplay {
    static List<RecipeHolder<CraftingRecipe>> recipes(Level level) {
        var manager = level.getRecipeManager();
        var holder = manager.byKey(Pyrion.id("culinary_seasoning")).orElse(null);
        if (holder == null || !(holder.value() instanceof CulinarySeasoning recipe)) return List.of();

        var displays = new ArrayList<RecipeHolder<CraftingRecipe>>();
        var samples = CulinarySeasoning.samples().stream().sorted().toList();
        var dishes = CulinarySeasoning.DISHES.stream()
                .sorted(Comparator.comparing(CulinarySeasoning.Dish::key)).toList();
        for (var entry : dishes) {
            var pot = manager.byKey(entry.recipeId()).orElse(null);
            if (pot == null) continue;
            var dish = pot.value().getResultItem(level.registryAccess()).copyWithCount(1);
            var data = dish.get(DataComponents.CUSTOM_DATA);
            if (data == null || !entry.region().equals(data.copyTag().getString("pyrion_region"))) continue;
            for (var sample : samples) {
                var vial = new ItemStack(sample.vial.get());
                var input = CraftingInput.of(2, 1, List.of(dish, vial));
                var output = recipe.assemble(input, level.registryAccess());
                if (output.isEmpty()) continue;
                var ingredients = NonNullList.of(Ingredient.EMPTY,
                        DataComponentIngredient.of(true, dish), Ingredient.of(vial));
                var id = Pyrion.id("seasoning_display/" + entry.key() + "/" + sample.key());
                displays.add(new RecipeHolder<>(id, new ShapelessRecipe("", recipe.category(), output, ingredients)));
            }
        }
        return List.copyOf(displays);
    }
}
