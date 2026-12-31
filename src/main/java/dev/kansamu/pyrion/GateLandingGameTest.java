package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class GateLandingGameTest {
    private static BlockPos platform(GameTestHelper helper) {
        var level = helper.getLevel();
        var feet = helper.absolutePos(new BlockPos(4, 4, 4));
        for (var pos : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 1, 1))) {
            var block = pos.getY() < feet.getY() ? Blocks.STONE : Blocks.AIR;
            level.setBlockAndUpdate(pos, block.defaultBlockState());
        }
        return feet;
    }

    private static GroveLanding saved(ServerLevel level, BlockPos feet, BlockPos exit) {
        var tag = new CompoundTag();
        tag.putLong("Anchor", feet.asLong());
        tag.putLong("Exit", exit.asLong());
        return GroveLanding.load(tag, level.registryAccess());
    }

    @GameTest(template = "tree_test")
    public static void occupiedAnchorUsesAnotherStandingSpace(GameTestHelper helper) {
        var level = helper.getLevel();
        var feet = platform(helper);
        var landing = saved(level, feet, feet.north(3));
        var player = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "AtPortal"));
        try {
            var center = Vec3.atBottomCenterOf(feet);
            player.setPos(center.x, center.y, center.z);
            level.addNewPlayer(player);
            var next = landing.nearby(level);
            helper.assertTrue(next != null && !feet.equals(next) && GroveTravel.safe(level, next),
                    "A second traveler should land beside the first");
            player.setPos(center.x + 1, center.y, center.z);
            helper.assertTrue(feet.equals(landing.nearby(level)), "An adjacent player must leave the anchor usable");
        } finally {
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = "tree_test")
    public static void fallingFloorIsRejectedBeforeGravityTicks(GameTestHelper helper) {
        var level = helper.getLevel();
        var feet = platform(helper);
        level.setBlockAndUpdate(feet.below(3), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(feet.below(2), Blocks.GRAVEL.defaultBlockState());
        level.setBlockAndUpdate(feet.below(), Blocks.SAND.defaultBlockState());
        helper.assertTrue(!GroveTravel.safe(level, feet), "Unsupported sand over gravel is about to fall");
        level.setBlockAndUpdate(feet.below(3), Blocks.STONE.defaultBlockState());
        helper.assertTrue(GroveTravel.safe(level, feet), "Supported sand should remain usable");
        helper.succeed();
    }

    @GameTest(template = "tree_test")
    public static void builtOverExitKeepsSavedRoute(GameTestHelper helper) {
        var level = helper.getLevel();
        var feet = platform(helper);
        var exit = feet.north(3);
        var landing = saved(level, feet, exit);
        level.setBlockAndUpdate(exit, Blocks.BARREL.defaultBlockState());
        var barrel = level.getBlockEntity(exit);
        level.setBlockAndUpdate(feet.above(), Blocks.STONE_BRICKS.defaultBlockState());
        helper.assertTrue(landing.establish(level, feet), "An existing exit should not require a new frame");
        var next = landing.nearby(level);
        helper.assertTrue(next != null && !feet.equals(next) && GroveTravel.safe(level, next),
                "A blocked head space should divert the arrival");
        helper.assertTrue(feet.equals(landing.anchor()) && exit.equals(landing.exit())
                && barrel != null && barrel == level.getBlockEntity(exit)
                && level.getBlockState(feet.above()).is(Blocks.STONE_BRICKS), "Arrival changed a building or saved position");
        var clicked = GroveTravel.missingSill(level, landing.exit(), exit, Direction.UP);
        helper.assertTrue(exit.equals(clicked) && GroveTravel.usableExit(level, clicked, landing.exit()),
                "The saved exit must still work through its replacement block");
        helper.succeed();
    }

    @GameTest(template = "tree_test")
    public static void returnSkipsFloodedAndBlockedNeighbors(GameTestHelper helper) {
        var level = helper.getLevel();
        var feet = platform(helper);
        var sill = feet.below();
        level.setBlockAndUpdate(sill, Blocks.BRICKS.defaultBlockState());
        level.setBlockAndUpdate(feet.north(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(feet.east().above(), Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(feet.south().above(), Blocks.LAVA.defaultBlockState());
        helper.assertTrue(GroveTravel.returnSpot(level, sill) == null, "Replaced sill was accepted");
        helper.assertTrue(feet.west().equals(GroveTravel.fallbackSpot(level, sill)),
                "Return should use the dry, unobstructed side of the original sill");
        helper.succeed();
    }
}
