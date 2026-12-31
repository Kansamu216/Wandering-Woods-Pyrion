package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class TrailVergeGameTest {
    @GameTest(template = "tree_test")
    public static void grassReachesBendWithoutHidingTheTrack(GameTestHelper test) {
        test.assertFalse(TrailVerge.isTread(Blocks.GRASS_BLOCK.defaultBlockState()), "Pasture counted as a road");
        int pairs = 0;
        boolean previous = false;
        for (int z = 0; z < HighwoodPlan.TRAIL_END; z++) {
            var row = new TrailVerge.Row(z);
            var patch = TrailVerge.GrassPatch.at(729123L, row, z);
            if (patch == null) {
                previous = false;
                continue;
            }
            int x = patch.core();
            int y = HighwoodPlan.pathY(z);
            test.assertTrue(z >= 12 && Math.abs(z - GroveArch.Z) > 5
                    && y == HighwoodPlan.pathY(z - 1) && y == HighwoodPlan.pathY(z + 1),
                    "Grass reached a gateway or step at " + z);
            test.assertTrue(row.road().distance(x) == 0 && row.road().distance(x + patch.side()) == 1
                    && row.road().distance(x - patch.side()) <= 1 && !TrailVerge.exposed(729123L, x, z, 0),
                    "Broken shoulder or hidden paving at " + z);
            boolean tuft = z >= 181 && z <= 202 && patch.tuft(729123L, x, z);
            if (previous && tuft) pairs++;
            previous = tuft;
        }
        test.assertTrue(pairs > 0, "Expected a clump of short grass on the photographed bend");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void turfOnlyReplacesOpenEarth(GameTestHelper test) {
        var level = test.getLevel();
        var feet = test.absolutePos(new BlockPos(8, 4, 8));
        var patch = new TrailVerge.GrassPatch(feet.getX(), 1);
        for (var block : new Block[]{WorkshopTrees.BANNERFIG.planks.get(), Pyrion.WORN_PAVERS.get(), Blocks.WATER}) {
            level.setBlock(feet.below(), block.defaultBlockState(), 2);
            test.assertTrue(!patch.grow(level, feet) && level.getBlockState(feet.below()).is(block),
                    "Grass replaced protected footing");
        }
        level.setBlock(feet.below(), Blocks.ROOTED_DIRT.defaultBlockState(), 2);
        level.setBlock(feet, Blocks.STONE.defaultBlockState(), 2);
        test.assertFalse(patch.grow(level, feet), "Grass displaced an obstacle");
        level.removeBlock(feet, false);
        test.assertTrue(patch.grow(level, feet) && level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK)
                && (level.isEmptyBlock(feet) || level.getBlockState(feet).is(Blocks.SHORT_GRASS))
                && GroveTravel.safe(level, feet), "Grass obstructed the trail");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void brokenPavingFollowsTheBend(GameTestHelper test) {
        int groups = 0, pairs = 0, earth = 0;
        boolean previous = false;
        // Follow the same steps as the woodland route survey through the photographed bend.
        for (int z = 181; z <= 197; z++) {
            var row = new TrailVerge.Row(z);
            for (int x = row.road().first(); x <= row.road().last(); x++) {
                boolean brick = TrailVerge.exposed(729123L, x, z, 0);
                if (brick && !previous) groups++;
                if (brick && previous) pairs++;
                if (!brick) earth++;
                previous = brick;
                test.assertFalse(TrailVerge.exposed(729123L, x, z, 2), "Paving escaped the road");
            }
        }
        test.assertTrue(groups >= 2 && pairs >= 2 && earth >= 5, "Missing clusters or breaks at the ferry bend");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void wornPavingKeepsFootingAndClearance(GameTestHelper test) {
        var level = test.getLevel();
        var feet = test.absolutePos(new BlockPos(8, 4, 8));
        var floor = feet.below();
        var brick = Pyrion.WORN_PAVERS.get().defaultBlockState();
        level.setBlock(floor, brick, 2);
        test.assertTrue(TrailVerge.isTread(brick) && GroveTravel.safe(level, feet),
                "Worn pavers must support a returning player");
        test.assertFalse(TrailVerge.finish(level, feet, 1), "Verge replaced exposed brick");
        for (var material : new Block[]{WorkshopTrees.BANNERFIG.planks.get(), Blocks.WATER}) {
            level.setBlock(floor, material.defaultBlockState(), 2);
            test.assertTrue(!TrailVerge.finish(level, feet, 0) && level.getBlockState(floor).is(material),
                    "Paving replaced a bridge or water");
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void allTrailConnectorsStayOpen(GameTestHelper test) {
        int seams = 0;
        for (int z = 0; z < HighwoodPlan.TRAIL_END; z++) {
            var row = new TrailVerge.Row(z);
            seams += check(test, row, z, HighwoodPlan.roadX(z), HighwoodPlan.roadX(z + 1));
            if (z >= ResinBend.START && z <= ResinBend.END) {
                seams += check(test, row, z, ResinBend.x(z), ResinBend.x(z + 1));
            }
            if (z >= QuarryTrail.FORK && z < QuarryTrail.MOUTH) {
                seams += check(test, row, z, QuarryTrail.x(z), QuarryTrail.x(z + 1));
            }
        }
        test.assertTrue(seams > 0, "No chunk boundary tested");
        test.succeed();
    }

    private static int check(GameTestHelper test, TrailVerge.Row row, int z, int a, int b) {
        for (int x = Math.min(a, b); x <= Math.max(a, b); x++) {
            var span = row.nearest(x);
            test.assertTrue(span.distance(x) == 0 && span.near(new ChunkPos(x >> 4, z >> 4)),
                    "Road step exposed to planting at " + x + "," + z);
        }
        return (a >> 4) != (b >> 4) ? 1 : 0;
    }

    @GameTest(template = "root_walk_test")
    public static void slopedVergeLeavesBridgeAndWaterAlone(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(15, 5, 15));
        int plants = 0;
        for (int z = -12; z <= 12; z++) {
            for (int x = -12; x <= 12; x++) {
                var road = center.offset(x, 0, z);
                var foot = road.above(Math.floorMod(z, 5) - 2);
                level.setBlock(foot.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                if (!TrailVerge.plant(level, road, 5)) continue;
                plants++;
                test.assertTrue(level.getBlockState(foot.below()).is(Blocks.GRASS_BLOCK)
                        && !level.isEmptyBlock(foot) && level.getBlockState(foot).canSurvive(level, foot),
                        "Verge flattened a bank or placed unsupported cover at " + foot);
                if (level.getBlockState(foot).is(Blocks.LARGE_FERN)) {
                    test.assertTrue(level.getBlockState(foot.above()).is(Blocks.LARGE_FERN), "Missing upper fern");
                }
            }
        }
        test.assertTrue(plants > 0 && plants < 625, "Bank has no variation");
        var feet = center.east(13);
        for (var floor : new Block[]{WorkshopTrees.BANNERFIG.planks.get(), Blocks.WATER}) {
            level.setBlock(feet.below(), floor.defaultBlockState(), 2);
            test.assertTrue(!TrailVerge.plant(level, feet, 1) && !TrailVerge.plant(level, feet, 4)
                    && level.getBlockState(feet.below()).is(floor) && level.isEmptyBlock(feet), "Changed bridge or water");
        }
        level.setBlock(feet.below(), Blocks.COARSE_DIRT.defaultBlockState(), 2);
        test.assertTrue(!TrailVerge.plant(level, feet, 0) && level.isEmptyBlock(feet), "Planted on road");
        test.succeed();
    }
}
