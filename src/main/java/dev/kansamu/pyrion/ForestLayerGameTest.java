package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ForestLayerGameTest {
    @GameTest(template = "root_walk_test")
    public static void dryGapsKeepWetEdges(GameTestHelper test) {
        double previous = 0;
        for (int i = 0; i <= 100; i++) {
            double moisture = i / 100.0;
            double budget = .11 + .45 * moisture;
            double density = ForestFloor.pocketDensity(moisture, budget);
            test.assertTrue(density >= previous && density <= budget, "Cover budget at " + moisture);
            if (i == 0) test.assertTrue(density < budget / 2, "Dry clearing filled in");
            if (i >= 65) test.assertTrue(Math.abs(density - budget) < 1e-8, "Lost wet bank");
            previous = density;
        }
        test.assertTrue(ForestFloor.pocketCover(-.6, .1, 0) == ForestFlora.RUST_FROND.block.get()
                && ForestFloor.pocketCover(.6, .9, 0) == WorkshopTrees.FAN_FERN.get(), "Bed contrast lost");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void shelteredRootLeavesTrailAndCacheOpen(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absolutePos(new BlockPos(8, 4, 8));
        // Put the trunk and all three planting positions inside one chunk.
        int dx = (origin.getX() & 15) < 8 ? 4 : -4;
        int dz = (origin.getZ() & 15) < 8 ? 4 : -4;
        var at = origin.offset(dx, 0, dz);
        var log = WorkshopTrees.REDHEART.log.get().defaultBlockState();
        level.setBlock(at.west(), log, 2);
        level.setBlock(at.west().above(), log, 2);
        for (var pos : new BlockPos[]{at, at.north(), at.south()}) {
            level.setBlock(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.above(5), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2);
        }
        level.setBlock(at.north(2).below(), Blocks.ROOTED_DIRT.defaultBlockState(), 2);
        level.setBlock(at.south(2), Blocks.CHEST.defaultBlockState(), 2);
        RainUnderstory.place(level, at, RandomSource.create(952));
        double bed = ForestFloor.bed(level.getSeed(), at.getX(), at.getZ());
        var expected = bed > .12 ? ForestFlora.HONEY_CAP.block.get()
                : bed < -.22 ? ForestFlora.RUST_FROND.block.get() : WorkshopTrees.FAN_FERN.get();
        var state = level.getBlockState(at);
        test.assertTrue(state.is(expected) && state.canSurvive(level, at)
                && state.getCollisionShape(level, at).isEmpty(), "Root accent missing or blocking passage");
        test.assertTrue(level.isEmptyBlock(at.north()) && level.isEmptyBlock(at.south())
                && level.getBlockState(at.north(2).below()).is(Blocks.ROOTED_DIRT)
                && level.getBlockState(at.south(2)).is(Blocks.CHEST), "Trail or cache clearance lost");
        RainUnderstory.place(level, at, RandomSource.create(953));
        test.assertTrue(level.getBlockState(at).equals(state) && level.getBlockState(at.west()).equals(log),
                "Overlapping feature replaced the accent or trunk");
        test.succeed();
    }
}
