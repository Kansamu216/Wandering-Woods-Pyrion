package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class BentReedGameTest {
    @GameTest(template = "root_walk_test")
    public static void driftReturnsOnBothBanks(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(6, 3, 6));
        var reed = Pyrion.BENT_REED.get();
        var fruit = Pyrion.STRANDED_FRUIT.get();
        test.assertTrue(reed.defaultBlockState().isRandomlyTicking(), "Bendgrass cannot catch drift during rain");
        for (var side : new Direction[]{Direction.WEST, Direction.EAST}) {
            var bank = center.relative(side, 4).above(side == Direction.WEST ? 0 : 2);
            var at = center.relative(side, 3);
            level.setBlockAndUpdate(bank.below(), Blocks.CLAY.defaultBlockState());
            level.setBlockAndUpdate(bank, reed.defaultBlockState());
            level.setBlockAndUpdate(at.below(), Blocks.WATER.defaultBlockState());
            reed.catchDrift(level, bank, center.getY(), center.getX());
            test.assertTrue(level.isEmptyBlock(at), "Isolated water caught drift");
            level.setBlockAndUpdate(center.relative(side, 2).below(), Blocks.WATER.defaultBlockState());
            reed.catchDrift(level, bank, center.getY(), center.getX());
            test.assertTrue(level.getBlockState(at).is(fruit), "No drift on the " + side + " bank");
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            var hit = new BlockHitResult(at.getCenter(), Direction.UP, at, false);
            fruit.useWithoutItem(level.getBlockState(at), level, at, player, hit);
            test.assertTrue(player.getInventory().countItem(fruit.asItem()) == 1, "Expected one fruit per pickup");
            test.assertTrue(level.isEmptyBlock(at) && level.getFluidState(at.below()).isSource(), "Lost creek water");
            reed.catchDrift(level, bank, center.getY(), center.getX());
            test.assertTrue(level.getBlockState(at).is(fruit) && level.getBlockState(bank).is(reed),
                    "Drift did not return to the same reed");
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void driftRespectsSharedWater(GameTestHelper test) {
        var level = test.getLevel();
        var at = test.absolutePos(new BlockPos(6, 3, 6));
        var bank = at.east();
        var reed = Pyrion.BENT_REED.get();
        int surface = at.getY();
        int channel = at.getX() - 4;
        level.setBlockAndUpdate(bank.below(), Blocks.GRAVEL.defaultBlockState());
        level.setBlockAndUpdate(bank, reed.defaultBlockState());
        level.setBlockAndUpdate(at.below(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(at.west().below(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(at, Blocks.LILY_PAD.defaultBlockState());
        reed.catchDrift(level, bank, surface, channel);
        test.assertTrue(level.getBlockState(at).is(Blocks.LILY_PAD), "Drift replaced a lily pad");
        level.removeBlock(at, false);
        var near = at.north(2);
        level.setBlockAndUpdate(near.below(), Blocks.WATER.defaultBlockState());
        for (var existing : java.util.List.of(Pyrion.FRUIT_HUSK.get(), Pyrion.STRANDED_FRUIT.get())) {
            level.setBlockAndUpdate(near, existing.defaultBlockState());
            reed.catchDrift(level, bank, surface, channel);
            test.assertTrue(level.isEmptyBlock(at) && level.getBlockState(near).is(existing),
                    "Second drift in the same patch");
        }
        level.removeBlock(near, false);
        reed.catchDrift(level, bank, surface, at.getX() - 2);
        test.assertTrue(level.isEmptyBlock(at), "Drift entered the navigation channel");
        reed.catchDrift(level, bank, surface, channel);
        test.assertTrue(level.getBlockState(at).is(Pyrion.STRANDED_FRUIT.get()), "Cleared patch stayed blocked");
        test.succeed();
    }
}
