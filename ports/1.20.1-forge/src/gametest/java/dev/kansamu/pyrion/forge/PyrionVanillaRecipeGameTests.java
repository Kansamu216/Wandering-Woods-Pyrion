package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/**
 * Independent runtime checks for the four vanilla-serializer recipe resources
 * migrated in the Forge 1.20.1 port.
 */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionVanillaRecipeGameTests {
    private static final ResourceLocation UNFIRED_BRICK_ID =
            ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "unfired_brick");
    private static final ResourceLocation FIREBRICK_ID =
            ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "firebrick");
    private static final ResourceLocation RING_IRON_SMELTING_ID =
            ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "ring_iron_smelting");
    private static final ResourceLocation RING_IRON_BLASTING_ID =
            ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "ring_iron_blasting");

    private PyrionVanillaRecipeGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_vanilla_recipes")
    public static void migratedVanillaRecipesLoadAndReturnResults(GameTestHelper test) {
        ServerLevel level = test.getLevel();

        Recipe<?> unfiredBrick = loadedRecipe(test, level, UNFIRED_BRICK_ID);
        assertResult(test, unfiredBrick, PyrionForgeRegistries.UNFIRED_BRICK.get(), 4);

        Recipe<?> firebrick = loadedRecipe(test, level, FIREBRICK_ID);
        assertResult(test, firebrick, PyrionForgeRegistries.FIREBRICK.get(), 1);
        assertSmeltingMatch(test, level, firebrick, PyrionForgeRegistries.UNFIRED_BRICK.get());

        Recipe<?> ringIronSmelting = loadedRecipe(test, level, RING_IRON_SMELTING_ID);
        assertResult(test, ringIronSmelting, PyrionForgeRegistries.RING_IRON_INGOT.get(), 1);
        assertSmeltingMatch(test, level, ringIronSmelting, PyrionForgeRegistries.RAW_RING_IRON.get());

        Recipe<?> ringIronBlasting = loadedRecipe(test, level, RING_IRON_BLASTING_ID);
        assertResult(test, ringIronBlasting, PyrionForgeRegistries.RING_IRON_INGOT.get(), 1);
        assertBlastingMatch(test, level, ringIronBlasting, PyrionForgeRegistries.RAW_RING_IRON.get());

        test.succeed();
    }

    private static Recipe<?> loadedRecipe(
            GameTestHelper test,
            ServerLevel level,
            ResourceLocation id) {
        Optional<? extends Recipe<?>> loaded = level.getRecipeManager().byKey(id);
        test.assertTrue(loaded.isPresent(), id + " was not loaded by RecipeManager");
        return loaded.orElseThrow();
    }

    private static void assertResult(
            GameTestHelper test,
            Recipe<?> recipe,
            Item expectedItem,
            int expectedCount) {
        ItemStack result = recipe.getResultItem(test.getLevel().registryAccess());
        test.assertTrue(result.is(expectedItem),
                recipe.getId() + " returned " + result.getItem() + " instead of " + expectedItem);
        test.assertTrue(result.getCount() == expectedCount,
                recipe.getId() + " returned count " + result.getCount() + " instead of " + expectedCount);
    }

    private static void assertSmeltingMatch(
            GameTestHelper test,
            ServerLevel level,
            Recipe<?> expectedRecipe,
            Item inputItem) {
        SimpleContainer input = new SimpleContainer(1);
        input.setItem(0, new ItemStack(inputItem));
        Optional<SmeltingRecipe> match = level.getRecipeManager().getRecipeFor(
                RecipeType.SMELTING, input, level);
        test.assertTrue(match.isPresent(), expectedRecipe.getId() + " did not match its input");
        test.assertTrue(match.orElseThrow() == expectedRecipe,
                expectedRecipe.getId() + " matched a different smelting recipe");
    }

    private static void assertBlastingMatch(
            GameTestHelper test,
            ServerLevel level,
            Recipe<?> expectedRecipe,
            Item inputItem) {
        SimpleContainer input = new SimpleContainer(1);
        input.setItem(0, new ItemStack(inputItem));
        Optional<BlastingRecipe> match = level.getRecipeManager().getRecipeFor(
                RecipeType.BLASTING, input, level);
        test.assertTrue(match.isPresent(), expectedRecipe.getId() + " did not match its input");
        test.assertTrue(match.orElseThrow() == expectedRecipe,
                expectedRecipe.getId() + " matched a different blasting recipe");
    }
}
