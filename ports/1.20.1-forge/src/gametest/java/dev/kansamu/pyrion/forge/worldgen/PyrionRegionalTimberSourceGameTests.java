package dev.kansamu.pyrion.forge.worldgen;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.SAP_KNOT;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionRegionalTimberSourceGameTests {
    private static final String BATCH = "pyrion_regional_timber_sources";
    private static final BlockPos BASE = new BlockPos(8, 80, 8);

    // Detached protochunks exercise worldgen writes without requesting any saved woodland chunks.
    private static WorldGenRegion fixture(GameTestHelper test, String biome) {
        ServerLevel woods = test.getLevel().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id("wandering_woods")));
        var biomes = woods.registryAccess().registryOrThrow(Registries.BIOME);
        var holder = biomes.getHolderOrThrow(ResourceKey.create(Registries.BIOME, id(biome)));
        var chunk = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY, woods, biomes, null);
        chunk.setStatus(ChunkStatus.CARVERS);
        chunk.setBlockState(BASE.below(), Blocks.GRASS_BLOCK.defaultBlockState(), false);
        return new WorldGenRegion(woods, List.of(chunk), ChunkStatus.FEATURES, 0) {
            @Override public Holder<Biome> getBiome(BlockPos pos) { return holder; }
        };
    }

    private static boolean place(WorldGenRegion region, String name, long seed) {
        var feature = region.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(id(name));
        return feature.place(region, region.getLevel().getChunkSource().getGenerator(), RandomSource.create(seed), BASE);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pyrionRegionalTimberFossilLoot(GameTestHelper test) {
        var region = fixture(test, "geothermal_canyon");
        var seeds = RandomSource.create(407L);
        // The first two draws select a horizontal direction and the fossil branch.
        long seed = 1L;
        test.assertTrue(place(region, "regional_timber", seed), "Canyon feature rejected natural ground");
        var state = region.getBlockState(BASE);
        test.assertTrue(state.is(STONEWOOD.get()) && state.getValue(BlockStateProperties.AXIS).isHorizontal()
                && Boolean.FALSE.equals(state.getValue(state.getBlock().getStateDefinition().getProperty("placed"))),
                "Fossil has already spent its natural loot roll");
        var level = test.getLevel();
        var table = level.getServer().getLootData().getLootTable(state.getBlock().getLootTable());
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(BASE))
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.IRON_PICKAXE))
                .create(LootContextParamSets.BLOCK);
        int hearts = 0;
        for (int i = 0; i < 64; i++) {
            var drops = table.getRandomItems(params, seeds.nextLong());
            if (drops.stream().anyMatch(stack -> stack.is(STREAK_HEART.get()))) hearts++;
        }
        test.assertTrue(hearts > 0 && hearts < 64, "Missing or guaranteed streak heart");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pyrionRegionalTimberWildKnot(GameTestHelper test) {
        var seeds = RandomSource.create(1234L);
        for (int i = 0; i < 48; i++) {
            var region = fixture(test, "highwood");
            if (!place(region, "wild_bannerfig", seeds.nextLong())) continue;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var pos = BASE.above().relative(side);
                var knot = region.getBlockState(pos);
                if (!knot.is(SAP_KNOT.get())) continue;
                test.assertTrue(knot.getValue(BlockStateProperties.BERRIES)
                        && knot.getValue(BlockStateProperties.HORIZONTAL_FACING) == side
                        && knot.canSurvive(region, pos) && region.isEmptyBlock(pos.relative(side)),
                        "Wild knot is unripe, unsupported or obstructed");
                test.succeed();
                return;
            }
        }
        test.fail("Wild bannerfig never produced a knot");
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pyrionRegionalTimberFigHarvest(GameTestHelper test) {
        var level = test.getLevel();
        var trunk = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(trunk, BANNERFIG_LOG.get().defaultBlockState());
        var pos = trunk.east();
        test.assertTrue(WoodlandResourceEvents.attach(level, trunk, Direction.EAST, SAP_KNOT.get()),
                "No ripe knot on the fig");
        var player = test.makeMockSurvivalPlayer();
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.EAST, pos, false);
        for (int i = 0; i < 2; i++) {
            level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, hit);
        }
        test.assertTrue(player.getInventory().countItem(RING_RESIN.get()) == 1
                && !level.getBlockState(pos).getValue(BlockStateProperties.BERRIES), "Resin harvest duplicated or missing");
        test.assertTrue(!WoodlandResourceEvents.attach(level, trunk, Direction.EAST, SAP_KNOT.get()),
                "Occupied attachment replaced");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pyrionRegionalTimberDecorationBoundary(GameTestHelper test) {
        var region = fixture(test, "sova_glacier");
        var chunk = (ProtoChunk) region.getChunk(0, 0);
        chunk.setStatus(ChunkStatus.FEATURES);
        test.assertTrue(!place(region, "regional_timber", 9) && !place(region, "wild_bannerfig", 9)
                && region.getBlockState(BASE.below()).is(Blocks.GRASS_BLOCK), "Finished terrain was rewritten");
        var fresh = fixture(test, "sova_glacier");
        test.assertTrue(place(fresh, "regional_timber", 9), "New glacier refused");
        var ice = fresh.getBlockState(BASE.below());
        test.assertTrue(ice.is(BANDED_ICE.get()) || ice.is(RESIN_ICE.get()), "Glacier ice missing");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pyrionRegionalTimberBiomeWiring(GameTestHelper test) {
        var access = test.getLevel().registryAccess();
        var placed = access.registryOrThrow(Registries.PLACED_FEATURE);
        var configured = access.registryOrThrow(Registries.CONFIGURED_FEATURE);
        for (String biome : List.of("highwood", "forest_edge", "forest_bank", "ridgewood", "geothermal_canyon",
                "elan", "elan_heights", "sova", "sova_glacier", "lossa", "lossa_rift")) {
            boolean fig = List.of("highwood", "forest_edge", "forest_bank", "ridgewood").contains(biome);
            var entry = placed.get(id(fig ? "highwood_bannerfig" : biome + "_native_horizon"));
            var target = configured.get(id(fig ? "wild_bannerfig" : "regional_timber"));
            var settings = access.registryOrThrow(Registries.BIOME).get(id(biome)).getGenerationSettings();
            test.assertTrue(entry != null && entry.feature().value() == target && settings.hasFeature(entry),
                    "Missing natural resource placement in " + biome);
        }
        test.succeed();
    }
}
