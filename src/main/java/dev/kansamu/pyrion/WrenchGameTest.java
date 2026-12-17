package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WrenchGameTest {
    private static Player operator(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Pyrion.WRENCH.get()));
        return player;
    }

    private static boolean use(Player player, BlockPos pos, boolean reverse) {
        player.setShiftKeyDown(reverse);
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        return player.getMainHandItem().onItemUseFirst(context).consumesAction();
    }

    @GameTest(template = "root_walk_test")
    public static void turnWorkingFramesFromCorner(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(6, 2, 6));
        var player = operator(test);
        for (WorkshopFrame frame : List.of(Pyrion.FORGING_TABLE.get(), Pyrion.ASSEMBLY_TABLE.get())) {
            var state = frame.defaultBlockState();
            level.setBlockAndUpdate(root, state);
            frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
            var controller = level.getBlockEntity(root);
            if (controller instanceof ForgingTable table) {
                table.inventory.setItem(0, new ItemStack(SteelGear.INGOT.get(), 2));
                table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 250), FluidAction.EXECUTE);
                DriveGameTest.crank(level, root.west(2));
                ForgingTable.tick(level, root, state, table);
                level.removeBlock(root.west(2), false);
            }
            var front = Direction.NORTH;
            for (int turn = 0; turn < 4; turn++) {
                var corner = frame.location(root, front, frame.count() - 1);
                test.assertTrue(use(player, corner, false), "Corner turn refused");
                front = front.getClockWise();
                for (int i = 0; i < frame.count(); i++) {
                    var pos = frame.location(root, front, i);
                    test.assertTrue(WorkshopFrame.machine(level, pos) == controller, "Detached machine part");
                    test.assertTrue(level.getBlockState(pos).getValue(frame.cellProperty()) == i, "Wrong cell index");
                }
                var back = front.getOpposite();
                test.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, root.relative(back, frame.depth - 1), back) != null, "Rear port missing");
            }
            if (controller instanceof ForgingTable table) {
                test.assertTrue(table.data.get(0) == 250 && table.data.get(1) == 2 && table.inventory.getItem(0).getCount() == 2,
                        "Turn reset processing or lost inputs");
            }
            level.removeBlock(root, false);
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void kilnBlockedThenReverse(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(5, 2, 5));
        var player = operator(test);
        var state = Pyrion.CORE.get().defaultBlockState().setValue(KilnBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        state.getBlock().setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var kiln = (Kiln) level.getBlockEntity(root);
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get(), 3));
        level.setBlockAndUpdate(root.north().west(), Blocks.STONE.defaultBlockState());
        test.assertTrue(!use(player, root.west(), false), "Obstacle was overwritten");
        test.assertTrue(level.getBlockState(root) == state && level.getBlockState(root.north().west()).is(Blocks.STONE), "Failed rotation changed blocks");
        test.assertTrue(use(player, root.west(), true), "Reverse turn failed");
        test.assertTrue(level.getBlockEntity(root) == kiln && kiln.getItem(0).getCount() == 3, "Lost kiln inventory");
        test.assertTrue(level.getBlockState(root.south()).is(Pyrion.CORE.get()) && level.isEmptyBlock(root.west()), "Wrong retort position");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void steelPortFollowsUpperCorner(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 2, 8));
        var player = operator(test);
        var state = Pyrion.STEEL_FURNACE.get().defaultBlockState().setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE);
        level.setBlockAndUpdate(root, state);
        state.getBlock().setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnace) level.getBlockEntity(root);
        var old = level.getCapability(Capabilities.FluidHandler.BLOCK, root.east().south(), Direction.EAST);
        test.assertTrue(old != null && old.fill(new FluidStack(Pyrion.SOURCE.get(), 333), FluidAction.EXECUTE) == 333, "Initial port missing");
        test.assertTrue(use(player, SteelFurnaceBlock.location(root, Direction.NORTH, 17), false), "Upper corner failed");
        var port = SteelFurnaceBlock.location(root, Direction.EAST, SteelFurnaceBlock.PORT);
        var handler = level.getCapability(Capabilities.FluidHandler.BLOCK, port, Direction.SOUTH);
        test.assertTrue(handler != null && handler.getFluidInTank(0).getAmount() == 333
                && old.fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE) == 0 && furnace.data.get(1) == 333, "Rotated steel port lost fluid");
        test.assertTrue(level.getBlockEntity(root) == furnace && level.isEmptyBlock(root.east()), "Old shell survived");
        test.succeed();
    }
    @GameTest(template = "root_walk_test")
    public static void furnaceAutomationTurnsWithShell(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(6, 2, 6));
        var player = operator(test);
        for (var block : java.util.List.<net.minecraft.world.level.block.Block>of(Pyrion.CORE.get(), Pyrion.STEEL_FURNACE.get())) {
            var state = block.defaultBlockState().setValue(SteelFurnaceBlock.CELL, 1).setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
            level.setBlockAndUpdate(root, state);
            block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
            var item = Capabilities.ItemHandler.BLOCK;
            var coal = new ItemStack(net.minecraft.world.item.Items.COAL);
            var front = Direction.NORTH;
            for (int turn = 0; turn < 4; turn++) {
                var previous = level.getCapability(item, root.above(2), front);
                var corner = SteelFurnaceBlock.location(root, front, 17);
                test.assertTrue(previous != null && use(player, corner, false), "Furnace rotation failed from " + front);
                var oldFront = front;
                front = front.getClockWise();
                test.assertTrue(level.getBlockState(root).getValue(SteelFurnaceBlock.FACING) == front, "Unexpected furnace orientation");
                var next = level.getCapability(item, root.above(2), front);
                test.assertTrue(level.getCapability(item, root.above(2), oldFront) == null
                        && !previous.insertItem(1, coal, false).isEmpty() && next != null && next.insertItem(1, coal, true).isEmpty(),
                        "Stale input after a quarter turn from " + oldFront);
                test.assertTrue(level.getCapability(item, root, oldFront) == null && level.getCapability(item, root, front) != null,
                        "Tray did not follow rotation to " + front);
                if (Pyrion.withCreate()) {
                    CreateArmGameTestSupport.verifyTransfers(test, root);
                    if (level.getBlockEntity(root) instanceof Kiln kiln) {
                        kiln.setItem(0, ItemStack.EMPTY);
                    } else {
                        var furnace = (SteelFurnace) level.getBlockEntity(root);
                        furnace.inventory.setItem(0, ItemStack.EMPTY);
                        furnace.inventory.setItem(1, ItemStack.EMPTY);
                    }
                }
            }
            var next = level.getCapability(item, root.above(2), front);
            level.removeBlock(root, false);
            test.assertTrue(!next.insertItem(1, coal, false).isEmpty(), "Removed furnace accepted items");
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 100)
    public static void turnAndReleaseBearing(GameTestHelper test) {
        var items = Capabilities.ItemHandler.BLOCK;
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(10, 4, 10));
        var block = Pyrion.FORGING_TABLE.get();
        var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var oldPort = level.getCapability(Capabilities.FluidHandler.BLOCK, root.south(), Direction.SOUTH);
        var batch = new FluidStack(Pyrion.SOURCE.get(), 250);
        test.assertTrue(oldPort != null && oldPort.fill(batch, FluidAction.EXECUTE) == 250, "Forge inlet missing");
        var oldFeed = level.getCapability(items, root.east(), Direction.UP);
        var oldTray = level.getCapability(items, root, Direction.NORTH);
        var table = (ForgingTable) level.getBlockEntity(root);
        var steel = new ItemStack(SteelGear.INGOT.get());
        test.assertTrue(oldFeed != null && oldTray != null && oldFeed.insertItem(0, steel.copy(), false).isEmpty(), "No initial feed");
        table.inventory.setItem(ForgingTable.OUTPUT, new ItemStack(Pyrion.STEEL_PLATE.get()));
        var player = operator(test);
        Runnable rotate = () -> {
            test.assertTrue(use(player, root, false), "Could not turn forge");
            var port = level.getCapability(Capabilities.FluidHandler.BLOCK, root.west(), Direction.WEST);
            test.assertTrue(port != null && port.getFluidInTank(0).getAmount() == 250 && oldPort.fill(batch, FluidAction.EXECUTE) == 0,
                    "Port leaked after turn");
            for (boolean simulate : new boolean[]{true, false}) {
                test.assertTrue(oldFeed.insertItem(0, steel.copy(), simulate).getCount() == 1
                        && oldTray.extractItem(ForgingTable.OUTPUT, 1, simulate).isEmpty(), "Old item port still active");
            }
            var feed = level.getCapability(items, root.south(), Direction.UP);
            var tray = level.getCapability(items, root, Direction.EAST);
            test.assertTrue(feed != null && tray != null && feed.getStackInSlot(0).getCount() == 1
                    && feed.insertItem(0, steel.copy(), true).isEmpty()
                    && tray.extractItem(ForgingTable.OUTPUT, 1, false).is(Pyrion.STEEL_PLATE.get()), "Rotated item ports failed");
        };
        if (Pyrion.withCreate()) CreateSteelLine.turnUnderLoad(test, root, rotate);
        else {
            rotate.run();
            level.removeBlock(root, false);
            test.assertTrue(level.getBlockEntity(root.west()) == null, "Orphan port");
            test.succeed();
        }
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 650)
    public static void blockedKilnResumesWithoutLoss(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 4, 12));
        var block = Pyrion.CORE.get();
        var state = block.defaultBlockState().setValue(KilnBlock.CELL, KilnBlock.CORE)
                .setValue(KilnBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var kiln = (Kiln) level.getBlockEntity(root);
        var tankPos = root.east(Pyrion.withCreate() ? 5 : 2);
        level.setBlockAndUpdate(tankPos, Pyrion.TANK.get().defaultBlockState());
        var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, tankPos, Direction.WEST);
        test.assertTrue(tank != null, "Missing receiving tank");
        int capacity = tank.getTankCapacity(0);
        int start = capacity - 100;
        test.assertTrue(tank.fill(new FluidStack(Pyrion.SOURCE.get(), start), FluidAction.EXECUTE) == start, "Tank setup failed");
        if (Pyrion.withCreate()) CreateSteelLine.pumpLine(level, root.east(3), Direction.EAST);
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get(), 2));
        kiln.setItem(1, new ItemStack(net.minecraft.world.item.Items.COAL));
        test.runAfterDelay(275, () -> {
            test.assertTrue(tank.getFluidInTank(0).getAmount() == capacity && kiln.menuValue(2) == 150
                    && kiln.getItem(0).getCount() == 1 && kiln.menuValue(0) == 0, "Backpressure failed: " + kiln.menuValue(1));
            test.assertTrue(tank.drain(400, FluidAction.EXECUTE).getAmount() == 400, "Could not make space");
        });
        test.runAfterDelay(580, () -> {
            test.assertTrue(tank.getFluidInTank(0).getAmount() == capacity && kiln.menuValue(2) == 0
                    && kiln.isEmpty(), "Recovery lost fluid: " + kiln.menuValue(1));
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 600)
    public static void kilnFeedsForge(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 4, 12));
        var kilnState = Pyrion.CORE.get().defaultBlockState().setValue(KilnBlock.CELL, KilnBlock.CORE)
                .setValue(KilnBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, kilnState);
        kilnState.getBlock().setPlacedBy(level, root, kilnState, null, ItemStack.EMPTY);
        var kiln = (Kiln) level.getBlockEntity(root);
        var target = root.east(Pyrion.withCreate() ? 6 : 4);
        var state = Pyrion.FORGING_TABLE.get().defaultBlockState().setValue(WorkshopFrame.FACING, Direction.EAST);
        level.setBlockAndUpdate(target, state);
        state.getBlock().setPlacedBy(level, target, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(target);
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get(), 2));
        kiln.setItem(1, new ItemStack(net.minecraft.world.item.Items.COAL));
        test.runAfterDelay(15, () -> {
            test.assertTrue(kiln.menuValue(0) == 0 && !kiln.getItem(1).isEmpty(), "Disconnected kiln burned fuel");
            if (Pyrion.withCreate()) CreateSteelLine.pumpLine(level, root.east(3), Direction.WEST);
            else level.setBlockAndUpdate(root.east(2), Pyrion.PIPE.get().defaultBlockState());
        });
        if (Pyrion.withCreate()) {
            test.runAfterDelay(55, () -> {
                test.assertTrue(kiln.menuValue(0) == 0 && !kiln.getItem(1).isEmpty(), "Reverse pressure started kiln");
                level.removeBlock(root.east(3), false);
                CreateSteelLine.pumpLine(level, root.east(3), Direction.EAST);
            });
            test.runAfterDelay(95, () -> {
                test.assertTrue(kiln.menuValue(0) > 0, "Pump did not start kiln");
                level.removeBlock(root.east(2), false);
                int paused = kiln.menuValue(0);
                test.runAfterDelay(35, () -> {
                    test.assertTrue(kiln.menuValue(0) == paused && kiln.getItem(0).getCount() == 2, "Lost batch on disconnect");
                    level.setBlockAndUpdate(root.east(2), CreateSteelLine.straightPipe());
                });
            });
        }
        test.runAfterDelay(510, () -> {
            if (Pyrion.withCreate()) {
                test.assertTrue(level.getBlockState(root.east(2)) == CreateSteelLine.straightPipe()
                        && level.getBlockState(root.east(4)) == CreateSteelLine.straightPipe(), "Unintended branch in pump line");
            }
            test.assertTrue(table.data.get(0) == 500 && kiln.menuValue(2) == 0 && kiln.isEmpty(),
                    "Two batches failed: table=" + table.data.get(0) + " buffer=" + kiln.menuValue(2) + " status=" + kiln.menuValue(1));
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 1500)
    public static void poweredSteelLine(GameTestHelper test) {
        if (net.neoforged.fml.ModList.get().isLoaded("create")) {
            CreateSteelLine.run(test);
            return;
        }
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(6, 2, 6));
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnace) level.getBlockEntity(root);
        furnace.inventory.setItem(SteelFurnace.OUTPUT, new ItemStack(SteelGear.INGOT.get(), 2));
        var tray = level.getCapability(Capabilities.ItemHandler.BLOCK, root, Direction.DOWN);
        test.assertTrue(furnace.trayLayers() == 2, "Two steel ingots should both be visible");
        test.assertTrue(tray != null && tray.extractItem(2, 1, false).getCount() == 1 && furnace.trayLayers() == 1, "Tray cleared too early");
        var client = new SteelFurnace(root, state);
        client.handleUpdateTag(furnace.getUpdateTag(level.registryAccess()), level.registryAccess());
        test.assertTrue(client.trayLayers() == 1, "Expected one visible ingot after extraction");
        tray.extractItem(2, 1, false);
        client.handleUpdateTag(furnace.getUpdateTag(level.registryAccess()), level.registryAccess());
        test.assertTrue(!client.hasFinishedIngot(), "Tray still occupied after collection");
        furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
        client.handleUpdateTag(furnace.getUpdateTag(level.registryAccess()), level.registryAccess());
        test.assertTrue(client.hasIron(), "Idle furnace lost iron sample");
        furnace.inventory.removeItem(SteelFurnace.IRON, 1);
        client.handleUpdateTag(furnace.getUpdateTag(level.registryAccess()), level.registryAccess());
        test.assertTrue(!client.hasIron(), "Empty furnace showed iron");
        test.succeed();
    }
}
