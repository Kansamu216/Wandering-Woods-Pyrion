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
public final class VeyraLitterGameTest {
    @GameTest(template = "tree_test")
    public static void dewFernRespectsLivingCoverAndPaving(GameTestHelper test) {
        var world = test.getLevel();
        var p = test.absolutePos(new BlockPos(8, 5, 8));
        for (var at : BlockPos.betweenClosed(p.offset(-1, -2, -1), p.offset(1, 1, 1))) {
            world.setBlock(at, (at.getY() < p.getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2);
        }
        world.setBlock(p, Blocks.FERN.defaultBlockState(), 2);
        test.assertTrue(!VeyraLitter.dew(world, p) && world.getBlockState(p).is(Blocks.FERN), "Replaced a fern");
        world.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(p.east().below(), Pyrion.WORN_PAVERS.get().defaultBlockState(), 2);
        test.assertFalse(VeyraLitter.dew(world, p), "Dew fern reached a paved lane");
        world.setBlock(p.east().below(), Blocks.DIRT.defaultBlockState(), 2);
        for (var block : new Block[]{Blocks.GRASS_BLOCK, Pyrion.LEAF_MOULD.get()}) {
            world.setBlock(p.below(), block.defaultBlockState(), 2);
            test.assertTrue(VeyraLitter.dew(world, p) && world.getBlockState(p).is(HorizonMaterials.DEW_FERN.get())
                    && world.getBlockState(p.below()).is(block), "Dew fern failed on " + block);
            world.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void litterKeepsOccupiedSoilAndPaving(GameTestHelper test) {
        var world = test.getLevel();
        var p = test.absolutePos(new BlockPos(8, 5, 8));
        world.setBlock(p.below(2), Blocks.DIRT.defaultBlockState(), 2);
        world.setBlock(p.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        world.setBlock(p, Blocks.FERN.defaultBlockState(), 2);
        test.assertTrue(!VeyraLitter.litter(world, p, true) && world.getBlockState(p).is(Blocks.FERN)
                && world.getBlockState(p.below()).is(Blocks.GRASS_BLOCK), "Litter uprooted live cover");
        world.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(p.below(), Pyrion.WORN_PAVERS.get().defaultBlockState(), 2);
        test.assertFalse(VeyraLitter.litter(world, p, true), "Litter replaced paving");
        world.setBlock(p.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        test.assertTrue(VeyraLitter.litter(world, p, true) && world.getBlockState(p.below()).is(Pyrion.LEAF_MOULD.get())
                && world.getBlockState(p).is(Blocks.MOSS_CARPET) && world.getBlockState(p.below(2)).is(Blocks.DIRT),
                "Expected supported moss on one layer of leaf mould");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void windfallFitsBeforeFirstWrite(GameTestHelper test) {
        var world = test.getLevel();
        var start = test.absolutePos(new BlockPos(9, 5, 9));
        var side = (start.getX() & 15) < 8 ? Direction.EAST : Direction.WEST;
        var end = start.relative(side, 2);
        for (var p : BlockPos.betweenClosed(start.offset(-3, -2, -1), start.offset(3, 1, 1))) {
            world.setBlock(p, (p.getY() < start.getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2);
        }
        for (var block : new Block[]{
                Blocks.WATER, Blocks.CHEST, Blocks.FERN, Pyrion.SAP_KNOT.get()}) {
            world.setBlock(end, block.defaultBlockState(), 2);
            test.assertTrue(!VeyraLitter.fragment(world, start, side, 3) && world.isEmptyBlock(start)
                    && world.getBlockState(end).is(block), "Windfall overwrote " + block);
        }
        world.setBlock(end, Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(end.below(), Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(!VeyraLitter.fragment(world, start, side, 3) && world.isEmptyBlock(start),
                "Fragment bridged a missing footing");
        world.setBlock(end.below(), Blocks.DIRT.defaultBlockState(), 2);
        var seam = start.offset(15 - (start.getX() & 15), 0, 0);
        test.assertFalse(VeyraLitter.fragment(world, seam, Direction.EAST, 2), "Fragment crossed a chunk");
        test.assertTrue(VeyraLitter.fragment(world, start, side, 3)
                && world.getBlockState(start).is(WorkshopTrees.CLOUDCROWN_WOOD.get())
                && world.getBlockState(end).is(WorkshopTrees.CLOUDCROWN.log.get())
                && world.getBlockState(end).getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X
                && world.getBlockState(start.above()).is(Blocks.MOSS_CARPET), "Missing mossy windfall");
        test.succeed();
    }
}
