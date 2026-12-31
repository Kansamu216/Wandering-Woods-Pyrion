package dev.kansamu.pyrion;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Loaded only by tools/closeout/init.gradle. Export actual runtime entries, including resolved tags.
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ContentInventoryGameTest {
    private static String id(ItemStack stack) {
        return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static String choices(Ingredient input) {
        return Arrays.stream(input.getItems()).map(ContentInventoryGameTest::id).distinct().sorted().collect(Collectors.joining("|"));
    }

    @GameTest(template = "root_walk_test")
    public static void inventory(GameTestHelper test) throws IOException {
        var rows = new ArrayList<String>();
        var world = test.getLevel();
        BuiltInRegistries.ITEM.forEach(item -> {
            var key = BuiltInRegistries.ITEM.getKey(item);
            if (key.getNamespace().equals(Pyrion.ID)) rows.add(String.join("\t", "item", key.getPath(),
                    item.getDescriptionId(), item.getClass().getSimpleName(),
                    item instanceof BlockItem b ? BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString() : ""));
        });
        BuiltInRegistries.BLOCK.forEach(block -> {
            var key = BuiltInRegistries.BLOCK.getKey(block);
            if (key.getNamespace().equals(Pyrion.ID)) rows.add(String.join("\t", "block", key.getPath(),
                    block.getDescriptionId(), block.getClass().getSimpleName(), id(new ItemStack(block))));
        });
        BuiltInRegistries.ENTITY_TYPE.forEach(type -> {
            var key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (key.getNamespace().equals(Pyrion.ID)) rows.add(String.join("\t", "entity", key.getPath(),
                    type.getDescriptionId(), type.getCategory().getName(), ""));
        });
        for (var holder : world.getRecipeManager().getRecipes()) {
            if (!holder.id().getNamespace().equals(Pyrion.ID)) continue;
            var recipe = holder.value();
            var inputs = recipe instanceof ResearchPlan plan ? plan.cells().stream().map(ResearchPlan.Cell::ingredient)
                    : recipe.getIngredients().stream();
            var items = inputs.filter(i -> !i.isEmpty()).map(ContentInventoryGameTest::choices).collect(Collectors.joining(","));
            rows.add(String.join("\t", "recipe", holder.id().getPath(), BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer()).toString(),
                    id(recipe.getResultItem(world.registryAccess())), items));
        }
        var journal = new JournalRecipes(world, GuideRoute.routes());
        BuiltInRegistries.ITEM.forEach(item -> {
            var key = BuiltInRegistries.ITEM.getKey(item);
            if (!key.getNamespace().equals(Pyrion.ID)) return;
            for (var page : journal.making(new ItemStack(item))) {
                var items = page.cells().stream().map(ForgingPlan.Material::ingredient)
                        .filter(i -> !i.isEmpty()).map(ContentInventoryGameTest::choices).collect(Collectors.joining(","));
                rows.add(String.join("\t", "journal", key.getPath(), page.layout().name(), id(page.station()), items));
            }
        });
        rows.sort(String::compareTo);
        var mods = ModList.get();
        var mode = mods.isLoaded("create") ? "create" : mods.isLoaded("flywheel") ? "flywheel" : "base";
        Files.write(Path.of("content-" + mode + ".tsv"), rows);
        test.succeed();
    }
}
