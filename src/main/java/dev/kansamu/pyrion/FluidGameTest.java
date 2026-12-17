package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class FluidGameTest {
    @GameTest(template = "root_walk_test")
    public static void loopAroundFullTank(GameTestHelper test) {
        var center = new BlockPos(6, 3, 6);
        test.setBlock(center, Pyrion.TANK.get());
        var storage = ((Tank) test.getBlockEntity(center)).port();
        int initial = storage.getTankCapacity(0) - 50;
        storage.fill(new FluidStack(Pyrion.SOURCE.get(), initial), FluidAction.EXECUTE);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) test.setBlock(center.offset(x, 0, z), Pyrion.PIPE.get());
            }
        }
        var entry = center.north();
        var pipe = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(entry), Direction.NORTH);
        var batch = new FluidStack(Pyrion.SOURCE.get(), 250);
        test.assertTrue(pipe != null && pipe.fill(batch, FluidAction.SIMULATE) == 50
                && storage.getFluidInTank(0).getAmount() == initial, "Loop counted multiple faces of one tank");
        test.assertTrue(pipe.fill(batch, FluidAction.EXECUTE) == 50 && pipe.fill(batch, FluidAction.EXECUTE) == 0,
                "Full tank accepted excess fluid");
        test.assertTrue(pipe.drain(250, FluidAction.SIMULATE).getAmount() == 250
                && pipe.drain(250, FluidAction.EXECUTE).getAmount() == 250, "Drain failed in loop");
        test.setBlock(entry, Blocks.AIR);
        test.assertTrue(pipe.fill(batch, FluidAction.EXECUTE) == 0 && pipe.drain(250, FluidAction.EXECUTE).isEmpty()
                && storage.getFluidInTank(0).getAmount() == initial - 200, "Removed pipe moved fluid");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void pipeRechecksBranchOrder(GameTestHelper test) {
        var entry = new BlockPos(5, 3, 5);
        test.setBlock(entry.west(2), Pyrion.TANK.get());
        test.setBlock(entry.east(3), Pyrion.TANK.get());
        var near = ((Tank) test.getBlockEntity(entry.west(2))).port();
        var far = ((Tank) test.getBlockEntity(entry.east(3))).port();
        for (int x = -1; x <= 2; x++) test.setBlock(entry.offset(x, 0, 0), Pyrion.PIPE.get());
        var pipe = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(entry), Direction.NORTH);
        var batch = new FluidStack(Pyrion.SOURCE.get(), 250);
        test.assertTrue(pipe != null && pipe.fill(batch, FluidAction.EXECUTE) == 250
                && near.getFluidInTank(0).getAmount() == 250 && far.getFluidInTank(0).isEmpty(), "Nearest tank should fill first");
        test.setBlock(entry.west(), Blocks.AIR);
        test.assertTrue(pipe.drain(250, FluidAction.EXECUTE).isEmpty()
                && pipe.fill(batch, FluidAction.EXECUTE) == 250 && far.getFluidInTank(0).getAmount() == 250,
                "Cut branch must leave the other tank reachable");
        test.setBlock(entry.west(), Pyrion.PIPE.get());
        test.assertTrue(pipe.drain(250, FluidAction.EXECUTE).getAmount() == 250
                && near.getFluidInTank(0).isEmpty() && far.getFluidInTank(0).getAmount() == 250,
                "Reconnected branch should drain first in the same tick");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void largeTankMenu(GameTestHelper test) {
        var base = new BlockPos(2, 2, 2);
        for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            test.setBlock(base.offset(x, y, z), Pyrion.TANK.get());
        }
        var top = (Tank) test.getBlockEntity(base.above(2));
        var bottom = (Tank) test.getBlockEntity(base);
        var menu = new TankMenu(1, bottom);
        test.assertTrue(menu.capacity() == 216000 && menu.amount() == 0, "Empty group capacity");
        top.port().fill(new FluidStack(Pyrion.SOURCE.get(), 216000), FluidAction.EXECUTE);
        menu.broadcastChanges();
        test.assertTrue(menu.amount() == 216000, "Full tank reading");
        top.port().drain(1, FluidAction.EXECUTE);
        menu.broadcastChanges();
        test.assertTrue(menu.amount() == 215999, "Preserve sub-bucket amounts");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void splitTankPreservesDroppedShare(GameTestHelper test) {
        var base = new BlockPos(2, 2, 2);
        var corner = base.offset(1, 0, 1);
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            test.setBlock(base.offset(x, 0, z), Pyrion.TANK.get());
        }
        var level = test.getLevel();
        var origin = (Tank) test.getBlockEntity(base);
        origin.port().fill(new FluidStack(Pyrion.SOURCE.get(), 4001), FluidAction.EXECUTE);
        var part = (Tank) test.getBlockEntity(corner);
        var drops = net.minecraft.world.level.block.Block.getDrops(part.getBlockState(), level, part.getBlockPos(), part);
        test.assertTrue(drops.size() == 1, "Expected one tank item");
        test.setBlock(corner, Blocks.AIR);
        test.assertTrue(origin.port().getTankCapacity(0) == Tank.UNIT && origin.stored().getAmount() == 1001,
                "Split must invalidate the old group within the same tick");
        test.setBlock(corner, Pyrion.TANK.get());
        test.assertTrue(net.minecraft.world.item.BlockItem.updateCustomBlockEntityTag(level, null, test.absolutePos(corner), drops.getFirst()),
                "Dropped item must restore the removed cell");
        test.assertTrue(origin.port().getFluidInTank(0).getAmount() == 4001, "Reassembly must conserve the odd millibucket");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void upperInletFillsLowerLayer(GameTestHelper test) {
        BlockPos base = new BlockPos(2, 2, 2);
        for (int y = 0; y < 2; y++) {
            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) test.setBlock(base.offset(x, y, z), Pyrion.TANK.get());
            }
        }
        test.runAfterDelay(10, () -> {
            Tank lower = (Tank) test.getBlockEntity(base);
            Tank upper = (Tank) test.getBlockEntity(base.offset(1, 1, 1));
            test.assertTrue(test.getBlockState(base).getValue(TankBlock.ABOVE)
                    && test.getBlockState(base.offset(1, 1, 1)).getValue(TankBlock.BELOW), "Internal caps must be hidden");
            test.assertTrue(upper.port().getTankCapacity(0) == 8 * Tank.UNIT, "Both layers must share capacity");
            upper.port().fill(new FluidStack(Pyrion.SOURCE.get(), 16000), FluidAction.EXECUTE);
            test.assertTrue(lower.fillRatio() == .5F && upper.fillRatio() == 0, "A top inlet must fill the lowest layer first");
            test.assertTrue(lower.port().getFluidInTank(0).getAmount() == 16000, "Top and bottom must share inventory");
            upper.port().fill(new FluidStack(Pyrion.SOURCE.get(), 20000), FluidAction.EXECUTE);
            test.assertTrue(lower.fillRatio() == 1 && upper.fillRatio() == .125F, "Liquid must rise above a full bottom layer");
            test.assertTrue(lower.port().drain(20000, FluidAction.EXECUTE).getAmount() == 20000 && upper.fillRatio() == 0,
                    "Draining at the bottom must lower the same liquid surface");
            test.succeed();
        });
    }

    private static SteelFurnace placeFurnace(GameTestHelper test, BlockPos root, Direction front) {
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE)
                .setValue(SteelFurnaceBlock.FACING, front);
        test.setBlock(root, state);
        block.setPlacedBy(test.getLevel(), test.absolutePos(root), state, null, ItemStack.EMPTY);
        return (SteelFurnace) test.getBlockEntity(root);
    }

    @GameTest(template = "root_walk_test")
    public static void parallelFurnaceFeed(GameTestHelper test) {
        var center = new BlockPos(6, 3, 6);
        var left = placeFurnace(test, center.west(2).north(), Direction.NORTH);
        var right = placeFurnace(test, center.east(2).south(), Direction.SOUTH);
        test.setBlock(center.south(), Pyrion.TANK.get());
        test.setBlock(center, Pyrion.PIPE.get());
        var overflow = ((Tank) test.getBlockEntity(center.south())).port();
        var packet = new FluidStack(Pyrion.SOURCE.get(), 25);
        for (int i = 1; i <= 10; i++) {
            var pipe = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(center), Direction.NORTH);
            for (int j = 0; j < 3; j++) {
                test.assertTrue(pipe != null && pipe.fill(packet, FluidAction.SIMULATE) == 25, "Simulation rejected packet");
            }
            test.assertTrue(left.data.get(1) + right.data.get(1) == (i - 1) * 25, "Simulation moved liquid");
            test.assertTrue(pipe.fill(packet, FluidAction.EXECUTE) == 25 && packet.getAmount() == 25, "Lost packet");
            if (i == 5) test.assertTrue(Math.max(left.data.get(1), right.data.get(1)) == SteelFurnace.FLUID_COST,
                    "A single recipe worth of liquid must start one furnace");
        }
        test.assertTrue(left.data.get(1) == SteelFurnace.FLUID_COST && right.data.get(1) == SteelFurnace.FLUID_COST && overflow.getFluidInTank(0).isEmpty(),
                "Uneven supply: " + left.data.get(1) + "/" + right.data.get(1));
        var inlet = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(center), Direction.NORTH);
        var rest = new FluidStack(Pyrion.SOURCE.get(), SteelFurnace.CAPACITY - SteelFurnace.FLUID_COST);
        for (int i = 0; i < 2; i++) {
            test.assertTrue(inlet.fill(rest, FluidAction.EXECUTE) == rest.getAmount(), "Failed to top up both furnaces");
        }
        test.assertTrue(overflow.getFluidInTank(0).isEmpty() && inlet.fill(packet, FluidAction.EXECUTE) == 25
                && overflow.getFluidInTank(0).getAmount() == 25, "Overflow only after both machines are full");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 300)
    public static void slowFeedAlternatesAfterSmelting(GameTestHelper test) {
        verifyAlternatingSmelts(test, SupplyLayout.PUSH);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 300)
    public static void slowTankFeedThroughPipe(GameTestHelper test) {
        verifyAlternatingSmelts(test, SupplyLayout.PIPE);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 300)
    public static void slowTankFeedDirect(GameTestHelper test) {
        verifyAlternatingSmelts(test, SupplyLayout.DIRECT);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 300)
    public static void mixedTankFeed(GameTestHelper test) {
        verifyAlternatingSmelts(test, SupplyLayout.MIXED);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 300)
    public static void mixedTankFeedPipeFirst(GameTestHelper test) {
        verifyAlternatingSmelts(test, SupplyLayout.PIPE_FIRST);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 160)
    public static void mixedFullTankStartsBothFurnaces(GameTestHelper test) {
        var center = new BlockPos(6, 3, 6);
        var west = center.west(2).north();
        var east = center.east(3).south();
        var left = placeFurnace(test, west, Direction.NORTH);
        var right = placeFurnace(test, east, Direction.SOUTH);
        test.setBlock(center.east(), Pyrion.PIPE.get());
        test.setBlock(center, Pyrion.TANK.get());
        var tank = ((Tank) test.getBlockEntity(center)).port();
        for (var furnace : java.util.List.of(left, right)) {
            furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT));
            furnace.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL));
        }
        // The piped furnace already has a partial charge, so the first requester may yield to it.
        right.inlet().fill(new FluidStack(Pyrion.SOURCE.get(), 75), FluidAction.EXECUTE);
        tank.fill(new FluidStack(Pyrion.SOURCE.get(), 2 * SteelFurnace.FLUID_COST), FluidAction.EXECUTE);
        var level = test.getLevel();
        DriveGameTest.holdCrank(test, test.absolutePos(west.west(2)));
        DriveGameTest.holdCrank(test, test.absolutePos(east.east(2)));
        test.runAfterDelay(14, () -> {
            test.assertTrue(left.data.get(1) == SteelFurnace.FLUID_COST && right.data.get(1) == SteelFurnace.FLUID_COST && tank.getFluidInTank(0).getAmount() == 75,
                    "Mixed first pull left=" + left.data.get(1) + " right=" + right.data.get(1)
                            + " tank=" + tank.getFluidInTank(0).getAmount());
            test.assertTrue(left.data.get(0) > 0 && right.data.get(0) > 0,
                    "A ready furnace waited another polling cycle");
        });
        test.runAfterDelay(132, () -> {
            for (var furnace : java.util.List.of(left, right)) {
                var result = furnace.inventory.getItem(SteelFurnace.OUTPUT);
                test.assertTrue(result.is(SteelGear.INGOT.get()) && result.getCount() == 1 && furnace.data.get(1) == 0,
                        "Parallel smelt did not settle exactly once");
            }
            test.assertTrue(tank.getFluidInTank(0).getAmount() == 75, "Remainder lost after parallel smelt");
            test.succeed();
        });
    }

    private enum SupplyLayout { PUSH, DIRECT, PIPE, MIXED, PIPE_FIRST }

    private static void verifyAlternatingSmelts(GameTestHelper test, SupplyLayout layout) {
        boolean pull = layout != SupplyLayout.PUSH;
        boolean mixed = layout == SupplyLayout.MIXED || layout == SupplyLayout.PIPE_FIRST;
        boolean direct = layout == SupplyLayout.DIRECT || mixed;
        var center = new BlockPos(6, 3, 6);
        var west = center.west(2).north();
        var east = center.east(mixed ? 3 : 2).south();
        SteelFurnace left, right;
        if (layout == SupplyLayout.PIPE_FIRST) {
            right = placeFurnace(test, east, Direction.SOUTH);
            left = placeFurnace(test, west, Direction.NORTH);
        } else {
            left = placeFurnace(test, west, Direction.NORTH);
            right = placeFurnace(test, east, Direction.SOUTH);
        }
        if (mixed) test.setBlock(center.east(), Pyrion.PIPE.get());
        if (!direct) test.setBlock(center, Pyrion.PIPE.get());
        var source = direct ? center : center.south();
        if (pull) test.setBlock(source, Pyrion.TANK.get());
        for (var furnace : java.util.List.of(left, right)) {
            furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, 2));
            furnace.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL, 2));
        }
        var level = test.getLevel();
        Runnable turn = () -> {
            DriveGameTest.holdCrank(test, test.absolutePos(west.west(2)));
            DriveGameTest.holdCrank(test, test.absolutePos(east.east(2)));
        };
        Runnable feed = () -> {
            var pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(pull ? source : center), Direction.UP);
            var dose = new FluidStack(Pyrion.SOURCE.get(), SteelFurnace.FLUID_COST);
            test.assertTrue(pipe != null && pipe.fill(dose, FluidAction.EXECUTE) == dose.getAmount(), "Dose lost");
        };
        turn.run();
        feed.run();
        test.runAfterDelay(130, () -> {
            test.assertTrue(left.data.get(1) + right.data.get(1) == 0, "First smelt did not complete");
            for (var furnace : java.util.List.of(left, right)) {
                var tag = furnace.saveWithoutMetadata(level.registryAccess());
                var restored = new SteelFurnace(furnace.getBlockPos(), furnace.getBlockState());
                restored.loadWithComponents(tag, level.registryAccess());
                test.assertTrue(!restored.needsSupplyBefore(furnace) && !furnace.needsSupplyBefore(restored),
                        "Reload changed parallel furnace priority");
            }
            turn.run();
            feed.run();
        });
        test.runAfterDelay(260, () -> {
            if (pull) {
                var tank = (Tank) test.getBlockEntity(source);
                test.assertTrue(tank.port().getFluidInTank(0).isEmpty(), "Tank did not supply two batches");
            }
            for (var furnace : java.util.List.of(left, right)) {
                var output = furnace.inventory.getItem(SteelFurnace.OUTPUT);
                test.assertTrue(output.is(SteelGear.INGOT.get()) && output.getCount() == 1 && furnace.data.get(1) == 0,
                        "Slow feed output: " + left.inventory.getItem(SteelFurnace.OUTPUT).getCount() + "/" + right.inventory.getItem(SteelFurnace.OUTPUT).getCount());
            }
            if (mixed) {
                test.setBlock(center.east(), Blocks.AIR);
                feed.run();
                test.runAfterDelay(15, () -> {
                    test.assertTrue(left.data.get(1) == SteelFurnace.FLUID_COST && right.data.get(1) == 0,
                            "Disconnected branch drew from shared tank");
                    test.succeed();
                });
                return;
            }
            if (pull) {
                test.succeed();
                return;
            }
            test.setBlock(west, Blocks.AIR);
            feed.run();
            test.assertTrue(right.data.get(1) == SteelFurnace.FLUID_COST, "Removed furnace still receiving liquid");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 75)
    public static void idleBranchYieldsSharedFuel(GameTestHelper test) {
        var middle = new BlockPos(6, 3, 6);
        var idle = placeFurnace(test, middle.west(2).north(), Direction.NORTH);
        var active = placeFurnace(test, middle.east(2).south(), Direction.SOUTH);
        test.setBlock(middle, Pyrion.PIPE.get());
        test.setBlock(middle.south(), Pyrion.TANK.get());
        var tank = ((Tank) test.getBlockEntity(middle.south())).port();
        idle.inlet().fill(new FluidStack(Pyrion.SOURCE.get(), 100), FluidAction.EXECUTE);
        active.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT));
        active.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL));
        var packet = new FluidStack(Pyrion.SOURCE.get(), 65);
        tank.fill(packet, FluidAction.EXECUTE);
        test.runAfterDelay(15, () -> {
            test.assertTrue(active.data.get(1) == 65 && idle.data.get(1) == 100, "Missing recipe took a dose");
            idle.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT));
            idle.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL));
            idle.inventory.setItem(SteelFurnace.OUTPUT, new ItemStack(SteelGear.INGOT.get(), 64));
            tank.fill(packet, FluidAction.EXECUTE);
        });
        test.runAfterDelay(30, () -> {
            test.assertTrue(active.data.get(1) == 125 && idle.data.get(1) == 100, "Blocked output took a dose");
            idle.inventory.removeItemNoUpdate(SteelFurnace.OUTPUT);
            tank.fill(packet, FluidAction.EXECUTE);
        });
        test.runAfterDelay(45, () -> {
            test.assertTrue(active.data.get(1) == 125 && idle.data.get(1) == 125
                    && tank.getFluidInTank(0).getAmount() == 45, "Restart must only draw the missing amount");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test")
    public static void partialMachineBeforeTank(GameTestHelper test) {
        var pos = new BlockPos(4, 2, 4);
        var furnace = placeFurnace(test, pos.east(2).south(), Direction.SOUTH);
        test.setBlock(pos.west(), Pyrion.TANK.get());
        test.setBlock(pos, Pyrion.PIPE.get());
        var tank = (Tank) test.getBlockEntity(pos.west());
        furnace.inlet().fill(new FluidStack(Pyrion.SOURCE.get(), SteelFurnace.CAPACITY - 50), FluidAction.EXECUTE);
        var pipe = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(pos), Direction.NORTH);
        var offer = new FluidStack(Pyrion.SOURCE.get(), 250);
        test.assertTrue(pipe != null && pipe.fill(offer, FluidAction.SIMULATE) == 50, "Simulation must prioritize machine");
        test.assertTrue(pipe.fill(offer, FluidAction.EXECUTE) == 50 && tank.port().getFluidInTank(0).isEmpty(), "Storage took priority");
        offer.setAmount(200);
        test.assertTrue(pipe.fill(offer, FluidAction.EXECUTE) == 200 && tank.port().getFluidInTank(0).getAmount() == 200,
                "Only remainder should reach storage");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 160)
    public static void kilnDirectConnection(GameTestHelper test) {
        var root = new BlockPos(6, 2, 6);
        var block = Pyrion.CORE.get();
        var state = block.defaultBlockState().setValue(KilnBlock.FACING, Direction.NORTH);
        test.setBlock(root, state);
        block.setPlacedBy(test.getLevel(), test.absolutePos(root), state, null, ItemStack.EMPTY);
        var kiln = (Kiln) test.getBlockEntity(root);
        var east = root.east(3).south();
        var west = root.west(3).north();
        var first = placeFurnace(test, east, Direction.SOUTH);
        var second = placeFurnace(test, west, Direction.NORTH);
        first.inlet().fill(new FluidStack(Pyrion.SOURCE.get(), SteelFurnace.CAPACITY), FluidAction.EXECUTE);
        test.setBlock(root.south(2), Pyrion.TANK.get());
        var other = (Tank) test.getBlockEntity(root.south(2));
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get()));
        kiln.setItem(1, new ItemStack(Items.COAL));
        test.runAfterDelay(10, () -> {
            test.assertTrue(kiln.directSide() == Direction.EAST && kiln.menuValue(0) == 0 && kiln.getItem(1).is(Items.COAL)
                    && kiln.getItem(0).is(Pyrion.CRYSTAL.get()), "A full direct receiver must pause the kiln");
            test.setBlock(east, Blocks.AIR);
            test.assertTrue(kiln.directSide() == Direction.WEST, "The next facing inlet must take precedence over a tank");
        });
        test.runAfterDelay(125, () -> {
            test.assertTrue(second.data.get(1) == 250 && other.port().getFluidInTank(0).isEmpty()
                    && kiln.isEmpty() && kiln.menuValue(2) == 0, "A direct batch must reach exactly one receiver");
            test.setBlock(west, Blocks.AIR);
            placeFurnace(test, west.south(), Direction.NORTH);
            test.assertTrue(kiln.directSide() == null, "Touching an unmarked wall must not join the furnaces");
            test.setBlock(root.south(2), Blocks.AIR);
            placeFurnace(test, root.south(3).west(), Direction.WEST);
            test.assertTrue(kiln.directSide() == Direction.SOUTH, "Facing inlet missed the rear outlet");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 340)
    public static void kilnFeedsSteelThroughPipe(GameTestHelper test) {
        BlockPos kilnPos = new BlockPos(5, 2, 3);
        BlockPos port = kilnPos.south(2);
        BlockPos elbow = port.south();
        BlockPos steelPos = elbow.east(2).south();
        BlockPos storage = elbow.west();
        var block = Pyrion.CORE.get();
        var state = block.defaultBlockState().setValue(KilnBlock.FACING, Direction.NORTH);
        test.setBlock(kilnPos, state);
        block.setPlacedBy(test.getLevel(), test.absolutePos(kilnPos), state, null, ItemStack.EMPTY);
        SteelFurnace steel = placeFurnace(test, steelPos, Direction.SOUTH);
        test.setBlock(port, Pyrion.PIPE.get());
        test.setBlock(elbow, Pyrion.PIPE.get());
        test.setBlock(storage.west(), Pyrion.TANK.get());
        test.setBlock(storage, Pyrion.PIPE.get());
        Kiln kiln = (Kiln) test.getBlockEntity(kilnPos);
        test.runAfterDelay(140, () -> DriveGameTest.holdCrank(test, test.absolutePos(steelPos).east(2)));
        Tank tank = (Tank) test.getBlockEntity(storage.west());
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get()));
        kiln.setItem(1, new ItemStack(Items.COAL));
        steel.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, 2));
        steel.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL, 2));
        test.runAfterDelay(5, () -> {
            var joint = test.getBlockState(elbow);
            test.assertTrue(joint.getValue(BlockStateProperties.NORTH) && joint.getValue(BlockStateProperties.EAST)
                    && joint.getValue(BlockStateProperties.WEST), "Pipe model must show its three connections: " + joint);
        });
        test.runAfterDelay(50, () -> test.setBlock(elbow, Blocks.AIR));
        test.runAfterDelay(80, () -> {
            test.assertTrue(kiln.menuValue(0) > 0 && kiln.menuValue(0) < 60 && steel.data.get(1) == 0,
                    "A disconnected route must preserve progress and deliver no fluid");
            test.setBlock(elbow, Pyrion.PIPE.get());
        });
        test.runAfterDelay(265, () -> {
            test.assertTrue(steel.inventory.getItem(SteelFurnace.OUTPUT).getCount() == 1 && steel.data.get(1) == 125, "One crystal leaves a second dose");
            tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 255), FluidAction.EXECUTE);
        });
        test.runAfterDelay(290, () -> {
            test.assertTrue(tank.port().getFluidInTank(0).getAmount() == 255 && steel.data.get(1) == 125, "Stored dose must be used before drawing through pipes");
            var handler = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(elbow), Direction.UP);
            test.assertTrue(handler != null && handler.getFluidInTank(0).isEmpty(), "Pipe must not store fluid");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void settleAfterAddingBase(GameTestHelper test) {
        var base = new BlockPos(2, 2, 2);
        var corner = base.offset(1, 1, 1);
        test.setBlock(corner, Pyrion.TANK.get());
        var upper = (Tank) test.getBlockEntity(corner);
        var oldPort = upper.port();
        oldPort.fill(new FluidStack(Pyrion.SOURCE.get(), 7003), FluidAction.EXECUTE);
        for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            var cell = base.offset(x, y, z);
            if (!cell.equals(corner)) test.setBlock(cell, Pyrion.TANK.get());
        }
        var lower = (Tank) test.getBlockEntity(base);
        test.assertTrue(oldPort.drain(27, FluidAction.SIMULATE).getAmount() == 27
                && upper.stored().getAmount() == 7003, "A simulated drain changed cell storage");
        test.runAfterDelay(10, () -> {
            test.assertTrue(upper.fillRatio() == 0 && upper.stored().isEmpty(),
                    "Dry gauge over a wet upper cell: " + upper.stored().getAmount());
            test.assertTrue(lower.stored().getAmount() == 1751 && lower.port().getFluidInTank(0).getAmount() == 7003,
                    "Settlement lost the uneven share");
            var drops = net.minecraft.world.level.block.Block.getDrops(upper.getBlockState(), test.getLevel(),
                    upper.getBlockPos(), upper);
            test.assertTrue(drops.size() == 1 && !drops.getFirst().has(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA),
                    "Removing the dry upper cell took liquid from the base");
            test.setBlock(corner, Blocks.AIR);
            test.assertTrue(oldPort.drain(7003, FluidAction.EXECUTE).isEmpty()
                    && lower.port().getFluidInTank(0).getAmount() == 7003, "Detached tank port moved liquid");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void mineUpperTankImmediately(GameTestHelper test) {
        var base = new BlockPos(2, 2, 2);
        var level = test.getLevel();
        var pos = test.absolutePos(base.above());
        test.setBlock(base.above(), Pyrion.TANK.get());
        var top = (Tank) level.getBlockEntity(pos);
        top.port().fill(new FluidStack(Pyrion.SOURCE.get(), 7003), FluidAction.EXECUTE);
        test.setBlock(base, Pyrion.TANK.get());
        var bottom = (Tank) test.getBlockEntity(base);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        var held = player.getMainHandItem();
        try {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            test.assertTrue(player.gameMode.destroyBlock(pos), "Survival harvest failed");
        } finally {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        }
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(.5), item -> item.getItem().is(Pyrion.TANK.get().asItem()));
        test.assertTrue(bottom.stored().getAmount() == 7003 && drops.size() == 1
                && !drops.getFirst().getItem().has(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA),
                "Same tick harvest left " + bottom.stored().getAmount() + " mB in base, drops=" + drops.size());
        test.succeed();
    }
}
