package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WoodlandSignsGameTest {
    private static BlockPos clearing(GameTestHelper test) {
        var center = test.absolutePos(new BlockPos(9, 5, 9));
        var foot = center.offset((center.getX() & 15) < 8 ? 4 : -4, 0, (center.getZ() & 15) < 8 ? 4 : -4);
        var level = test.getLevel();
        for (var at : BlockPos.betweenClosed(foot.offset(-3, -2, -3), foot.offset(3, 1, 3))) {
            var block = at.getY() < foot.getY() ? Blocks.GRASS_BLOCK : Blocks.AIR;
            level.setBlock(at, block.defaultBlockState(), 2);
        }
        test.assertTrue(WoodlandSigns.clear(level, foot), "Clean forest floor rejected");
        return foot;
    }

    @GameTest(template = "tree_test")
    public static void woodlandFindsRotateWithTheirSupports(GameTestHelper test) {
        var level = test.getLevel();
        for (var sign : WoodlandSigns.Sign.values()) for (var along : Direction.Plane.HORIZONTAL) {
            var foot = clearing(test);
            var side = along.getClockWise();
            var hollow = foot.relative(side);
            test.assertTrue(WoodlandSigns.build(level, foot, along, sign, level::ensureCanWrite), "Missing " + sign);
            var log = level.getBlockState(foot);
            test.assertTrue(log.is(WorkshopTrees.CLOUDCROWN.log.get())
                    && log.getValue(RotatedPillarBlock.AXIS) == along.getAxis(), "Wrong trunk axis");
            switch (sign) {
                case WINDFALL -> {
                    var shelf = level.getBlockState(hollow);
                    test.assertTrue(shelf.is(Pyrion.APRICOT_BRACKET.get())
                            && shelf.getValue(ClippablePlant.FACE) == side
                            && level.isEmptyBlock(hollow.relative(side))
                            && level.getBlockState(hollow.relative(along)).is(ForestFlora.HONEY_CAP.block.get()),
                            "Shelf or picking space missing");
                }
                case NEST -> test.assertTrue(level.getBlockState(hollow).is(Blocks.MOSS_CARPET)
                        && level.getBlockState(hollow.relative(side)).is(Blocks.BROWN_CARPET)
                        && level.getBlockState(foot.relative(side.getOpposite())).is(ForestFlora.HONEY_CAP.block.get()),
                        "Missing bedding or concealed cap");
                case MEAL -> test.assertTrue(level.getBlockState(foot.relative(along)).is(Pyrion.FRUIT_HUSK.get())
                        && level.getBlockState(hollow.relative(along.getOpposite())).is(Pyrion.STRANDED_FRUIT.get()),
                        "Shell does not lead to fruit");
            }
            for (var pos : BlockPos.betweenClosed(foot.offset(-2, 0, -2), foot.offset(2, 1, 2))) {
                var state = level.getBlockState(pos);
                test.assertTrue(state.isAir() || state.canSurvive(level, pos), "Unsupported " + state);
            }
            test.assertTrue(!WoodlandSigns.clear(level, foot), "Repeated decoration accepted");
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void woodlandCluesLeavePathsAndSuppliesAlone(GameTestHelper test) {
        var level = test.getLevel();
        var foot = clearing(test);
        var edge = foot.east(3);
        for (var block : new net.minecraft.world.level.block.Block[]{Blocks.ROOTED_DIRT, Blocks.COARSE_DIRT,
                Pyrion.WORN_PAVERS.get(), Blocks.CHEST, Pyrion.SAP_KNOT.get(), Pyrion.TRAIL_POST.get()}) {
            level.setBlock(edge.below(), block.defaultBlockState(), 2);
            test.assertTrue(!WoodlandSigns.clear(level, foot), "Ignored " + block);
        }
        level.setBlock(edge.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        level.setBlock(edge, RainCache.state(Direction.WEST, 0, true), 2);
        test.assertTrue(!WoodlandSigns.clear(level, foot), "Rain cache shoulder lost");
        level.setBlock(edge, Blocks.AIR.defaultBlockState(), 2);
        var front = foot.south(2);
        test.assertTrue(!WoodlandSigns.build(level, foot, Direction.EAST, WoodlandSigns.Sign.WINDFALL,
                pos -> !pos.equals(front)), "Reserved picking space ignored");
        level.setBlock(front.below(), Blocks.WATER.defaultBlockState(), 2);
        test.assertTrue(!WoodlandSigns.build(level, foot, Direction.EAST, WoodlandSigns.Sign.WINDFALL,
                level::ensureCanWrite), "Blocked access to bracket");
        level.setBlock(foot.west().south(2).below(), Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(!WoodlandSigns.build(level, foot, Direction.EAST, WoodlandSigns.Sign.MEAL,
                level::ensureCanWrite), "Unsupported final frond accepted");
        for (var at : BlockPos.betweenClosed(foot.offset(-2, 0, -2), foot.offset(2, 1, 2))) {
            test.assertTrue(level.isEmptyBlock(at), "Partial sign at " + at);
        }
        test.succeed();
    }
}
