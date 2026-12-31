package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WoodlandBrookGameTest {
    @GameTest(template = "tree_test")
    public static void gradingPreservesWholeColumns(GameTestHelper test) {
        var world = test.getLevel();
        var floor = test.absolutePos(new BlockPos(5, 5, 5));
        int ground = floor.getY() + 1;
        for (int i = -3; i <= 1; i++) world.setBlock(floor.above(i), Blocks.DIRT.defaultBlockState(), 2);
        var root = floor.above(2);
        world.setBlock(root, Blocks.OAK_LOG.defaultBlockState(), 2);
        world.setBlock(root.above(), Blocks.OAK_LOG.defaultBlockState(), 2);
        test.assertTrue(!WoodlandBrook.grade(world, floor, ground, ground, Blocks.CLAY)
                && world.getBlockState(root).is(Blocks.OAK_LOG) && world.getBlockState(root.above()).is(Blocks.OAK_LOG)
                && world.getBlockState(floor.above()).is(Blocks.DIRT) && world.getBlockState(floor.below(3)).is(Blocks.DIRT),
                "Tree or its support was cut before validation finished");
        world.setBlock(root, Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(floor.below(), Blocks.BARREL.defaultBlockState(), 2);
        var barrel = world.getBlockEntity(floor.below());
        test.assertTrue(barrel != null && !WoodlandBrook.grade(world, floor, ground, ground, Blocks.CLAY)
                && world.getBlockEntity(floor.below()) == barrel && world.getBlockState(floor).is(Blocks.DIRT),
                "Buried block entity was replaced");
        world.setBlock(floor.below(), Blocks.DIRT.defaultBlockState(), 2);
        for (var obstacle : new net.minecraft.world.level.block.Block[] {Blocks.OAK_LEAVES, Blocks.STONE_BRICKS, Blocks.WATER}) {
            world.setBlock(root, obstacle.defaultBlockState(), 2);
            test.assertTrue(!WoodlandBrook.grade(world, floor, ground, ground, Blocks.CLAY)
                    && world.getBlockState(root).is(obstacle), "Overwrote " + obstacle);
        }
        world.setBlock(root, Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(WoodlandBrook.grade(world, floor, ground, ground, Blocks.CLAY)
                && world.getBlockState(floor).is(Blocks.CLAY) && world.getBlockState(root.above()).is(Blocks.OAK_LOG),
                "Clear bed was skipped or overhead branch was removed");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void brookRejectsUnsupportedFillAndKeepsOre(GameTestHelper test) {
        var world = test.getLevel();
        var floor = test.absolutePos(new BlockPos(8, 7, 8));
        int y = floor.getY();
        for (int h = -5; h <= 3; h++) world.setBlock(floor.above(h), Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(floor, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        test.assertTrue(!WoodlandBrook.grade(world, floor, y, y, Blocks.GRAVEL)
                && world.isEmptyBlock(floor.below(3)) && world.getBlockState(floor).is(Blocks.GRASS_BLOCK),
                "Started a hanging creekstone plug in a cave");
        for (int i = 1; i <= 5; i++) world.setBlock(floor.below(i), Blocks.STONE.defaultBlockState(), 2);
        world.setBlock(floor.below(2), Blocks.COAL_ORE.defaultBlockState(), 2);
        test.assertTrue(!WoodlandBrook.grade(world, floor.above(4), y, y + 4, Blocks.GRASS_BLOCK)
                && world.isEmptyBlock(floor.above()), "Built a tall pillar from low terrain");
        test.assertTrue(WoodlandBrook.grade(world, floor, y, y, Blocks.GRAVEL)
                && world.getBlockState(floor.below(2)).is(Blocks.COAL_ORE), "Lost buried coal");
        world.setBlock(floor, Blocks.COAL_ORE.defaultBlockState(), 2);
        test.assertTrue(!WoodlandBrook.grade(world, floor, y, y, Blocks.CLAY)
                && world.getBlockState(floor).is(Blocks.COAL_ORE), "Replaced exposed ore");
        world.setBlock(floor, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        world.setBlock(floor.above(4), Blocks.OAK_LOG.defaultBlockState(), 2);
        test.assertTrue(!WoodlandBrook.gradeShoulder(world, floor.above(5), y)
                && world.isEmptyBlock(floor.above()), "Partially buried a tree on the seam");
        world.setBlock(floor.above(4), Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(WoodlandBrook.gradeShoulder(world, floor.above(5), y)
                && world.getBlockState(floor.above(5)).is(Blocks.GRASS_BLOCK)
                && world.getBlockState(floor.below(2)).is(Blocks.COAL_ORE), "Missing five-block shoulder");
        for (int h = 1; h <= 4; h++) {
            test.assertTrue(world.getBlockState(floor.above(h)).is(Blocks.DIRT), "Gap in the shoulder at " + h);
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void brookBlendsMeasuredShoulderInEitherDirection(GameTestHelper test) {
        // Seed 729123, Z=204. First number is the new bank next to the old grass at X=-288.
        int[] section = {89, 88, 87, 86, 87, 87, 87, 87};
        int[] columns = new int[16];
        columns[204 & 15] = 95;
        columns[208 & 15] = 90;
        columns[213 & 15] = 86;
        for (var side : new Direction[]{Direction.EAST, Direction.WEST}) {
            int boundary = side == Direction.EAST ? -288 : -289;
            var seam = new WoodlandBrook.Seam(side, boundary, columns);
            int prev = 95;
            for (int i = 0; i < section.length; i++) {
                int x = boundary - side.getStepX() * (i + 1);
                int y = seam.height(x, 204, section[i], section[i]);
                if (y == 0) y = section[i];
                test.assertTrue(Math.abs(y - prev) <= 1, "Moved cliff inland at " + x + " facing " + side);
                prev = y;
            }
            int first = boundary - side.getStepX();
            test.assertTrue(prev == 87 && seam.height(first, 208, 84, 83) == 89
                    && seam.height(first, 213, 84, 83) == 85, "Rim or channel left under the cut");
            test.assertTrue(seam.height(boundary, 204, 80, 80) == 0
                    && seam.height(boundary + side.getStepX(), 204, 80, 80) == 0
                    && seam.height(first, 205, 80, 80) == 0, "Targeted the old side or an unknown column");
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void brookStepsOnlyOnNewSide(GameTestHelper test) {
        var world = test.getLevel();
        var middle = test.absolutePos(new BlockPos(9, 6, 9));
        int local = middle.getX() & 15;
        var inward = local < 8 ? Direction.EAST : Direction.WEST;
        var edge = middle.relative(inward.getOpposite(), Math.min(local, 15 - local));
        var old = edge.relative(inward.getOpposite());
        int y = edge.getY();
        for (int h = -2; h <= 4; h++) world.setBlock(old.above(h), Blocks.DIRT.defaultBlockState(), 2);
        for (int i = 0; i < 3; i++) {
            test.assertTrue(WoodlandBrook.seamHeight(world, edge.relative(inward, i)) == y + 3 - i,
                    "High old bank did not taper at " + i);
        }
        test.assertTrue(world.getBlockState(old.above(4)).is(Blocks.DIRT), "Changed old side");
        for (int h = 1; h <= 4; h++) world.setBlock(old.above(h), Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(WoodlandBrook.seamHeight(world, edge) == 0, "Blocked a level shelf");
        for (int h = -2; h <= 0; h++) world.setBlock(old.above(h), Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(WoodlandBrook.seamHeight(world, edge) == y - 1
                && WoodlandBrook.seamHeight(world, edge.relative(inward)) == y,
                "Missing dry shoulder at low old bank");
        world.setBlock(old.below(), Blocks.GRAVEL.defaultBlockState(), 2);
        world.setBlock(old, Blocks.WATER.defaultBlockState(), 2);
        for (var side : Direction.Plane.HORIZONTAL) {
            if (side != inward.getOpposite()) world.setBlock(edge.relative(side), Blocks.STONE.defaultBlockState(), 2);
        }
        test.assertTrue(!WoodlandBrook.contained(world, edge, 1, y, Map.of())
                && world.getBlockState(old).is(Blocks.WATER), "Joined or rewrote an unrelated pond");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void brookChecksBothPoolAndLip(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(5, 5, 5));
        int rim = pos.getY() + 1;
        for (var side : Direction.Plane.HORIZONTAL) {
            for (int i = -1; i <= 1; i++) world.setBlock(pos.relative(side).above(i), Blocks.STONE.defaultBlockState(), 2);
        }
        test.assertTrue(WoodlandBrook.contained(world, pos, 2, rim, Map.of()), "Solid banks rejected");
        for (var gap : new BlockPos[] {pos.east().below(), pos.west().above(), pos.north()}) {
            world.setBlock(gap, Blocks.AIR.defaultBlockState(), 2);
            test.assertTrue(!WoodlandBrook.contained(world, pos, 2, rim, Map.of()), "Open bank at " + gap);
            world.setBlock(gap, Blocks.STONE.defaultBlockState(), 2);
        }
        test.succeed();
    }

    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void westernBrookStaysWithinItsBanks(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var forced = new HashSet<Integer>();
        for (int x = -20; x <= -17; x++) {
            if (world.setChunkForced(x, 13, true)) forced.add(x);
            world.getChunk(x, 13);
        }
        test.runAfterDelay(120, () -> {
            try {
                inspect(test, world);
            } finally {
                for (int x : forced) world.setChunkForced(x, 13, false);
            }
            test.succeed();
        });
    }

    private static void inspect(GameTestHelper test, ServerLevel world) {
        var pending = new ArrayDeque<BlockPos>();
        var water = new HashSet<BlockPos>();
        pending.add(new BlockPos(-264, 84, 212));
        int ferns = 0, stones = 0;
        while (!pending.isEmpty()) {
            var pos = pending.removeFirst();
            if (!world.getFluidState(pos).is(FluidTags.WATER) || !water.add(pos)) continue;
            test.assertTrue(pos.getX() >= -314 && pos.getX() <= -262 && pos.getZ() >= 209 && pos.getZ() <= 215
                    && pos.getY() >= 80 && pos.getY() <= 84, "Water escaped at " + pos);
            for (var side : Direction.values()) pending.add(pos.relative(side));
        }
        test.assertTrue(water.contains(new BlockPos(-312, 81, 212)), "Disconnected spring and tail pool");
        for (int i = 0; i < 3; i++) {
            var crossing = new BlockPos(-272 - i * 16, 84 - i, 213);
            test.assertTrue(water.contains(crossing) && water.contains(crossing.west())
                    && WoodlandBrook.finishedCrossing(world, crossing)
                    && WoodlandBrook.finishedCrossing(world, crossing.west()), "Broken shallow crossing at " + crossing);
        }
        for (int i = 0; i < 3; i++) {
            int x = -275 - 16 * i;
            boolean spill = false, pool = false;
            for (int z = 209; z <= 215; z++) {
                var lip = new BlockPos(x, 84 - i, z);
                spill |= water.contains(lip) && !world.getFluidState(lip).isSource();
                pool |= water.contains(lip.west(3).below(2));
            }
            test.assertTrue(spill && pool, "Missing spill or plunge pool at X=" + x);
        }
        for (var pos : BlockPos.betweenClosed(-314, 81, 208, -262, 87, 216)) {
            var state = world.getBlockState(pos);
            if (state.is(Blocks.FERN) || state.is(WorkshopTrees.FAN_FERN.get())) ferns++;
            if (state.is(Blocks.MOSSY_COBBLESTONE)) stones++;
        }
        test.assertTrue(ferns >= 6 && stones >= 4, "Missing fern beds or mossy banks");
        System.out.println("BROOK water=" + water.size() + " ferns=" + ferns + " stones=" + stones);
    }
}
