package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.HorizonTrees.Species.SNOWCEDAR;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SovaSnowCedarSurvey {
    @GameTest(template = "tree_test")
    public static void connectedWindCrown(GameTestHelper test) {
        var world = test.getLevel();
        var chunk = new ChunkPos(test.absolutePos(new BlockPos(5, 4, 5)));
        var base = new BlockPos(chunk.getMiddleBlockX(), world.getMaxBuildHeight() - 32, chunk.getMiddleBlockZ());
        for (int variant = 0; variant < 4; variant++) {
            long key = (long) variant << 19;
            var plan = SovaSnowCedar.plan(world, chunk, base, key);
            test.assertTrue(!plan.isEmpty(), "Missing crown " + variant);
            var reached = new HashSet<BlockPos>();
            var queue = new ArrayDeque<BlockPos>();
            queue.add(base);
            while (!queue.isEmpty()) {
                var p = queue.removeFirst();
                if (!reached.add(p)) continue;
                for (var d : Direction.values()) {
                    var n = p.relative(d);
                    if (plan.containsKey(n) && plan.get(n).is(SNOWCEDAR.log.get())) queue.add(n);
                }
            }
            int leaves = 0;
            for (var entry : plan.entrySet()) {
                var p = entry.getKey();
                var state = entry.getValue();
                test.assertTrue(new ChunkPos(p).equals(chunk), "Crossed chunk");
                if (state.is(SNOWCEDAR.log.get())) {
                    test.assertTrue(reached.contains(p), "Detached log " + p);
                    continue;
                }
                int distance = state.getValue(LeavesBlock.DISTANCE);
                int nearest = 7;
                for (var d : Direction.values()) {
                    var n = plan.get(p.relative(d));
                    if (n != null) nearest = Math.min(nearest,
                            n.is(SNOWCEDAR.log.get()) ? 0 : n.getValue(LeavesBlock.DISTANCE));
                }
                test.assertTrue(!state.getValue(LeavesBlock.PERSISTENT) && distance <= 6 && nearest + 1 == distance,
                        "Invalid decay path " + p);
                leaves++;
            }
            var bend = base.offset(2, 17 + variant, 0);
            test.assertTrue(leaves > 100 && plan.get(bend).getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X,
                    "Lost windward bend or foliage");
            var tip = bend.above(5);
            test.assertTrue(plan.containsKey(tip.below().east()) && plan.containsKey(bend.south())
                    && plan.containsKey(bend.west().south()), "Bare leader or exposed upper elbow");
            var drops = Block.getDrops(plan.get(tip), world, tip, null, null, new ItemStack(Items.SHEARS));
            test.assertTrue(drops.size() == 1 && drops.getFirst().is(SNOWCEDAR.leaves.get().asItem()), "Shears drop");
        }
        test.assertTrue(SovaSnowCedar.plan(world, chunk, base.east(7), 0).isEmpty(), "Clipped crown");
        test.succeed();
    }
}
