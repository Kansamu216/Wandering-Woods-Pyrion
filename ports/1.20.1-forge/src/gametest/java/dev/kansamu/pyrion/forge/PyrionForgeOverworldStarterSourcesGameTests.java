package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeOverworldStarterSourcesGameTests {
    private PyrionForgeOverworldStarterSourcesGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_overworld_starter_sources")
    public static void overworldStarterTreesSupplyFrameLogs(GameTestHelper test) {
        checkTree(test, "jadevein", Biomes.TAIGA, PyrionForgeContentCoverageRegistries.JADEVEIN_LOG.get());
        checkTree(test, "redheart", Biomes.SAVANNA, PyrionForgeContentCoverageRegistries.REDHEART_LOG.get());
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_overworld_starter_sources")
    public static void overworldStarterOresSupplySmeltablePyrion(GameTestHelper test) {
        checkOre(test, "pyrion_ore", Blocks.STONE, PyrionForgeRegistries.PYRION_ORE.get());
        checkOre(test, "rich_pyrion_ore", Blocks.DEEPSLATE, PyrionForgeRegistries.RICH_PYRION_ORE.get());
        test.succeed();
    }

    private static void checkTree(GameTestHelper test, String name, ResourceKey<Biome> biome, Block log) {
        var feature = checkPlacement(test, name, biome, GenerationStep.Decoration.VEGETAL_DECORATION);
        test.assertTrue(feature.feature() == Feature.TREE, name + " must generate a tree");
        var tree = (TreeConfiguration) feature.config();
        var trunk = tree.trunkProvider.getState(RandomSource.create(0L), BlockPos.ZERO);
        test.assertTrue(trunk.is(log), name + " generates the wrong frame log");
        var drops = Block.getDrops(trunk, test.getLevel(), BlockPos.ZERO, null, null, ItemStack.EMPTY);
        test.assertTrue(drops.stream().anyMatch(stack -> stack.is(log.asItem())),
                name + " trunk does not drop the frame log");
    }

    private static void checkOre(GameTestHelper test, String name, Block host, Block ore) {
        var level = test.getLevel();
        var feature = checkPlacement(test, name, Biomes.PLAINS, GenerationStep.Decoration.UNDERGROUND_ORES);
        test.assertTrue(feature.feature() == Feature.ORE, name + " must generate ore");
        var config = (OreConfiguration) feature.config();
        test.assertTrue(config.targetStates.stream().anyMatch(target -> target.state.is(ore)
                        && target.target.test(host.defaultBlockState(), RandomSource.create(0L))),
                name + " cannot replace " + host);
        var pickaxe = new ItemStack(Items.IRON_PICKAXE);
        test.assertTrue(pickaxe.isCorrectToolForDrops(ore.defaultBlockState()), name + " needs an early pickaxe");
        var drops = Block.getDrops(ore.defaultBlockState(), level, BlockPos.ZERO, null, null, pickaxe);
        var raw = drops.stream().filter(stack -> stack.is(PyrionForgeRegistries.RAW_PYRION.get()))
                .findFirst().orElse(ItemStack.EMPTY);
        test.assertTrue(!raw.isEmpty(), name + " did not drop raw pyrion");
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(raw), level);
        test.assertTrue(recipe.isPresent() && recipe.get().getResultItem(level.registryAccess())
                .is(PyrionForgeRegistries.PYRION_CRYSTAL.get()), name + " drops do not smelt into pyrion crystal");
    }

    private static ConfiguredFeature<?, ?> checkPlacement(GameTestHelper test, String name,
            ResourceKey<Biome> biome, GenerationStep.Decoration step) {
        var access = test.getLevel().registryAccess();
        var id = ResourceLocation.tryParse(PyrionIds.MOD_ID + ":" + name);
        var placed = access.registryOrThrow(Registries.PLACED_FEATURE)
                .getHolderOrThrow(ResourceKey.create(Registries.PLACED_FEATURE, id));
        test.assertTrue(placed.value().feature().is(ResourceKey.create(Registries.CONFIGURED_FEATURE, id)),
                id + " references the wrong configured feature");
        test.assertTrue(placed.value().placement().stream().anyMatch(p -> p.type() == PlacementModifierType.BIOME_FILTER),
                id + " is missing its biome filter");
        var biomes = access.registryOrThrow(Registries.BIOME);
        test.assertTrue(biomes.getHolderOrThrow(biome).is(BiomeTags.IS_OVERWORLD),
                biome.location() + " is missing from the overworld tag");
        for (var holder : biomes.getTag(BiomeTags.IS_OVERWORLD).orElseThrow()) {
            var steps = holder.value().getGenerationSettings().features();
            boolean present = steps.size() > step.ordinal() && steps.get(step.ordinal()).contains(placed);
            boolean expected = step == GenerationStep.Decoration.UNDERGROUND_ORES || holder.is(biome);
            test.assertTrue(present == expected, id + " has incorrect " + step
                    + " placement in " + holder.unwrapKey().orElseThrow().location());
        }
        return placed.value().feature().value();
    }
}
