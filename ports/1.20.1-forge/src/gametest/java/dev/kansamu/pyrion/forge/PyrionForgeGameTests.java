package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import dev.kansamu.pyrion.recipes.forge1201.ForgeResearchRecipe;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;
import io.netty.buffer.Unpooled;

import java.util.List;
import java.util.Optional;

/**
 * Runtime checks for the Forge 1.20.1 port.
 *
 * The class is part of the mod source roots so Forge's GameTest scanner can
 * see its @GameTestHolder annotation in the userdev run.
 */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeGameTests {
    private static final ResourceLocation RAW_PYRION_ID =
            new ResourceLocation(PyrionIds.MOD_ID, PyrionIds.RAW_PYRION);
    private static final ResourceLocation PYRION_BLOCK_ID =
            new ResourceLocation(PyrionIds.MOD_ID, PyrionIds.PYRION_BLOCK);
    private static final ResourceLocation RESEARCH_RECIPE_ID =
            new ResourceLocation(PyrionIds.MOD_ID, "research_probe");
    private static final ResourceLocation RESEARCH_TYPE_ID =
            new ResourceLocation(PyrionIds.MOD_ID, "research");
    private static final ResourceLocation RESEARCH_SERIALIZER_ID =
            new ResourceLocation(PyrionIds.MOD_ID, "research");
    private static final ResourceLocation SMITHING_HAMMER_RECIPE_ID =
            new ResourceLocation(PyrionIds.MOD_ID, PyrionIds.SMITHING_HAMMER);
    private static final List<RegistryObject<Item>> SIMPLE_ITEMS = List.of(
            PyrionForgeRegistries.RAW_PYRION,
            PyrionForgeRegistries.CRUSHED_RAW_PYRION,
            PyrionForgeRegistries.PYRION_STEEL_PLATE,
            PyrionForgeRegistries.PYRION_FOCUS,
            PyrionForgeRegistries.GOLEM_CORE,
            PyrionForgeRegistries.PRECISION_TRANSMISSION,
            PyrionForgeRegistries.PYRION_DRIVE_CORE,
            PyrionForgeRegistries.PYRION_CRYSTAL,
            PyrionForgeRegistries.WOODEN_FRAME,
            PyrionForgeRegistries.WHEEL_HUB,
            PyrionForgeRegistries.COPPER_BAND,
            PyrionForgeRegistries.COPPER_PLATE,
            PyrionForgeRegistries.IRON_PLATE,
            PyrionForgeRegistries.FIREBRICK,
            PyrionForgeRegistries.UNFIRED_BRICK,
            PyrionForgeRegistries.LOOM_SILK,
            PyrionForgeRegistries.RING_SPRING,
            PyrionForgeRegistries.WIND_FLOSS,
            PyrionForgeRegistries.FROST_RESIN,
            PyrionForgeRegistries.TIDE_PEARL,
            PyrionForgeRegistries.TWIN_CREST,
            PyrionForgeRegistries.SLUICE_PIN,
            PyrionForgeRegistries.STORM_BARB,
            PyrionForgeRegistries.RAW_RING_IRON,
            PyrionForgeRegistries.RING_IRON_INGOT,
            PyrionForgeRegistries.RING_RESIN,
            PyrionForgeRegistries.SMITHING_HAMMER);
    private static final List<RegistryObject<Block>> SIMPLE_BLOCKS = List.of(
            PyrionForgeRegistries.PYRION_ORE,
            PyrionForgeRegistries.PYRION_BLOCK,
            PyrionForgeRegistries.RING_IRON_ORE,
            PyrionForgeRegistries.CREEKSTONE,
            PyrionForgeRegistries.DUSK_SLATE,
            PyrionForgeRegistries.WIND_TUFF,
            PyrionForgeRegistries.GOLDEN_SOD,
            PyrionForgeRegistries.FROST_GNEISS,
            PyrionForgeRegistries.BANDED_ICE,
            PyrionForgeRegistries.RESIN_ICE,
            PyrionForgeRegistries.SHELLSTONE,
            PyrionForgeRegistries.TIDE_STONE,
            PyrionForgeRegistries.PEARL_REEF,
            PyrionForgeRegistries.GLOW_AMBER,
            PyrionForgeRegistries.SHED_CROWN,
            PyrionForgeRegistries.RICH_PYRION_ORE);

    private PyrionForgeGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void registeredItemsAndBlocks(GameTestHelper test) {
        test.assertTrue(
                BuiltInRegistries.ITEM.get(RAW_PYRION_ID) == PyrionForgeRegistries.RAW_PYRION.get(),
                "raw_pyrion was not registered in the item registry");
        test.assertTrue(
                BuiltInRegistries.BLOCK.get(PYRION_BLOCK_ID) == PyrionForgeRegistries.PYRION_BLOCK.get(),
                "pyrion_block was not registered in the block registry");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void fallbackWanderingWoodsDimensionIsLoaded(GameTestHelper test) {
        ResourceKey<LevelStem> key = ResourceKey.create(
                Registries.LEVEL_STEM,
                new ResourceLocation(PyrionIds.MOD_ID, "wandering_woods"));
        var stems = test.getLevel().getServer().registryAccess().registryOrThrow(Registries.LEVEL_STEM);
        test.assertTrue(stems.containsKey(key.location()), "pyrion:wandering_woods level stem was not loaded");
        var stem = stems.get(key.location());
        test.assertTrue(stem != null, "pyrion:wandering_woods level stem resolved to null");
        ResourceLocation highwood = new ResourceLocation(PyrionIds.MOD_ID, "highwood");
        test.assertTrue(
                stem.generator().getBiomeSource().possibleBiomes().stream()
                        .anyMatch(holder -> holder.unwrapKey()
                                .map(biomeKey -> biomeKey.location().equals(highwood))
                                .orElse(false)),
                "pyrion:wandering_woods does not expose pyrion:highwood through its biome source");
        ResourceKey<Level> dimensionKey = ResourceKey.create(
                Registries.DIMENSION,
                new ResourceLocation(PyrionIds.MOD_ID, "wandering_woods"));
        ServerLevel wanderingWoods = test.getLevel().getServer().getLevel(dimensionKey);
        test.assertTrue(wanderingWoods != null, "pyrion:wandering_woods server level was not created");
        ResourceKey<net.minecraft.world.level.biome.Biome> highwoodKey = ResourceKey.create(
                Registries.BIOME, highwood);
        test.assertTrue(
                wanderingWoods.getBiome(new BlockPos(0, 64, 0)).is(highwoodKey),
                "pyrion:wandering_woods did not generate the highwood biome at its forest origin");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void restoredHighwoodWorldgenRegistriesAreLoaded(GameTestHelper test) {
        var registryAccess = test.getLevel().getServer().registryAccess();
        var biomes = registryAccess.registryOrThrow(Registries.BIOME);
        var configuredFeatures = registryAccess.registryOrThrow(Registries.CONFIGURED_FEATURE);
        var placedFeatures = registryAccess.registryOrThrow(Registries.PLACED_FEATURE);
        ResourceLocation highwood = new ResourceLocation(PyrionIds.MOD_ID, "highwood");
        test.assertTrue(biomes.containsKey(highwood), "pyrion:highwood biome was not loaded");
        test.assertTrue(
                configuredFeatures.containsKey(new ResourceLocation(PyrionIds.MOD_ID, "pyrion_ore")),
                "pyrion:pyrion_ore configured feature was not loaded");
        test.assertTrue(
                configuredFeatures.containsKey(new ResourceLocation(PyrionIds.MOD_ID, "rich_pyrion_ore")),
                "pyrion:rich_pyrion_ore configured feature was not loaded");
        for (String id : List.of("veyran_coal", "veyran_iron", "veyran_copper", "veyran_pyrion", "veyran_rich_pyrion")) {
            test.assertTrue(
                    placedFeatures.containsKey(new ResourceLocation(PyrionIds.MOD_ID, id)),
                    "pyrion:" + id + " placed feature was not loaded");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void simpleMaterialSliceIsFullyRegistered(GameTestHelper test) {
        for (RegistryObject<Item> item : SIMPLE_ITEMS) {
            test.assertTrue(item.isPresent(), item.getId() + " was not registered as an item");
            test.assertTrue(
                    BuiltInRegistries.ITEM.get(item.getId()) == item.get(),
                    item.getId() + " is missing from the runtime item registry");
        }
        for (RegistryObject<Block> block : SIMPLE_BLOCKS) {
            test.assertTrue(block.isPresent(), block.getId() + " was not registered as a block");
            test.assertTrue(
                    BuiltInRegistries.BLOCK.get(block.getId()) == block.get(),
                    block.getId() + " is missing from the runtime block registry");
            test.assertTrue(
                    BuiltInRegistries.ITEM.get(block.getId()) == block.get().asItem(),
                    block.getId() + " is missing its BlockItem");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void recipeDataPackLoaded(GameTestHelper test) {
        ForgeResearchRecipe recipe = loadedResearchRecipe(test);
        test.assertTrue(recipe.getId().equals(RESEARCH_RECIPE_ID),
                "loaded research recipe has the wrong id");
        Optional<? extends Recipe<?>> hammer =
                test.getLevel().getRecipeManager().byKey(SMITHING_HAMMER_RECIPE_ID);
        test.assertTrue(hammer.isPresent(), "smithing_hammer recipe was not loaded");
        test.assertTrue(hammer.get() instanceof ShapedRecipe,
                "smithing_hammer recipe must use the vanilla shaped crafting type");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void forgeRecipeRegistriesLoaded(GameTestHelper test) {
        test.assertTrue(
                PyrionForgeRecipeRegistries.RESEARCH_TYPE.get() != null,
                "Pyrion research recipe type was not registered");
        test.assertTrue(
                PyrionForgeRecipeRegistries.RESEARCH_SERIALIZER.get() != null,
                "Pyrion research recipe serializer was not registered");
        test.assertTrue(
                BuiltInRegistries.RECIPE_TYPE.get(RESEARCH_TYPE_ID)
                        == PyrionForgeRecipeRegistries.RESEARCH_TYPE.get(),
                "Pyrion research recipe type is missing from the runtime registry");
        test.assertTrue(
                BuiltInRegistries.RECIPE_SERIALIZER.get(RESEARCH_SERIALIZER_ID)
                        == PyrionForgeRecipeRegistries.RESEARCH_SERIALIZER.get(),
                "Pyrion research recipe serializer is missing from the runtime registry");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void registeredBlocksHaveExpectedDrops(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos position = BlockPos.ZERO;

        List<ItemStack> oreDrops = Block.getDrops(
                PyrionForgeRegistries.PYRION_ORE.get().defaultBlockState(),
                level,
                position,
                null,
                null,
                ItemStack.EMPTY);
        test.assertTrue(containsItem(oreDrops, PyrionForgeRegistries.RAW_PYRION.get().asItem()),
                "pyrion_ore must drop raw_pyrion without silk touch");

        ItemStack silkTouchPickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        silkTouchPickaxe.enchant(Enchantments.SILK_TOUCH, 1);
        List<ItemStack> silkTouchDrops = Block.getDrops(
                PyrionForgeRegistries.PYRION_ORE.get().defaultBlockState(),
                level,
                position,
                null,
                null,
                silkTouchPickaxe);
        test.assertTrue(containsItem(silkTouchDrops, PyrionForgeRegistries.PYRION_ORE.get().asItem()),
                "pyrion_ore must drop itself with silk touch");

        List<ItemStack> blockDrops = Block.getDrops(
                PyrionForgeRegistries.PYRION_BLOCK.get().defaultBlockState(),
                level,
                position,
                null,
                null,
                ItemStack.EMPTY);
        test.assertTrue(containsItem(blockDrops, PyrionForgeRegistries.PYRION_BLOCK.get().asItem()),
                "pyrion_block must drop itself");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void simpleMaterialDropsAreLoaded(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos position = BlockPos.ZERO;

        assertDrop(test, level, position, PyrionForgeRegistries.CREEKSTONE.get(),
                PyrionForgeRegistries.CREEKSTONE.get().asItem(), ItemStack.EMPTY);
        assertDrop(test, level, position, PyrionForgeRegistries.RING_IRON_ORE.get(),
                PyrionForgeRegistries.RAW_RING_IRON.get(), ItemStack.EMPTY);
        assertDrop(test, level, position, PyrionForgeRegistries.RESIN_ICE.get(),
                PyrionForgeRegistries.FROST_RESIN.get(), ItemStack.EMPTY);
        assertDrop(test, level, position, PyrionForgeRegistries.PEARL_REEF.get(),
                PyrionForgeRegistries.TIDE_PEARL.get(), ItemStack.EMPTY);
        assertDrop(test, level, position, PyrionForgeRegistries.RICH_PYRION_ORE.get(),
                PyrionForgeRegistries.RAW_PYRION.get(), ItemStack.EMPTY);

        ItemStack silkTouchPickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        silkTouchPickaxe.enchant(Enchantments.SILK_TOUCH, 1);
        assertDrop(test, level, position, PyrionForgeRegistries.RING_IRON_ORE.get(),
                PyrionForgeRegistries.RING_IRON_ORE.get().asItem(), silkTouchPickaxe);
        assertDrop(test, level, position, PyrionForgeRegistries.RESIN_ICE.get(),
                PyrionForgeRegistries.RESIN_ICE.get().asItem(), silkTouchPickaxe);
        assertDrop(test, level, position, PyrionForgeRegistries.PEARL_REEF.get(),
                PyrionForgeRegistries.PEARL_REEF.get().asItem(), silkTouchPickaxe);
        assertDrop(test, level, position, PyrionForgeRegistries.RICH_PYRION_ORE.get(),
                PyrionForgeRegistries.RICH_PYRION_ORE.get().asItem(), silkTouchPickaxe);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void researchRecipeMatchesAndProducesExpectedResult(GameTestHelper test) {
        ForgeResearchRecipe recipe = loadedResearchRecipe(test);
        SimpleContainer input = new SimpleContainer(2);
        input.setItem(0, new ItemStack(Items.IRON_INGOT));
        input.setItem(1, new ItemStack(Items.COPPER_INGOT));

        test.assertTrue(recipe.matches(input, test.getLevel()),
                "research_probe did not match its runtime ingredient container");
        Optional<ForgeResearchRecipe> managerMatch = test.getLevel().getRecipeManager().getRecipeFor(
                PyrionForgeRecipeRegistries.RESEARCH_TYPE.get(), input, test.getLevel());
        test.assertTrue(managerMatch.isPresent(),
                "RecipeManager did not find research_probe for matching input");
        test.assertTrue(managerMatch.get() == recipe,
                "RecipeManager returned a different research recipe instance");

        ItemStack result = recipe.getResultItem(test.getLevel().registryAccess());
        test.assertTrue(result.is(Items.IRON_NUGGET),
                "research_probe produced the wrong result item");
        test.assertTrue(result.getCount() == 1,
                "research_probe produced the wrong result count");

        SimpleContainer wrongInput = new SimpleContainer(2);
        wrongInput.setItem(0, new ItemStack(Items.IRON_INGOT));
        wrongInput.setItem(1, new ItemStack(Items.GOLD_INGOT));
        test.assertFalse(recipe.matches(wrongInput, test.getLevel()),
                "research_probe matched an invalid secondary ingredient");
        test.assertTrue(test.getLevel().getRecipeManager().getRecipeFor(
                        PyrionForgeRecipeRegistries.RESEARCH_TYPE.get(),
                        wrongInput,
                        test.getLevel()).isEmpty(),
                "RecipeManager found research_probe for invalid input");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion")
    public static void researchRecipeNetworkRoundTripPreservesDomainResult(GameTestHelper test) {
        ForgeResearchRecipe recipe = loadedResearchRecipe(test);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PyrionForgeRecipeRegistries.RESEARCH_SERIALIZER.get().toNetwork(buffer, recipe);
            ForgeResearchRecipe decoded =
                    PyrionForgeRecipeRegistries.RESEARCH_SERIALIZER.get().fromNetwork(RESEARCH_RECIPE_ID, buffer);
            test.assertTrue(decoded.spec().equals(recipe.spec()),
                    "Research recipe network round-trip changed the validated domain spec");
            test.assertTrue(decoded.getResultItem(test.getLevel().registryAccess()).is(Items.IRON_NUGGET),
                    "Research recipe network round-trip lost the result item");
        } finally {
            buffer.release();
        }
        test.succeed();
    }

    private static ForgeResearchRecipe loadedResearchRecipe(GameTestHelper test) {
        Optional<? extends Recipe<?>> loaded =
                test.getLevel().getRecipeManager().byKey(RESEARCH_RECIPE_ID);
        test.assertTrue(loaded.isPresent(),
                "research_probe recipe was not loaded from the Pyrion data pack");
        test.assertTrue(loaded.get() instanceof ForgeResearchRecipe,
                "research_probe was loaded with the wrong runtime recipe implementation");
        return (ForgeResearchRecipe) loaded.get();
    }

    private static boolean containsItem(List<ItemStack> stacks, net.minecraft.world.item.Item item) {
        return stacks.stream().anyMatch(stack -> stack.is(item));
    }

    private static void assertDrop(
            GameTestHelper test,
            ServerLevel level,
            BlockPos position,
            Block block,
            net.minecraft.world.item.Item expected,
            ItemStack tool) {
        List<ItemStack> drops = Block.getDrops(
                block.defaultBlockState(), level, position, null, null, tool);
        test.assertTrue(containsItem(drops, expected),
                block + " did not produce the expected drop " + expected);
    }
}
