package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RegionalCookingGameTest {
    private static final String COOKERY = "kaleidoscope_cookery";

    @GameTest(template = "kiln_test")
    public static void regionalPotRecipes(GameTestHelper test) throws ReflectiveOperationException {
        check(test, "grove", "honey_cap", "minecraft:beef", "minecraft:carrot", "braised_beef");
        check(test, "lossa", "tide_veil", "minecraft:cod", "minecraft:dried_kelp", "seafood_miso_soup");
        check(test, "elan", "cloud_bloom", "minecraft:egg", "kaleidoscope_cookery:cooked_rice", "egg_fried_rice");
        check(test, "sova", "frostberry", "minecraft:porkchop", "minecraft:sugar", "sweet_and_sour_pork");
        check(test, "canyon", "ash_rosette", "minecraft:porkchop", "kaleidoscope_cookery:green_chili",
                "stir_fried_pork_with_peppers");
        check(test, "elan_congee", "elan", "dried_driftfruit", "minecraft:pumpkin_seeds",
                "kaleidoscope_cookery:cooked_rice", "laba_congee");
        test.succeed();
    }

    private static void check(GameTestHelper test, String region, String plant, String main, String side, String dish)
            throws ReflectiveOperationException {
        check(test, region, region, plant, main, side, dish);
    }

    @SuppressWarnings("unchecked")
    private static void check(GameTestHelper test, String key, String region, String plant, String main, String side,
                              String dish) throws ReflectiveOperationException {
        var level = test.getLevel();
        var manager = level.getRecipeManager();
        var id = Pyrion.id(COOKERY + "/regional_" + key);
        var holder = manager.byKey(id);
        if (!ModList.get().isLoaded(COOKERY)) {
            test.assertTrue(holder.isEmpty(), "Unexpected standalone recipe " + id);
            return;
        }

        var recipe = holder.orElseThrow(() -> new AssertionError("Missing " + id)).value();
        var pot = ResourceLocation.fromNamespaceAndPath(COOKERY, "pot");
        test.assertTrue(pot.equals(BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer())),
                "Expected fixed pot recipe " + id);
        var type = (RecipeType<Recipe<RecipeInput>>) recipe.getType();

        // Cookery pads both sides of its shapeless match to nine slots. Load its input only when installed.
        var slots = NonNullList.withSize(9, ItemStack.EMPTY);
        var items = BuiltInRegistries.ITEM;
        slots.set(0, new ItemStack(items.getOptional(ResourceLocation.parse(side)).orElseThrow()));
        slots.set(1, new ItemStack(items.getOptional(ResourceLocation.parse(main)).orElseThrow()));
        var input = Class.forName("com.github.ysbbbbbb.kaleidoscopecookery.crafting.container.SimpleInput")
                .asSubclass(RecipeInput.class).getConstructor(List.class);
        test.assertTrue(manager.getRecipesFor(type, input.newInstance(slots), level).stream()
                .noneMatch(match -> match.id().equals(id)), "Matched without " + plant);
        slots.set(2, new ItemStack(items.getOptional(Pyrion.id(plant)).orElseThrow()));
        var full = input.newInstance(slots);
        var matches = manager.getRecipesFor(type, full, level);
        test.assertTrue(matches.size() == 1 && matches.getFirst().id().equals(id),
                "Expected only " + id + ", found " + matches.stream().map(match -> match.id()).toList());

        var result = matches.getFirst().value().assemble(full, level.registryAccess());
        var expected = items.getOptional(ResourceLocation.fromNamespaceAndPath(COOKERY, dish)).orElseThrow();
        test.assertTrue(result.is(expected) && result.getCount() == 1 && result.has(DataComponents.FOOD),
                "Expected one edible " + dish);
        var data = result.get(DataComponents.CUSTOM_DATA);
        test.assertTrue(data != null && region.equals(data.copyTag().getString("pyrion_region")),
                "Wrong region for " + id);
    }
}
