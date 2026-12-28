package dev.kansamu.pyrion.forge.worldgen;

import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.WIND_FLAX;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.*;
import static dev.kansamu.pyrion.forge.worldgen.WoodlandResourceEvents.id;

import dev.kansamu.pyrion.shared.PyrionIds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionWildPlantSourceGameTests {
    private static final String BATCH = "pyrion_wild_plant_sources";
    private static final BlockPos SURFACE = new BlockPos(8, 80, 8);
    private static final BlockPos ROOF = new BlockPos(8, 43, 8);
    private static final BlockPos FLOOR = ROOF.below(6);

    // One detached column with a dry surface and a five-block mineral cavity.
    private static WorldGenRegion fixture(GameTestHelper test, String biome) {
        var woods = test.getLevel().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id("wandering_woods")));
        var biomes = woods.registryAccess().registryOrThrow(Registries.BIOME);
        var holder = biomes.getHolderOrThrow(ResourceKey.create(Registries.BIOME, id(biome)));
        var chunk = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY, woods, biomes, null);
        chunk.setStatus(ChunkStatus.CARVERS);
        chunk.setBlockState(SURFACE.below(), Blocks.GRASS_BLOCK.defaultBlockState(), false);
        chunk.setBlockState(ROOF, Blocks.STONE.defaultBlockState(), false);
        chunk.setBlockState(FLOOR, Blocks.DEEPSLATE.defaultBlockState(), false);
        return new WorldGenRegion(woods, List.of(chunk), ChunkStatus.FEATURES, 0) {
            @Override public Holder<Biome> getBiome(BlockPos pos) { return holder; }
        };
    }

    private static boolean place(WorldGenRegion world, String feature, BlockPos pos, long seed) {
        var configured = world.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(id(feature));
        // Exercise our feature's own chunk guard. ConfiguredFeature.place would
        // reject foreign origins before calling it and log a vanilla write error.
        return invoke(world, configured, pos, seed);
    }

    private static <C extends net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration>
    boolean invoke(WorldGenRegion world, net.minecraft.world.level.levelgen.feature.ConfiguredFeature<C, ?> feature,
                   BlockPos pos, long seed) {
        return feature.feature().place(new net.minecraft.world.level.levelgen.feature.FeaturePlaceContext<>(
                java.util.Optional.of(feature), world, world.getLevel().getChunkSource().getGenerator(),
                RandomSource.create(seed), pos, feature.config()));
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void wildFlaxOnElanSod(GameTestHelper test) {
        for (String biome : List.of("elan", "elan_heights")) {
            var world = fixture(test, biome);
            var placed = world.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(id(biome + "_native_horizon"));
            var configured = world.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(id("regional_timber"));
            test.assertTrue(placed != null && placed.feature().value() == configured
                    && world.getBiome(SURFACE).value().getGenerationSettings().hasFeature(placed), "Missing " + biome + " placement");
            // First nextInt(4) is zero with this seed on a flat site without a root lip.
            test.assertTrue(place(world, "regional_timber", SURFACE, 4096)
                    && world.getBlockState(SURFACE.below()).is(GOLDEN_SOD.get())
                    && world.getBlockState(SURFACE).is(WIND_FLAX.get()), "Missing wild flax in " + biome);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void wildRingBloomFacingAndHarvest(GameTestHelper test) {
        var access = test.getLevel().registryAccess();
        var placed = access.registryOrThrow(Registries.PLACED_FEATURE).get(id("wild_ring_bloom"));
        var configured = access.registryOrThrow(Registries.CONFIGURED_FEATURE).get(id("wild_ring_bloom"));
        test.assertTrue(placed != null && placed.feature().value() == configured, "Missing ring bloom placement chain");
        for (String biome : List.of("highwood", "fig_bank", "plum_glade", "flooded_valley", "ridgewood")) {
            for (Direction facing : List.of(Direction.UP, Direction.DOWN)) {
                var world = fixture(test, biome);
                var pos = facing == Direction.UP ? FLOOR.above() : ROOF.below();
                test.assertTrue(place(world, "wild_ring_bloom", ROOF, facing == Direction.UP ? 0 : 4096),
                        "No cave placement in " + biome);
                var bloom = world.getBlockState(pos);
                test.assertTrue(bloom.is(RING_BLOOM.get()) && bloom.getValue(BlockStateProperties.FACING) == facing
                        && bloom.canSurvive(world, pos) && world.getBlockState(FLOOR).is(Blocks.DEEPSLATE)
                        && world.getBlockState(ROOF).is(Blocks.STONE), "Invalid cave attachment " + facing);
                var drops = Block.getDrops(bloom, test.getLevel(), pos, null, null, new ItemStack(Items.IRON_PICKAXE));
                test.assertTrue(drops.size() == 1 && ItemStack.matches(drops.get(0), new ItemStack(RING_BLOOM_ITEM.get())),
                        "Wild bloom did not yield exactly one flower");
            }
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void wildPlantDecorationBoundaries(GameTestHelper test) {
        var forest = fixture(test, "highwood");
        var elan = fixture(test, "elan");
        test.assertTrue(!place(forest, "wild_ring_bloom", ROOF.east(16), 0)
                && !place(elan, "regional_timber", SURFACE.east(16), 4096), "Crossed the decoration chunk boundary");
        test.assertTrue(!place(elan, "wild_ring_bloom", ROOF, 0)
                && !place(forest, "regional_timber", SURFACE, 4096), "Wrong regional habitat");
        for (var world : List.of(forest, elan)) {
            ((ProtoChunk) world.getChunk(0, 0)).setStatus(ChunkStatus.FEATURES);
            test.assertTrue(!place(world, "wild_ring_bloom", ROOF, 0)
                    && !place(world, "regional_timber", SURFACE, 4096)
                    && world.isEmptyBlock(FLOOR.above()) && world.isEmptyBlock(ROOF.below())
                    && world.isEmptyBlock(SURFACE) && world.getBlockState(SURFACE.below()).is(Blocks.GRASS_BLOCK),
                    "Decorated terrain was rewritten");
        }
        var wet = fixture(test, "highwood");
        wet.getChunk(0, 0).setBlockState(FLOOR.above(), Blocks.WATER.defaultBlockState(), false);
        test.assertTrue(!place(wet, "wild_ring_bloom", ROOF, 0) && wet.getBlockState(FLOOR.above()).is(Blocks.WATER),
                "Water displaced by a bloom");
        var occupied = fixture(test, "elan");
        occupied.getChunk(0, 0).setBlockState(SURFACE, Blocks.OAK_LOG.defaultBlockState(), false);
        test.assertTrue(!place(occupied, "regional_timber", SURFACE, 4096)
                && occupied.getBlockState(SURFACE).is(Blocks.OAK_LOG)
                && occupied.getBlockState(SURFACE.below()).is(Blocks.GRASS_BLOCK), "Flax replaced occupied terrain");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void flaxHarvestFollowsTool(GameTestHelper test) {
        var level = test.getLevel();
        var state = WIND_FLAX.get().defaultBlockState();
        var normal = Block.getDrops(state, level, SURFACE, null, null, ItemStack.EMPTY);
        test.assertTrue(normal.size() == 1 && ItemStack.matches(normal.get(0), new ItemStack(WIND_FLOSS.get())),
                "Plain flax must yield one wind floss");
        var silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(Enchantments.SILK_TOUCH, 1);
        var intact = Block.getDrops(state, level, SURFACE, null, null, silk);
        test.assertTrue(intact.size() == 1 && ItemStack.matches(intact.get(0), new ItemStack(WIND_FLAX.get())),
                "Silk Touch must yield only the plant");
        var fortune = new ItemStack(Items.IRON_PICKAXE);
        fortune.enchant(Enchantments.BLOCK_FORTUNE, 3);
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(SURFACE))
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, fortune).create(LootContextParamSets.BLOCK);
        var table = level.getServer().getLootData().getLootTable(state.getBlock().getLootTable());
        var seeds = RandomSource.create(42);
        boolean bonus = false;
        for (int i = 0; i < 32; i++) {
            var drops = table.getRandomItems(params, seeds.nextLong());
            test.assertTrue(drops.size() == 1 && drops.get(0).is(WIND_FLOSS.get())
                    && drops.get(0).getCount() >= 1 && drops.get(0).getCount() <= 4, "Invalid Fortune III drop");
            bonus |= drops.get(0).getCount() > 1;
        }
        test.assertTrue(bonus, "Fortune never increased wind floss");
        test.succeed();
    }
}
