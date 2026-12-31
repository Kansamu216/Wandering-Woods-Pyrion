package dev.kansamu.pyrion;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RegionalDishMealGameTest {
    private static final String COOKERY = "kaleidoscope_cookery";
    private static final String VIGOR = COOKERY + ":vigor";

    @GameTest(template = "kiln_test")
    public static void groveMeal(GameTestHelper test) {
        meal(test, "grove", "braised_beef", 9, 0.611F, VIGOR, 1800);
    }

    @GameTest(template = "kiln_test")
    public static void lossaMeal(GameTestHelper test) {
        meal(test, "lossa", "seafood_miso_soup", 6, 0.667F, "minecraft:water_breathing", 9600);
    }

    @GameTest(template = "kiln_test")
    public static void elanMeal(GameTestHelper test) {
        meal(test, "elan", "egg_fried_rice", 8, 0.875F, null, 0);
    }

    @GameTest(template = "kiln_test")
    public static void sovaMeal(GameTestHelper test) {
        meal(test, "sova", "sweet_and_sour_pork", 9, 0.611F, VIGOR, 1800);
    }

    @GameTest(template = "kiln_test")
    public static void canyonMeal(GameTestHelper test) {
        meal(test, "canyon", "stir_fried_pork_with_peppers", 9, 0.611F, VIGOR, 1800);
    }

    @GameTest(template = "kiln_test")
    public static void driftfruitCongeeMeal(GameTestHelper test) {
        meal(test, "elan_congee", "elan", "laba_congee", 12, 0.5F, COOKERY + ":warmth", 6000);
    }

    private static void meal(GameTestHelper test, String region, String dish, int nutrition, float modifier,
                             String effect, int ticks) {
        meal(test, region, region, dish, nutrition, modifier, effect, ticks);
    }

    private static void meal(GameTestHelper test, String key, String region, String dish, int nutrition, float modifier,
                             String effect, int ticks) {
        var level = test.getLevel();
        var id = Pyrion.id(COOKERY + "/regional_" + key);
        var holder = level.getRecipeManager().byKey(id);
        if (!ModList.get().isLoaded(COOKERY)) {
            test.assertTrue(holder.isEmpty(), "Unexpected standalone recipe " + id);
            test.succeed();
            return;
        }

        // PotRecipe.assemble copies this exact stack, including its regional components.
        var result = holder.orElseThrow().value().getResultItem(level.registryAccess()).copy();
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(COOKERY, dish)).orElseThrow();
        var data = result.get(DataComponents.CUSTOM_DATA);
        test.assertTrue(result.is(item) && result.getCount() == 1 && data != null
                && region.equals(data.copyTag().getString("pyrion_region")), "Wrong meal for " + id);
        var food = result.get(DataComponents.FOOD);
        test.assertTrue(food != null && food.equals(item.getDefaultInstance().get(DataComponents.FOOD))
                && food.canAlwaysEat(), "Changed Cookery food properties for " + dish);

        eat(test, result, 1, nutrition, modifier, effect, ticks);
        eat(test, result, 2, nutrition, modifier, effect, ticks);
        test.succeed();
    }

    private static void eat(GameTestHelper test, ItemStack result, int count, int nutrition, float modifier,
                            String effect, int ticks) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var hunger = player.getFoodData();
        // A single serving tests uncapped recovery. A stack tests eating at full hunger.
        int start = count == 1 ? Math.min(10, 20 - nutrition) : 20;
        hunger.setFoodLevel(start);
        hunger.setSaturation(0);
        var hand = InteractionHand.MAIN_HAND;
        var held = result.copyWithCount(count);
        player.setItemInHand(hand, held);
        String label = result + " x" + count;
        var level = test.getLevel();
        test.assertTrue(held.use(level, player, hand).getResult().consumesAction() && player.isUsingItem(),
                "Could not start eating " + label);
        var remainder = held.finishUsingItem(level, player);
        player.setItemInHand(hand, remainder);
        player.stopUsingItem();

        test.assertTrue(hunger.getFoodLevel() == Math.min(20, start + nutrition)
                && Math.abs(hunger.getSaturationLevel() - 2 * nutrition * modifier) < 0.001F,
                "Wrong hunger or saturation after " + label);
        test.assertTrue(held.getCount() == count - 1 && player.getInventory().countItem(Items.BOWL) == 1,
                "Expected one serving consumed and one bowl returned for " + label);
        var inHand = player.getMainHandItem();
        test.assertTrue(inHand.getCount() == 1 && ItemStack.isSameItemSameComponents(inHand,
                count == 1 ? new ItemStack(Items.BOWL) : result), "Wrong hand remainder for " + label);

        var active = player.getActiveEffects();
        test.assertTrue(active.size() == (effect == null ? 0 : 1), "Unexpected effects " + active + " for " + label);
        if (effect != null) {
            var applied = active.iterator().next();
            test.assertTrue(applied.getEffect().is(ResourceLocation.parse(effect))
                    && applied.getAmplifier() == 0 && applied.getDuration() == ticks,
                    "Unexpected effect " + applied + " for " + label);
        }
    }
}
