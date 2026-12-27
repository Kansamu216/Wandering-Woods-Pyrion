package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.recipes.forge1201.ForgeForgingRecipe;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeForgingRecipeGameTests {
    private PyrionForgeForgingRecipeGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_forging_recipes")
    public static void forgingPlansLoadFromDatapack(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        var recipes = level.getRecipeManager().getAllRecipesFor(PyrionForgeRecipeRegistries.FORGING_TYPE.get());
        test.assertTrue(recipes.size() >= 30,
                "Expected the migrated forging recipe family, found " + recipes.size());

        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "forging/driven_sword");
        Optional<? extends Recipe<?>> recipe = level.getRecipeManager().byKey(id);
        test.assertTrue(recipe.isPresent(), "Missing migrated forging recipe " + id);
        test.assertTrue(recipe.get() instanceof ForgeForgingRecipe,
                id + " did not use the Forge forging serializer");
        test.assertTrue(recipe.get().getResultItem(level.registryAccess()).getCount() == 1,
                id + " has an unexpected output count");
        test.succeed();
    }
}
