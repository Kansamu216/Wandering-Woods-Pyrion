package dev.kansamu.pyrion;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CookeryGameTest {
    private static final String COOKERY = "kaleidoscope_cookery";

    @GameTest(template = "kiln_test")
    public static void optionalForestCooking(GameTestHelper test) {
        checkDish(test, "honey_cap_chicken_stew", "chicken_and_mushroom_stew");
        checkDish(test, "grove_flower_tea", "flower_tea");
        var cake = checkDish(test, "glowfruit_rice_cake", "sticky_rice_cake");
        if (!cake.isEmpty()) {
            var food = cake.get(DataComponents.FOOD);
            test.assertTrue(food != null && food.canAlwaysEat() && food.effects().stream().anyMatch(effect ->
                            effect.effect().getEffect().equals(MobEffects.NIGHT_VISION)
                                    && effect.effect().getDuration() == 2400 && effect.probability() == 1.0F),
                    "Glowfruit rice cake must retain two minutes of night vision");
        }
        test.succeed();
    }

    private static ItemStack checkDish(GameTestHelper test, String recipe, String dish) {
        var level = test.getLevel();
        var holder = level.getRecipeManager().byKey(Pyrion.id(COOKERY + "/" + recipe));
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(COOKERY, dish));
        boolean available = ModList.get().isLoaded(COOKERY) && item.isPresent();
        test.assertTrue(holder.isPresent() == available, "Unexpected recipe availability for " + recipe);
        if (holder.isEmpty()) return ItemStack.EMPTY;
        var result = holder.get().value().getResultItem(level.registryAccess());
        test.assertTrue(result.is(item.orElseThrow()) && result.getCount() == 1, "Wrong output for " + recipe);
        return result;
    }
}
