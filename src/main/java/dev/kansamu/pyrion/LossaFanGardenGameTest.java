package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaFanGardenGameTest {
    @GameTest(template = "tree_test")
    public static void fanRequiresOpenPassageAndIntactTips(GameTestHelper test) {
        var world = test.getLevel();
        // Fit the east-facing variant inside both the 19-block template and a single chunk.
        var origin = test.absolutePos(new BlockPos(0, 3, 0));
        int x = 4, z = 2;
        while (((origin.getX() + x) & 15) < 4 || ((origin.getX() + x) & 15) > 11) x++;
        while (((origin.getZ() + z) & 15) < 2 || ((origin.getZ() + z) & 15) > 9) z++;
        var bed = origin.offset(x, 0, z);
        var water = Blocks.WATER.defaultBlockState();
        for (var p : BlockPos.betweenClosed(bed.offset(-4, 1, -2), bed.offset(4, 10, 6))) {
            world.setBlock(p, water, 2);
        }
        world.setBlock(bed.below(), Blocks.STONE.defaultBlockState(), 2);
        world.setBlock(bed, Pyrion.PEARL_REEF.get().defaultBlockState(), 2);
        test.assertFalse(LossaFanGarden.build(world, bed, Direction.EAST, 0), "Covered a pearl reef");
        world.setBlock(bed, Pyrion.SHELLSTONE.get().defaultBlockState(), 2);
        world.setBlock(bed.below(), water, 2);
        test.assertFalse(LossaFanGarden.build(world, bed, Direction.EAST, 0), "Accepted a suspended floor");
        world.setBlock(bed.below(), Blocks.STONE.defaultBlockState(), 2);
        for (var p : new BlockPos[]{bed.offset(1, 3, 4), bed.offset(4, 9, 1)}) {
            world.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            test.assertTrue(!LossaFanGarden.build(world, bed, Direction.EAST, 0)
                    && Tidewillow.water(world.getBlockState(bed.above()))
                    && world.getBlockState(p).is(Blocks.STONE), "Obstruction overwritten or partial fan");
            world.setBlock(p, water, 2);
        }
        var sky = bed.offset(4, 10, 1);
        world.setBlock(sky, Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(!LossaFanGarden.build(world, bed, Direction.EAST, 0)
                && Tidewillow.water(world.getBlockState(bed.above())), "Emergent tip or partial spine");
        world.setBlock(sky, water, 2);
        var snag = bed.offset(3, 8, -2);
        world.setBlock(snag, Blocks.KELP.defaultBlockState(), 2);
        test.assertTrue(LossaFanGarden.build(world, bed, Direction.EAST, 0), "Missed open water");
        test.assertTrue(world.getBlockState(snag).is(Blocks.KELP)
                && Tidewillow.water(world.getBlockState(bed.offset(2, 7, -2))), "Clipped a blocked fork");
        for (var p : new BlockPos[]{bed.offset(-2, 6, 0), bed.offset(2, 6, 1),
                bed.offset(-2, 3, 1), bed.offset(0, 7, 0)}) {
            var tuft = world.getBlockState(p);
            test.assertTrue(tuft.is(HorizonMaterials.TIDE_VEIL.get()) && tuft.getFluidState().isSource()
                    && tuft.canSurvive(world, p), "Missing or unsupported veil");
        }
        var lace = bed.offset(0, 4, 1);
        var edge = world.getBlockState(lace);
        test.assertTrue((edge.is(Blocks.BRAIN_CORAL_WALL_FAN) || edge.is(Blocks.TUBE_CORAL_WALL_FAN))
                && edge.canSurvive(world, lace) && edge.getFluidState().isSource(), "Detached wall fan");
        var shoulder = bed.offset(-3, 6, 1);
        var pair = world.getBlockState(shoulder);
        test.assertTrue(pair.is(Blocks.SEA_PICKLE) && pair.getValue(SeaPickleBlock.PICKLES) == 2
                && pair.getFluidState().isSource() && pair.canSurvive(world, shoulder)
                && Tidewillow.water(world.getBlockState(bed.offset(2, 6, 0))), "Expected one lit shoulder");
        for (var p : new BlockPos[]{bed.offset(-3, 5, 2), bed.offset(-1, 6, 0), bed.offset(0, 6, 1)}) {
            var fan = world.getBlockState(p);
            test.assertTrue((fan.is(Blocks.FIRE_CORAL_WALL_FAN) || fan.is(Blocks.BRAIN_CORAL_WALL_FAN)
                    || fan.is(Blocks.BUBBLE_CORAL_WALL_FAN) || fan.is(Blocks.HORN_CORAL_WALL_FAN))
                    && fan.canSurvive(world, p) && fan.getFluidState().isSource(), "Solid or detached fringe");
        }
        test.assertTrue(Tidewillow.water(world.getBlockState(bed.offset(1, 7, 1)))
                && Tidewillow.water(world.getBlockState(bed.offset(-4, 6, 2))), "Closed the gaps between tips");
        var pocket = bed.offset(0, 4, -1);
        var crop = world.getBlockState(pocket);
        test.assertTrue(crop.is(Blocks.SEA_PICKLE) && crop.getValue(SeaPickleBlock.PICKLES) == 4
                && crop.getFluidState().isSource() && crop.canSurvive(world, pocket)
                && world.getBlockState(pocket.below()).is(Blocks.HORN_CORAL_BLOCK)
                && world.getBlockState(pocket.below(2)).is(Pyrion.SHELL_LIMESTONE.get()), "Missing wet harvest");
        for (var p : BlockPos.betweenClosed(bed.offset(1, 3, -2), bed.offset(2, 4, 4))) {
            test.assertTrue(Tidewillow.water(world.getBlockState(p)), "Blocked swim lane");
        }
        test.succeed();
    }
}
