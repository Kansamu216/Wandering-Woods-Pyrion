package dev.kansamu.pyrion;

import java.util.HashSet;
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
public final class TrailGlowGameTest {
    @GameTest(template = "tree_test")
    public static void glowFollowsBothShouldersThroughTheBend(GameTestHelper test) {
        for (long seed : new long[]{729123L, -47L}) {
            var seen = new HashSet<BlockPos>();
            var lilies = new HashSet<Integer>();
            boolean resin = false, quarry = false, ferry = false, left = false, right = false;
            for (int cz = 0; cz <= (HighwoodPlan.TRAIL_END >> 4); cz++) {
                for (int cx = -2; cx <= 4; cx++) {
                    var chunk = new ChunkPos(cx, cz);
                    var plan = TrailGlow.plan(seed, chunk);
                    test.assertTrue(plan.equals(TrailGlow.plan(seed, chunk)), "Unstable trail clump");
                    for (var shoot : plan) {
                        var pos = shoot.grade();
                        int x = pos.getX(), z = pos.getZ();
                        var row = new TrailVerge.Row(z);
                        test.assertTrue(chunk.equals(new ChunkPos(pos)) && seen.add(pos), "Duplicate or foreign " + pos);
                        test.assertTrue(row.nearest(x).distance(x) >= 2 && row.road().distance(x) <= 4
                                && pos.getY() == HighwoodPlan.pathY(z), "Off bank or in walking lane " + pos);
                        if (shoot.plant() == ForestFlora.MOTH_LILY.block.get()) {
                            test.assertTrue(lilies.add(z), "Stacked flowers on one row");
                            if (row.fork() != null) {
                                test.assertTrue(x > row.road().first() && x < row.fork().first(),
                                        "Fork flower missed the inside bank");
                                resin |= z == ResinBend.START + 5;
                                quarry |= z == QuarryTrail.FORK + 6;
                            }
                        }
                        ferry |= z >= HighwoodPlan.TRAIL_END - 12;
                        // Horizontal bearing from (15.5, 76, 181.5), not a claim about canopy occlusion.
                        if (shoot.plant() != Pyrion.CUPLEAF.get() && z >= 185 && z <= 199) {
                            double yaw = -Math.toDegrees(Math.atan2(x - 15, z - 181));
                            test.assertTrue(Math.abs(yaw + 42) < 18, "Bend light outside the approach view");
                            left |= x < HighwoodPlan.roadX(z);
                            right |= x > HighwoodPlan.roadX(z);
                        }
                    }
                }
            }
            test.assertTrue(left && right && resin && quarry && ferry, "Missing a turning point");
            test.assertTrue(lilies.size() == 4 && lilies.contains(183) && lilies.contains(194),
                    "Missing lower or upper bank light, or excess harvestable lilies");
            test.assertTrue(seen.size() >= 32 && seen.size() <= 48, "Expected sparse clumps");
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void glowFindsSlopingSoilWithoutReshapingIt(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(8, 6, 8));
        for (int dy = -2; dy <= 2; dy++) {
            var grade = center.offset(dy * 2, 0, 0);
            var feet = grade.above(dy);
            var flower = dy == 0 ? ForestFlora.MOTH_LILY.block.get()
                    : dy == 1 ? ForestFlora.EMBER_TIP.block.get() : Pyrion.CUPLEAF.get();
            var shoot = new TrailGlow.Shoot(grade, flower);
            level.setBlock(feet.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            level.setBlock(feet, Blocks.SHORT_GRASS.defaultBlockState(), 2);
            test.assertTrue(TrailGlow.plant(level, shoot), "Missing bank light " + feet);
            var plant = level.getBlockState(feet);
            test.assertTrue(plant.is(flower)
                    && plant.getLightEmission(level, feet) == (dy == 0 ? 9 : dy == 1 ? 7 : 5)
                    && plant.canSurvive(level, feet) && level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK),
                    "Changed soil, wrong light or unsupported plant");
            test.assertFalse(TrailGlow.plant(level, shoot), "Second pass replaced existing growth");
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void glowLeavesBridgeWaterAndHarvestAccessAlone(GameTestHelper test) {
        var level = test.getLevel();
        var feet = test.absolutePos(new BlockPos(8, 6, 8));
        var shoot = new TrailGlow.Shoot(feet, Pyrion.CUPLEAF.get());
        for (var ground : new Block[]{Blocks.WATER, Blocks.ROOTED_DIRT, Pyrion.WORN_PAVERS.get(),
                WorkshopTrees.BANNERFIG.planks.get()}) {
            level.setBlock(feet.below(), ground.defaultBlockState(), 2);
            test.assertTrue(!TrailGlow.plant(level, shoot) && level.getBlockState(feet.below()).is(ground)
                    && level.isEmptyBlock(feet), "Changed wet or paved column");
        }
        level.setBlock(feet.below(), Blocks.DIRT.defaultBlockState(), 2);
        level.setBlock(feet.west().below(), RainCache.get().defaultBlockState(), 2);
        test.assertFalse(TrailGlow.plant(level, shoot), "Covered access to a sunken cache");
        level.setBlock(feet.west().below(), Blocks.AIR.defaultBlockState(), 2);
        for (var protectedBlock : new Block[]{RainCache.get(), Pyrion.SAP_KNOT.get(), Pyrion.ROOT_BLOOM.get()}) {
            level.setBlock(feet.east(), protectedBlock.defaultBlockState(), 2);
            test.assertTrue(!TrailGlow.plant(level, shoot) && level.isEmptyBlock(feet)
                    && level.getBlockState(feet.east()).is(protectedBlock), "Obstructed harvest access");
        }
        test.succeed();
    }
}
