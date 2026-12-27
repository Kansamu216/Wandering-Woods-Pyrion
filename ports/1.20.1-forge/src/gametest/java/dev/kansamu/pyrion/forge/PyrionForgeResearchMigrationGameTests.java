package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.recipes.forge1201.ForgeResearchRecipe;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/** Runtime closure checks for the mainline ResearchRecipe resources migrated to Forge 1.20.1. */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeResearchMigrationGameTests {
    private static final String[] MIGRATED_RESEARCH_IDS = {
            "research/grove_page", "research/guide_light",
            "research/infuse_cinder", "research/infuse_drift", "research/infuse_echo",
            "research/infuse_rime", "research/infuse_tide", "research/iron_control",
            "research/iron_response", "research/moth_page", "research/reed",
            "research/study_cinder", "research/study_drift", "research/study_echo",
            "research/study_glow", "research/study_rime", "research/study_tide",
            "research/study_wood", "research/trace_alchemy_prism", "research/trace_alembic",
            "research/trace_essence", "research/trace_imprint", "research/trace_root_sieve",
            "research/transfer_cinder", "research/transfer_drift", "research/transfer_echo",
            "research/transfer_rime", "research/transfer_tide"
    };
    private static final String[][] EXPECTED_RESULTS = {
            {"research/grove_page", "grove_page"},
            {"research/infuse_cinder", "cinder_plate"},
            {"research/infuse_drift", "drift_plate"},
            {"research/infuse_echo", "echo_plate"},
            {"research/infuse_rime", "rime_plate"},
            {"research/infuse_tide", "tide_plate"},
            {"research/moth_page", "moth_page"},
            {"research/transfer_cinder", "cinder_plate"},
            {"research/transfer_drift", "drift_plate"},
            {"research/transfer_echo", "echo_plate"},
            {"research/transfer_rime", "rime_plate"},
            {"research/transfer_tide", "tide_plate"}
    };

    private PyrionForgeResearchMigrationGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_research_migration")
    public static void migratedResearchRecipesLoadWithClosedInputs(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        var recipes = level.getRecipeManager().getAllRecipesFor(PyrionForgeRecipeRegistries.RESEARCH_TYPE.get());
        test.assertTrue(recipes.size() == MIGRATED_RESEARCH_IDS.length + 1,
                "Expected the probe plus all migrated research recipes, found " + recipes.size());

        for (String path : MIGRATED_RESEARCH_IDS) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, path);
            Optional<? extends Recipe<?>> loaded = level.getRecipeManager().byKey(id);
            test.assertTrue(loaded.isPresent(), "Missing migrated research recipe " + id);
            test.assertTrue(loaded.get() instanceof ForgeResearchRecipe,
                    id + " did not use the Forge ResearchRecipe implementation");

            ForgeResearchRecipe research = (ForgeResearchRecipe) loaded.get();
            test.assertTrue(!research.getIngredients().isEmpty(), id + " has no research inputs");
            for (int index = 0; index < research.getIngredients().size(); index++) {
                test.assertTrue(research.getIngredients().get(index).getItems().length > 0,
                        id + " has an unresolved input at cell " + index);
            }
        }

        for (String[] expected : EXPECTED_RESULTS) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, expected[0]);
            ForgeResearchRecipe research = (ForgeResearchRecipe) level.getRecipeManager()
                    .byKey(id)
                    .orElseThrow();
            ItemStack result = research.getResultItem(level.registryAccess());
            test.assertTrue(!result.isEmpty(), id + " has no resolved result");
            test.assertTrue(result.is(BuiltInRegistries.ITEM.get(
                            ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, expected[1]))),
                    id + " returned the wrong result item");
        }

        test.succeed();
    }
}
