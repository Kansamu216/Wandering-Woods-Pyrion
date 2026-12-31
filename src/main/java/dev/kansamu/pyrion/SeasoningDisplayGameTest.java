package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SeasoningDisplayGameTest {
    @GameTest(template = "kiln_test")
    public static void seasoningExamples(GameTestHelper test) {
        var level = test.getLevel();
        var manager = level.getRecipeManager();
        var displays = SeasoningDisplay.recipes(level);
        if (!ModList.get().isLoaded("kaleidoscope_cookery")) {
            test.assertTrue(displays.isEmpty(), "Seasoning examples without Cookery");
            test.succeed();
            return;
        }

        var actual = (CulinarySeasoning) manager.byKey(Pyrion.id("culinary_seasoning")).orElseThrow().value();
        var expected = new HashMap<ResourceLocation, String>();
        for (var key : List.of("grove", "lossa", "elan", "sova", "canyon", "elan_congee")) {
            for (var sample : Set.of(Alchemy.Essence.ECHO, Alchemy.Essence.TIDE, Alchemy.Essence.WIND,
                    Alchemy.Essence.WARMTH, Alchemy.Essence.WARD)) {
                expected.put(Pyrion.id("seasoning_display/" + key + "/" + sample.key()), key);
            }
        }
        for (var holder : displays) {
            var recipe = holder.value();
            var inputs = recipe.getIngredients();
            test.assertTrue(recipe instanceof ShapelessRecipe && inputs.size() == 2
                    && inputs.stream().allMatch(i -> i.getItems().length == 1), "Bad inputs " + holder.id());
            var dish = inputs.get(0).getItems()[0];
            var vial = inputs.get(1).getItems()[0];
            var dishKey = expected.remove(holder.id());
            var key = dishKey + "/" + Alchemy.Essence.of(vial).key();
            test.assertTrue(dishKey != null && holder.id().equals(Pyrion.id("seasoning_display/" + key))
                    && manager.byKey(holder.id()).isEmpty(), "Unexpected display " + key);
            var pot = manager.byKey(Pyrion.id("kaleidoscope_cookery/regional_" + dishKey)).orElseThrow();
            test.assertTrue(ItemStack.matches(dish, pot.value().getResultItem(level.registryAccess()).copyWithCount(1))
                    && vial.getCount() == 1, "Wrong dish or dose " + key);
            var grid = CraftingInput.of(2, 1, List.of(vial, dish));
            var result = recipe.getResultItem(level.registryAccess());
            test.assertTrue(recipe.matches(grid, level) && actual.matches(grid, level)
                    && ItemStack.matches(result, actual.assemble(grid, level.registryAccess())), "Wrong output " + key);
            test.assertFalse(inputs.get(0).test(new ItemStack(dish.getItem())) || inputs.get(0).test(result),
                    "Plain or seasoned dish accepted " + key);
            var left = recipe.getRemainingItems(grid);
            test.assertTrue(ItemStack.matches(left.get(0), new ItemStack(Pyrion.VIAL.get()))
                    && left.get(1).isEmpty(), "Wrong return " + key);
        }
        test.assertTrue(expected.isEmpty(), "Missing displays " + expected);
        test.succeed();
    }
}
