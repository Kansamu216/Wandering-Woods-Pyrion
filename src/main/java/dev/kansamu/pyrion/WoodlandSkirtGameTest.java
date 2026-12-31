package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WoodlandSkirtGameTest {
    private static BlockPos clearing(GameTestHelper test) {
        var center = test.absolutePos(new BlockPos(9, 5, 9));
        var foot = center.offset((center.getX() & 15) < 8 ? 3 : -3, 0, (center.getZ() & 15) < 8 ? 3 : -3);
        for (var p : BlockPos.betweenClosed(foot.offset(-1, -1, -1), foot.offset(1, 1, 1))) {
            var block = p.getY() < foot.getY() ? Blocks.GRASS_BLOCK : Blocks.AIR;
            test.getLevel().setBlock(p, block.defaultBlockState(), 2);
        }
        return foot;
    }

    @GameTest(template = "tree_test")
    public static void skirtFollowsStepsAndLivingTrunks(GameTestHelper test) {
        var level = test.getLevel();
        var foot = clearing(test);
        test.assertFalse(WoodlandSkirt.dress(level, foot, .28, .4, 1, false), "Sparse flat pocket filled");
        level.setBlock(foot.east(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        test.assertTrue(WoodlandSkirt.dress(level, foot, .28, .4, 1, false)
                && level.getBlockState(foot).is(Blocks.MOSSY_COBBLESTONE_SLAB)
                && level.getBlockState(foot.east()).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(foot.below()).is(Blocks.GRASS_BLOCK), "Step was reshaped");
        test.assertFalse(WoodlandSkirt.dress(level, foot, 0, 1, 20, false), "Replaced existing cover");
        for (var side : Direction.Plane.HORIZONTAL) {
            foot = clearing(test);
            var trunk = WorkshopTrees.CLOUDCROWN.log.get().defaultBlockState();
            level.setBlock(foot.relative(side), trunk, 2);
            level.setBlock(foot.relative(side).above(), trunk, 2);
            test.assertTrue(WoodlandSkirt.dress(level, foot, .1, .5, 0, false)
                    && level.getBlockState(foot).equals(trunk.setValue(RotatedPillarBlock.AXIS, side.getAxis()))
                    && level.getBlockState(foot.relative(side)).equals(trunk), "Disconnected root " + side);
        }
        foot = clearing(test);
        level.setBlock(foot.east(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        test.assertTrue(WoodlandSkirt.dress(level, foot, .1, .8, 1, true)
                && level.getBlockState(foot).is(Blocks.FERN), "Solid obstacle in the fig court");
        test.assertTrue(TrailGrade.clear(level, foot), "Regrowth blocked the next chunk's fig walk");
        foot = clearing(test);
        test.assertTrue(WoodlandSkirt.dress(level, foot, .2, .6, 24, true)
                && level.getBlockState(foot).is(Blocks.SHORT_GRASS) && TrailGrade.clear(level, foot),
                "Short grass must remain passable and replaceable");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void skirtKeepsAccessAndWaterClear(GameTestHelper test) {
        var level = test.getLevel();
        var foot = clearing(test);
        for (var block : new Block[]{Blocks.ROOTED_DIRT, Blocks.COARSE_DIRT, Pyrion.WORN_PAVERS.get(),
                Blocks.WATER, Blocks.OAK_PLANKS, Blocks.CHEST, Pyrion.ROOT_BLOOM.get(),
                Pyrion.SAP_KNOT.get(), Pyrion.APRICOT_BRACKET.get(), Pyrion.TRAIL_POST.get()}) {
            for (int y = -1; y <= 1; y++) {
                var edge = foot.offset(1, y, 1);
                var before = level.getBlockState(edge);
                level.setBlock(edge, block.defaultBlockState(), 2);
                test.assertTrue(!WoodlandSkirt.dress(level, foot, 0, 1, 1, false)
                        && !WoodlandSkirt.dress(level, foot, 0, 1, 1, true)
                        && level.isEmptyBlock(foot) && level.getBlockState(edge).is(block), "Blocked " + block);
                level.setBlock(edge, before, 2);
            }
        }
        level.setBlock(foot, Blocks.WATER.defaultBlockState(), 2);
        test.assertFalse(WoodlandSkirt.dress(level, foot, 0, 1, 1, false), "Filled water");
        level.setBlock(foot, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(foot.below(), Blocks.AIR.defaultBlockState(), 2);
        test.assertFalse(WoodlandSkirt.dress(level, foot, 0, 1, 1, false), "Floating cover");
        test.succeed();
    }
}
