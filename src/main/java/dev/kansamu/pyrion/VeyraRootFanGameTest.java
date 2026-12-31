package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class VeyraRootFanGameTest {
    @GameTest(template = "tree_test")
    public static void extraFansNeedAClearView(GameTestHelper test) {
        var world = test.getLevel();
        var p = test.absolutePos(new BlockPos(9, 5, 9));
        var face = (p.getX() & 15) < 8 ? Direction.EAST : Direction.WEST;
        for (int i = 3; i <= 4; i++) {
            var at = p.relative(face, i);
            world.setBlock(at.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            world.setBlock(at, Blocks.FERN.defaultBlockState(), 2);
            world.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 2);
            world.setBlock(at.above(2), Blocks.AIR.defaultBlockState(), 2);
        }
        test.assertTrue(VeyraRootFan.visible(world, p, face), "Low ferns blocked the sightline");
        var trunk = p.relative(face, 4).above();
        world.setBlock(trunk, WorkshopTrees.CLOUDCROWN.log.get().defaultBlockState(), 2);
        test.assertTrue(!VeyraRootFan.visible(world, p, face)
                && world.getBlockState(trunk).is(WorkshopTrees.CLOUDCROWN.log.get()), "Ignored or cleared trunk");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void rootFanKeepsItsHarvestReachable(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(9, 5, 9));
        var p = center.offset((center.getX() & 15) < 8 ? 3 : -3, 0, (center.getZ() & 15) < 8 ? 3 : -3);
        for (var at : BlockPos.betweenClosed(p.offset(-2, -2, -2), p.offset(2, 5, 3))) {
            world.setBlock(at, (at.getY() < p.getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2);
        }
        var heel = p.east().north();
        world.setBlock(heel.below(), Blocks.AIR.defaultBlockState(), 2);
        test.assertFalse(VeyraRootFan.grow(world, p, Direction.EAST, Direction.SOUTH, 4), "Unsupported heel");
        world.setBlock(heel.below(), Blocks.DIRT.defaultBlockState(), 2);
        world.setBlock(p.south(2), Blocks.WATER.defaultBlockState(), 2);
        test.assertTrue(!VeyraRootFan.grow(world, p, Direction.EAST, Direction.SOUTH, 4)
                && world.isEmptyBlock(p) && world.getBlockState(p.south(2)).is(Blocks.WATER), "Flooded approach");
        world.setBlock(p.south(2), Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(heel, Blocks.FERN.defaultBlockState(), 2);
        test.assertTrue(!VeyraRootFan.grow(world, p, Direction.EAST, Direction.SOUTH, 4)
                && world.isEmptyBlock(p) && world.getBlockState(heel).is(Blocks.FERN), "Cleared occupied ground");
        world.setBlock(heel, Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(VeyraRootFan.grow(world, p, Direction.EAST, Direction.SOUTH, 4), "No root fan");
        var shelf = p.south().above();
        var cap = p.east().above(2);
        test.assertTrue(world.getBlockState(shelf).is(Pyrion.APRICOT_BRACKET.get())
                && world.getBlockState(shelf).canSurvive(world, shelf)
                && world.getBlockState(shelf.below(2)).is(Pyrion.LEAF_MOULD.get())
                && world.getBlockState(cap).is(ForestFlora.HONEY_CAP.block.get())
                && world.getBlockState(cap).canSurvive(world, cap)
                && world.isEmptyBlock(p.south(2)) && world.isEmptyBlock(shelf.south()), "Broken harvest pocket");
        test.succeed();
    }
}
