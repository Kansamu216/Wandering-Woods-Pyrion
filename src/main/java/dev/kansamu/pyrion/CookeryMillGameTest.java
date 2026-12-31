package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CookeryMillGameTest {
    private static final String COOKERY = "kaleidoscope_cookery";

    @GameTest(template = "kiln_test")
    @SuppressWarnings("unchecked")
    public static void optionalStreakHeartMilling(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var id = Pyrion.id(COOKERY + "/streak_powder");
        var holder = level.getRecipeManager().byKey(id);
        if (!ModList.get().isLoaded(COOKERY)) {
            test.assertTrue(holder.isEmpty(), "Millstone recipe loaded without Cookery");
            test.succeed();
            return;
        }

        test.assertTrue(holder.isPresent(), "Missing streak heart millstone recipe");
        var recipe = (Recipe<RecipeInput>) holder.orElseThrow().value();
        var millstone = ResourceLocation.fromNamespaceAndPath(COOKERY, "millstone");
        test.assertTrue(millstone.equals(BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer())),
                "Expected Cookery millstone serializer");

        // Use the millstone's actual input class without linking Cookery on standalone servers.
        var input = Class.forName("com.github.ysbbbbbb.kaleidoscopecookery.crafting.container.SimpleInput")
                .asSubclass(RecipeInput.class).getConstructor(List.class);
        var heart = new ItemStack(RegionalCraft.HEART.get());
        var powder = new ItemStack(RegionalCraft.POWDER.get());
        var single = input.newInstance(List.of(heart));
        var batch = input.newInstance(List.of(heart.copyWithCount(4)));
        test.assertTrue(recipe.matches(single, level) && recipe.matches(batch, level),
                "Millstone rejected a single heart or a stack of hearts");
        test.assertTrue(!recipe.matches(input.newInstance(List.of(powder)), level),
                "Powder must not feed back into its own recipe");
        test.assertTrue(ItemStack.matches(recipe.assemble(single, level.registryAccess()), powder),
                "Expected one streak powder per heart");

        // The machine rolls every entry per heart, whereas assemble only previews the first.
        var results = (List<?>) recipe.getClass().getMethod("results").invoke(recipe);
        test.assertTrue(results.size() == 1, "Unexpected millstone byproduct");
        var output = results.getFirst();
        test.assertTrue((float) output.getClass().getMethod("chance").invoke(output) == 1.0F,
                "Streak powder must be guaranteed");
        test.succeed();
    }
}
