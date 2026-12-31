package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CanyonScrubGameTest {
    @GameTest(template = "tree_test")
    public static void ashRosettesTakeRootOnCanyonSoils(GameTestHelper test) {
        var world = test.getLevel();
        var p = test.absolutePos(new BlockPos(6, 5, 8));
        var flower = HorizonMaterials.ASH_ROSETTE.get();
        for (Block floor : new Block[]{HorizonMaterials.RED_SHALE.get(), Pyrion.CINDER_BRECCIA.get(),
                Blocks.ORANGE_TERRACOTTA, Blocks.COARSE_DIRT, HorizonMaterials.SINTER.get()}) {
            world.setBlock(p.below(), floor.defaultBlockState(), 2);
            CanyonWeathering.sprout(world, p.mutable(), flower);
            test.assertTrue(world.getBlockState(p).is(flower) && world.getBlockState(p).canSurvive(world, p),
                    "Unsupported rosette on " + floor);
            test.assertFalse(CanyonScrub.grow(world, p, 0, false), "Replaced a rosette");
            p = p.east();
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void windblownCrownStaysAttached(GameTestHelper test) {
        var world = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 5, 8));
        world.setBlock(root.below(), HorizonMaterials.SULFUR_CRUST.get().defaultBlockState(), 2);
        test.assertFalse(CanyonScrub.grow(world, root, 96, false), "Covered sulfur");
        world.setBlock(root.below(), HorizonMaterials.RED_SHALE.get().defaultBlockState(), 2);
        test.assertTrue(CanyonScrub.grow(world, root, 96, false), "Lost windblown tree");
        int leaves = 0;
        for (var p : BlockPos.betweenClosed(root.offset(-2, 0, -2), root.offset(2, 4, 2))) {
            var state = world.getBlockState(p);
            if (!state.is(HorizonTrees.Species.EMBERTHORN.leaves.get())) continue;
            test.assertTrue(state.getValue(LeavesBlock.DISTANCE) < 7, "Detached leaf");
            leaves++;
        }
        test.assertTrue(leaves >= 8, "Thin or clipped canopy");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void scrubKeepsValleyAccess(GameTestHelper test) {
        test.assertFalse(CanyonScrub.safe(-857, 1892, 97), "Obscured keeper");
        test.assertFalse(CanyonScrub.safe(-692, 2373, 66), "Blocked seam");
        test.assertFalse(CanyonScrub.safe(-824, 1976, 67), "Blocked kiln");
        test.assertFalse(CanyonScrub.safe(-800, 2250, 92), "Blocked arch");
        int flat = 0, wall = 0;
        for (int x = -880; x < -816; x++) for (int z = 1840; z < 1904; z++) {
            if (CanyonScrub.bloom(729123L, x, z, 0, false)) flat++;
            if (CanyonScrub.bloom(729123L, x, z, 2, false)) wall++;
        }
        test.assertTrue(flat > 0 && wall > flat && wall < 800, "Missing rocky pockets or continuous cover");
        test.succeed();
    }
}
