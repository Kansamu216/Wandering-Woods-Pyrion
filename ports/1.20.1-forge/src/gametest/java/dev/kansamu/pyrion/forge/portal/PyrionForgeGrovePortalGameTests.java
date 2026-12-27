package dev.kansamu.pyrion.forge.portal;

import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.PYRION_TOTEM;

import dev.kansamu.pyrion.shared.PyrionIds;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeGrovePortalGameTests {
    private static final String BATCH = "pyrion_forge_grove_portal";

    private PyrionForgeGrovePortalGameTests() {}

    @GameTest(template = "empty", batch = BATCH)
    public static void grovePortalTotemActivatesEitherHalf(GameTestHelper test) {
        var world = test.getLevel();
        test.assertTrue(world.getServer().getLevel(GroveTravel.WOODS) != null, "Missing wandering_woods");
        var player = test.makeMockSurvivalPlayer();
        var sill = test.absolutePos(new BlockPos(0, 12, 0));
        for (var across : Direction.Plane.HORIZONTAL) {
            try (var plot = new Plot(world, sill, across)) {
                test.assertTrue(GroveFrame.tryBuild(world, sill, across), "Could not build " + across);
                var board = sill.relative(across);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
                test.assertTrue(!click(player, sill), "Ordinary item intercepted");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PYRION_TOTEM.get()));
                test.assertTrue(click(player, sill) && click(player, board), "Totem event missed " + across);
                test.assertTrue(sill.equals(GroveFrame.threshold(world, board)), "Wrong sill for joined board");
                test.assertTrue(player.getMainHandItem().getCount() == 1, "Totem consumed");
                world.setBlockAndUpdate(board.above(2), Blocks.WATER.defaultBlockState());
                test.assertTrue(!GroveFrame.matches(world, sill) && !click(player, board), "Wet opening accepted");
                world.setBlockAndUpdate(board.above(2), Blocks.AIR.defaultBlockState());
                world.setBlockAndUpdate(sill.above(4), Blocks.OAK_LOG.defaultBlockState());
                test.assertTrue(!GroveFrame.matches(world, sill), "Wrong lintel accepted");
            }
        }
        test.succeed();
    }

    private static boolean click(Player player, BlockPos pos) {
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
        return MinecraftForge.EVENT_BUS.post(event) && event.getCancellationResult().consumesAction();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void grovePortalRejectsHazardsAndUsesBoard(GameTestHelper test) {
        var world = test.getLevel();
        var sill = test.absolutePos(new BlockPos(0, 22, 0));
        try (var plot = new Plot(world, sill, Direction.EAST)) {
            var corner = sill.east(2).above(4);
            world.setBlockAndUpdate(corner, Blocks.STONE.defaultBlockState());
            test.assertTrue(!GroveFrame.tryBuild(world, sill, Direction.EAST)
                    && world.isEmptyBlock(sill.west()), "Blocked build wrote a partial frame");
            world.setBlockAndUpdate(corner, Blocks.AIR.defaultBlockState());
            test.assertTrue(GroveFrame.tryBuild(world, sill, Direction.EAST), "Gate failed");
            test.assertTrue(sill.above().equals(GroveTravel.returnSpot(world, sill)), "Wrong exact return");
            test.assertTrue(GroveTravel.usableExit(world, sill, null), "Player-built exit rejected");
            world.setBlockAndUpdate(sill.above(2), Blocks.STONE.defaultBlockState());
            test.assertTrue(GroveTravel.returnSpot(world, sill) == null
                    && !GroveTravel.safe(world, sill.above()), "Blocked headroom accepted");
            test.assertTrue(sill.east().above().equals(GroveTravel.fallbackSpot(world, sill)), "Missed board");
            world.setBlockAndUpdate(sill.above(2), Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(sill, Blocks.MAGMA_BLOCK.defaultBlockState());
            test.assertTrue(!GroveTravel.safe(world, sill.above()), "Magma floor accepted");
            test.assertTrue(GroveTravel.returnSpot(world, sill) == null, "Removed sill accepted");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void grovePortalSavedExitSurvivesDismantling(GameTestHelper test) {
        var world = test.getLevel();
        var feet = test.absolutePos(new BlockPos(0, 32, 0));
        var sill = feet.north(3);
        try (var plot = new Plot(world, sill, Direction.EAST)) {
            var landing = new GroveLanding();
            test.assertTrue(landing.establish(world, feet) && landing.isDirty(), "No saved entrance");
            var restored = GroveLanding.load(landing.save(new CompoundTag()).copy());
            test.assertTrue(feet.equals(restored.anchor()) && sill.equals(restored.exit()), "Lost gate positions");
            test.assertTrue(GroveTravel.missingSill(world, sill, sill.below(), Direction.UP) == null,
                    "Intact sill incorrectly treated as missing");
            world.setBlockAndUpdate(sill, Blocks.AIR.defaultBlockState());
            test.assertTrue(restored.establish(world, feet) && world.isEmptyBlock(sill), "Duplicated exit");
            test.assertTrue(sill.equals(GroveTravel.missingSill(world, restored.exit(), sill.below(), Direction.UP))
                    && GroveTravel.usableExit(world, sill, restored.exit()), "Missing sill rescue failed");
            test.assertTrue(GroveTravel.missingSill(world, sill, sill.below(), Direction.DOWN) == null,
                    "Wrong face accepted");
            world.setBlockAndUpdate(sill, Blocks.STONE.defaultBlockState());
            test.assertTrue(sill.equals(GroveTravel.missingSill(world, sill, sill, Direction.NORTH)),
                    "Replacement block rescue failed");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void grovePortalOriginsPersistPerPlayer(GameTestHelper test) {
        var world = test.getLevel();
        var first = new CompoundTag();
        var second = new CompoundTag();
        var a = new BlockPos(-351, 70, 110);
        var b = new BlockPos(235, -10, -51);
        String key = "pyrion:grove_sill";
        first.putLong(key, b.asLong());
        test.assertTrue(b.equals(GroveTravel.origin(first, world)), "Legacy return position lost");
        GroveTravel.rememberOrigin(first, a);
        GroveTravel.rememberOrigin(second, b);
        var respawn = new CompoundTag();
        respawn.put(Player.PERSISTED_NBT_TAG, first.getCompound(Player.PERSISTED_NBT_TAG).copy());
        test.assertTrue(!first.contains(key) && a.equals(GroveTravel.origin(respawn, world))
                && b.equals(GroveTravel.origin(second, world)), "Return positions mixed after respawn");
        GroveTravel.forgetOrigin(respawn);
        test.assertTrue(!respawn.getCompound(Player.PERSISTED_NBT_TAG).contains(key)
                && world.getSharedSpawnPos().equals(GroveTravel.origin(respawn, world))
                && b.equals(GroveTravel.origin(second, world)), "Return cleared the wrong player");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void grovePortalObstructedAnchorKeepsSharedExit(GameTestHelper test) {
        var world = test.getLevel();
        var feet = test.absolutePos(new BlockPos(0, 42, 0));
        var tag = new CompoundTag();
        tag.putLong("Anchor", feet.asLong());
        var exit = feet.north(3);
        try (var floor = new Plot(world, feet, Direction.EAST);
             var gate = new Plot(world, exit, Direction.EAST)) {
            var landing = GroveLanding.load(tag);
            test.assertTrue(landing.exit() == null && landing.establish(world, feet)
                    && exit.equals(landing.exit()), "Old anchor did not gain an exit");
            test.assertTrue(feet.equals(landing.nearby(world)), "Safe anchor ignored");
            world.setBlockAndUpdate(feet.above(), Blocks.STONE.defaultBlockState());
            var nearby = landing.nearby(world);
            test.assertTrue(nearby != null && !feet.equals(nearby) && GroveTravel.safe(world, nearby)
                    && feet.distSqr(nearby) <= 16, "Unsafe or distant alternate landing");
            test.assertTrue(!landing.establish(world, nearby) && feet.equals(landing.anchor())
                    && exit.equals(landing.exit()), "Blocked anchor moved the shared gate");
        }
        test.succeed();
    }

    // The shared empty template is 1x1x1. Use separate elevations and restore every touched cell.
    private static final class Plot implements AutoCloseable {
        private final ServerLevel level;
        private final LinkedHashMap<BlockPos, BlockState> before = new LinkedHashMap<>();

        Plot(ServerLevel level, BlockPos sill, Direction across) {
            this.level = level;
            for (int i = -1; i <= 2; i++) {
                for (int y = -1; y <= 4; y++) {
                    var pos = sill.relative(across, i).above(y);
                    before.put(pos, level.getBlockState(pos));
                    level.setBlockAndUpdate(pos, (y == -1 ? Blocks.DIRT : Blocks.AIR).defaultBlockState());
                }
            }
        }

        @Override public void close() {
            before.forEach(level::setBlockAndUpdate);
        }
    }
}
