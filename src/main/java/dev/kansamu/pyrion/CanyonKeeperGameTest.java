package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CanyonKeeperGameTest {
    @GameTest(template = "tree_test")
    public static void keeperHasConnectedHandsAndRecessedLights(GameTestHelper test) {
        var cells = new HashSet<BlockPos>();
        int lights = 0;
        for (int y = 1; y <= 15; y++) {
            for (int side = -5; side <= 5; side++) {
                for (int d = -3; d <= 5; d++) {
                    char stone = CanyonKeeper.voxel(d, y, side);
                    if (stone == '.') continue;
                    cells.add(new BlockPos(d, y, side));
                    if (stone != 'L') continue;
                    lights++;
                    for (int front = d + 1; front <= 5; front++) {
                        test.assertTrue(CanyonKeeper.voxel(front, y, side) == '.', "Obscured keeper light");
                    }
                }
            }
        }
        test.assertTrue(lights == 6 && CanyonKeeper.voxel(4, 5, 0) == 'L', "Lost hearth or excess lights");
        for (int sign : new int[]{-1, 1}) {
            test.assertTrue(CanyonKeeper.voxel(1, 11, sign) == 'L'
                    && CanyonKeeper.voxel(5, 5, 2 * sign) == 'W'
                    && CanyonKeeper.voxel(5, 5, 3 * sign) == 'W', "Missing eye or cupped hand");
        }
        var queue = new ArrayDeque<BlockPos>();
        queue.add(new BlockPos(0, 1, 0));
        while (!queue.isEmpty()) {
            var cell = queue.removeFirst();
            if (!cells.remove(cell)) continue;
            for (Direction dir : Direction.values()) queue.addLast(cell.relative(dir));
        }
        test.assertTrue(cells.isEmpty(), "Detached carving");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void keeperPreservesOccupiedOrHollowGround(GameTestHelper test) {
        var world = test.getLevel();
        var floor = test.absolutePos(new BlockPos(8, 4, 8));
        int top = floor.getY() + 8;
        world.setBlock(floor, Pyrion.CINDER_BRECCIA.get().defaultBlockState(), 2);
        world.setBlock(floor.below(), Blocks.AIR.defaultBlockState(), 2);
        test.assertFalse(CanyonKeeper.clear(world, floor.mutable(), top), "Bridged a cavity");
        world.setBlock(floor.below(), Blocks.BASALT.defaultBlockState(), 2);
        test.assertTrue(CanyonKeeper.clear(world, floor.mutable(), top), "Rejected bare scree");
        world.setBlock(floor.above(8), HorizonMaterials.STONEWOOD.get().defaultBlockState(), 2);
        test.assertFalse(CanyonKeeper.clear(world, floor.mutable(), top), "Cut a fossil at the crown");
        world.setBlock(floor.above(8), Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(floor, HorizonMaterials.SULFUR_CRUST.get().defaultBlockState(), 2);
        test.assertFalse(CanyonKeeper.clear(world, floor.mutable(), top), "Buried ore");
        world.setBlock(floor, Blocks.RED_TERRACOTTA.defaultBlockState(), 2);
        world.setBlock(floor.above(), Blocks.WATER.defaultBlockState(), 2);
        test.assertFalse(CanyonKeeper.clear(world, floor.mutable(), top), "Blocked spring water");
        test.assertTrue(world.getBlockState(floor.above()).is(Blocks.WATER), "Preflight wrote into water");
        test.succeed();
    }
}
