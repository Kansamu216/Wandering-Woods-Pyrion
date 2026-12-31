package dev.kansamu.pyrion;

import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CulinarySeasoningGameTest {
    private static CraftingInput grid(ItemStack a, ItemStack b) {
        return CraftingInput.of(2, 2, List.of(a, ItemStack.EMPTY, ItemStack.EMPTY, b));
    }

    @GameTest(template = "kiln_test")
    public static void regionalSeasoning(GameTestHelper test) {
        var level = test.getLevel();
        var recipes = level.getRecipeManager();
        var id = Pyrion.id("culinary_seasoning");
        if (!ModList.get().isLoaded("kaleidoscope_cookery")) {
            test.assertTrue(recipes.byKey(id).isEmpty(), "Seasoning loaded without cookery");
            test.succeed();
            return;
        }
        var recipe = (CulinarySeasoning) recipes.byKey(id).orElseThrow().value();
        var expected = Map.of(Alchemy.Essence.ECHO, MobEffects.DIG_SPEED,
                Alchemy.Essence.TIDE, MobEffects.DOLPHINS_GRACE, Alchemy.Essence.WIND, MobEffects.SLOW_FALLING,
                Alchemy.Essence.WARMTH, MobEffects.REGENERATION, Alchemy.Essence.WARD, MobEffects.FIRE_RESISTANCE);
        for (var entry : CulinarySeasoning.DISHES) {
            var dish = recipes.byKey(entry.recipeId()).orElseThrow()
                    .value().getResultItem(level.registryAccess()).copyWithCount(2);
            var original = dish.copy();
            for (var sample : expected.keySet()) {
                var vial = new ItemStack(sample.vial.get());
                var input = grid(vial, dish);
                var match = recipes.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
                String label = entry.key() + "/" + sample.key();
                test.assertTrue(match.id().equals(id), "Wrong recipe " + label);
                var result = match.value().assemble(input, level.registryAccess());
                var left = recipe.getRemainingItems(input);
                test.assertTrue(left.get(0).is(Pyrion.VIAL.get()) && left.get(0).getCount() == 1
                        && left.get(3).isEmpty(), "Wrong remainder " + label);
                var data = result.get(DataComponents.CUSTOM_DATA).copyTag();
                test.assertTrue(result.getCount() == 1 && entry.region().equals(data.getString("pyrion_region"))
                        && sample.key().equals(data.getString("pyrion_seasoning"))
                        && ItemStack.matches(dish, original), "Wrong output or mutated input " + label);
                var food = dish.get(DataComponents.FOOD);
                var effects = result.get(DataComponents.FOOD).effects();
                test.assertTrue(effects.size() == food.effects().size() + 1
                        && effects.subList(0, food.effects().size()).equals(food.effects()), "Lost effects " + label);
                var restored = result.copy();
                restored.set(DataComponents.FOOD, food);
                CustomData.update(DataComponents.CUSTOM_DATA, restored, tag -> tag.remove("pyrion_seasoning"));
                test.assertTrue(ItemStack.isSameItemSameComponents(restored, original), "Lost components " + label);
                test.assertFalse(recipe.matches(grid(result, vial), level), "Seasoned twice " + label);
                var eater = test.makeMockPlayer(GameType.SURVIVAL);
                result.finishUsingItem(level, eater);
                var buff = eater.getEffect(expected.get(sample));
                test.assertTrue(buff != null && buff.getAmplifier() == 0 && buff.getDuration() > 0
                        && buff.getDuration() <= 300, "Wrong effect " + label);
            }
            var tide = new ItemStack(Alchemy.Essence.TIDE.vial.get());
            test.assertFalse(recipe.matches(grid(new ItemStack(dish.getItem()), tide), level), "Plain dish accepted");
            test.assertFalse(recipe.matches(grid(dish, new ItemStack(Alchemy.Essence.LIGHT.vial.get())), level),
                    "Unrelated sample accepted");
            test.assertFalse(recipe.matches(CraftingInput.of(3, 1, List.of(dish, tide, tide)), level),
                    "Extra vial accepted");
        }
        test.succeed();
    }
}
