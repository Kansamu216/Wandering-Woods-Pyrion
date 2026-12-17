package dev.kansamu.pyrion;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Loaded only by the optional Create GameTest. Both arms run via their normal server tick. */
final class CreateSteelLine {
    private static BlockState create(String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", path)).defaultBlockState();
    }

    private static void motor(ServerLevel level, BlockPos pos, Direction facing) {
        level.setBlockAndUpdate(pos, create("creative_motor").setValue(BlockStateProperties.FACING, facing));
    }

    static void connect(ServerLevel level, BlockPos root) {
        level.setBlockAndUpdate(root.west(2), create("shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        motor(level, root.west(3), Direction.EAST);
    }

    static void wheel(GameTestHelper test) {
        var level = test.getLevel();
        var hub = test.absolutePos(new BlockPos(7, 4, 8));
        var root = hub.east(3);
        var forge = Pyrion.FORGING_TABLE.get();
        var state = forge.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        forge.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        level.setBlockAndUpdate(hub.east(), Pyrion.SHAFT.get().defaultBlockState());
        level.setBlockAndUpdate(hub, Pyrion.WHEEL.get().defaultBlockState());
        level.setBlockAndUpdate(hub.west(), create("shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        // Keep a source above the rim. A lone falling block can disappear on the same tick as a drive scan.
        var channel = hub.south();
        // A source above an open drop also spreads sideways. Contain it clear of the wheel sweep
        // so no neighbouring stream can refill the channel when the inlet is closed.
        var inlet = channel.above(2);
        for (var side : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(inlet.relative(side), Blocks.GLASS.defaultBlockState());
        }
        level.setBlockAndUpdate(inlet, Blocks.WATER.defaultBlockState());
        var water = Blocks.WATER.defaultBlockState().setValue(BlockStateProperties.LEVEL, 8);
        for (int y = 1; y >= -1; y--) level.setBlockAndUpdate(channel.above(y), water);
        for (int tick : new int[]{11, 16}) test.runAfterDelay(tick, () -> {
            var shaft = (KineticBlockEntity) level.getBlockEntity(hub.west());
            var wheel = (CreateWheel.Source) level.getBlockEntity(hub);
            var line = MechanicalDrive.scan(level, hub);
            test.assertTrue(level.getBlockState(channel).equals(water) && line.running() && Math.abs(line.rpm()) == 32,
                    "Water supply at tick " + tick + " was " + level.getBlockState(channel) + ", drive=" + line);
            test.assertTrue(shaft.hasNetwork() && Math.abs(shaft.getSpeed()) == 32,
                    "Wheel did not drive Create at tick " + tick + ": generator=" + wheel.getGeneratedSpeed()
                            + ", shaft=" + shaft.getSpeed() + ", network=" + shaft.hasNetwork() + ", drive=" + line);
            var network = shaft.getOrCreateNetwork();
            test.assertTrue(network.getActualCapacityOf(wheel) == 512 && network.getActualStressOf(wheel) == 128,
                    "Wheel must reserve the workshop load on the same Create network");
        });
        test.runAfterDelay(20, () -> {
            // Level.removeBlock restores the fluid at the position. Drain the source first, then the falling column.
            level.setBlockAndUpdate(inlet, Blocks.GLASS.defaultBlockState());
            for (int y = 1; y >= -1; y--) {
                level.setBlockAndUpdate(channel.above(y), Blocks.AIR.defaultBlockState());
            }
        });
        test.runAfterDelay(36, () -> {
            var shaft = (KineticBlockEntity) level.getBlockEntity(hub.west());
            for (int y = 2; y >= -1; y--) {
                test.assertTrue(level.getFluidState(channel.above(y)).isEmpty(), "Water left in test channel at offset " + y);
            }
            var line = MechanicalDrive.scan(level, hub);
            test.assertTrue(line.supply() == 0 && !line.running(), "Dry workshop line: " + line);
            test.assertTrue(shaft.getSpeed() == 0, "Create shaft still turning at " + shaft.getSpeed() + " RPM");
            test.succeed();
        });
    }

    static void verifyLoad(GameTestHelper test, BlockPos root, int load) {
        var port = (KineticBlockEntity) test.getLevel().getBlockEntity(root.west());
        test.assertTrue(port != null && port.getSpeed() != 0 && port.hasNetwork(), "Create input did not join the shaft network");
        var network = port.getOrCreateNetwork();
        test.assertTrue(network.members.containsKey(port) && network.getActualStressOf(port) == Math.abs(port.getSpeed()) * load,
                "Unexpected stress " + network.getActualStressOf(port));
    }

    private static void belt(ServerLevel level, BlockPos start) {
        var end = start.south(4);
        var shaft = create("shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        level.setBlockAndUpdate(start, shaft);
        level.setBlockAndUpdate(end, shaft);
        BeltConnectorItem.createBelts(level, start, end);
        level.setBlockAndUpdate(end.south(), Blocks.STONE.defaultBlockState());
        motor(level, start.west(), Direction.EAST);
    }

    private static void arm(GameTestHelper test, BlockPos pos, BlockPos from, BlockPos to) {
        var level = test.getLevel();
        level.setBlockAndUpdate(pos, create("mechanical_arm"));
        var arm = (ArmBlockEntity) level.getBlockEntity(pos);
        var points = new ListTag();
        for (BlockPos target : java.util.List.of(from, to)) {
            var point = ArmInteractionPoint.create(level, target, level.getBlockState(target));
            var role = target.equals(from) ? ArmInteractionPoint.Mode.TAKE : ArmInteractionPoint.Mode.DEPOSIT;
            test.assertTrue(point != null && target.closerThan(pos, ArmBlockEntity.getRange()), "Invalid arm target " + target);
            if (point.getMode() != role) point.cycleMode();
            test.assertTrue(point.getMode() == role, "Invalid transfer direction");
            points.add(point.serialize(pos));
        }
        var tag = arm.saveWithoutMetadata(level.registryAccess());
        tag.put("InteractionPoints", points);
        arm.loadWithComponents(tag, level.registryAccess());
        level.setBlockAndUpdate(pos.north(), create("cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        motor(level, pos.north().below(), Direction.UP);
    }

    /** Only raw ore and coal enter the line. Observe intermediate stacks without extracting them. */
    static void washAndMelt(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(10, 4, 12));
        var block = Pyrion.CORE.get();
        var state = block.defaultBlockState().setValue(KilnBlock.FACING, Direction.NORTH)
                .setValue(KilnBlock.CELL, KilnBlock.CORE);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        level.setBlockAndUpdate(root.west(2), Pyrion.TANK.get().defaultBlockState());
        var kiln = (Kiln) level.getBlockEntity(root);
        var tank = (Tank) level.getBlockEntity(root.west(2));
        var depot = root.offset(4, 1, -1);
        var gap = depot.above(2);
        var fan = depot.west(2);
        level.setBlockAndUpdate(depot, create("depot"));
        level.setBlockAndUpdate(depot.above(), create("chute"));
        level.setBlockAndUpdate(fan, create("encased_fan").setValue(BlockStateProperties.FACING, Direction.EAST));
        var water = fan.east();
        for (var pos : java.util.List.of(water.below(), water.north(), water.south())) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(water, Blocks.IRON_BARS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        motor(level, fan.west(), Direction.EAST);
        var wheel = create("crushing_wheel").setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        for (var side : new Direction[] {Direction.WEST, Direction.EAST}) {
            var pos = gap.relative(side);
            level.setBlockAndUpdate(pos, wheel);
            motor(level, pos.north(), Direction.SOUTH);
            ((CreativeMotorBlockEntity) level.getBlockEntity(pos.north())).generatedSpeed.setValue(side.getStepX() * 64);
        }
        kiln.setItem(1, new ItemStack(Items.COAL));
        test.runAfterDelay(5, () -> arm(test, root.offset(2, 1, -3), depot, root.above(2)));
        test.runAfterDelay(16, () -> {
            var inlet = level.getCapability(Capabilities.ItemHandler.BLOCK, gap, Direction.UP);
            test.assertTrue(inlet != null && inlet.insertItem(0, new ItemStack(Pyrion.RAW.get(), 4), false).isEmpty(),
                    "Crusher rejected ore: " + level.getBlockState(gap));
            var tray = level.getCapability(Capabilities.ItemHandler.BLOCK, depot, Direction.UP);
            test.assertTrue(tray != null, "Missing washing depot");
            var batch = new Object() {
                boolean sawCrushed;
                int washed;

                void observe() {
                    var stack = tray.getStackInSlot(0);
                    if (stack.is(Pyrion.CRUSHED.get()) && stack.getCount() == 4) sawCrushed = true;
                    if (washed == 0 && stack.is(Pyrion.CRYSTAL.get())) {
                        test.assertTrue(sawCrushed, "Depot skipped the crushed ore stage");
                        for (int slot = 0; slot < tray.getSlots(); slot++) {
                            var output = tray.getStackInSlot(slot);
                            if (output.is(Pyrion.CRYSTAL.get())) washed += output.getCount();
                        }
                        test.assertTrue(washed >= 4 && washed <= 8, "Unexpected wash yield " + washed);
                    }
                    if (washed > 0 && tank.stored().getAmount() == washed * Kiln.BATCH) {
                        test.assertTrue(kiln.isEmpty() && stack.isEmpty(), "Ore line duplicated material");
                        com.mojang.logging.LogUtils.getLogger().info("Pyrion ore line: 4 raw -> 4 crushed -> {} crystals -> {} mB",
                                washed, tank.stored().getAmount());
                        test.succeed();
                        return;
                    }
                    if (test.getTick() > 1720) {
                        test.fail("Ore line stalled: crusher=" + level.getBlockState(gap) + " depot=" + stack
                                + " crushed=" + sawCrushed + " washed=" + washed + " kiln=" + kiln.getItem(0)
                                + " tank=" + tank.stored().getAmount());
                        return;
                    }
                    test.runAfterDelay(2, this::observe);
                }
            };
            batch.observe();
        });
    }

    /** Two press cycles with real belts, arms and pump. Only raw feed and finished plates cross the test boundary. */
    static void continuousLine(GameTestHelper test, boolean compact) {
        var level = test.getLevel();
        var blast = test.absolutePos(new BlockPos(14, 4, 12));
        var press = blast.west(compact ? 5 : 7);
        var retort = blast.east(7).south();
        var tank = blast.east(5).south();
        var oreFeed = blast.offset(4, 1, -5);
        var crystalFeed = retort.offset(4, 1, -5);
        var delivery = compact ? press.offset(-3, 0, -6) : press.offset(-4, 0, -3);
        var drop = compact ? delivery.south(3) : delivery;
        var loader = compact ? blast.offset(-2, 0, -1) : blast.offset(-3, 0, -2);
        var unloader = compact ? press.offset(-1, 0, -1) : press.offset(-2, 0, -2);
        var tableBlock = Pyrion.FORGING_TABLE.get();
        var state = tableBlock.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(press, state);
        tableBlock.setPlacedBy(level, press, state, null, ItemStack.EMPTY);
        for (var root : java.util.List.of(blast, retort)) {
            var block = root.equals(blast) ? Pyrion.STEEL_FURNACE.get() : Pyrion.CORE.get();
            var core = block.defaultBlockState().setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE)
                    .setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
            level.setBlockAndUpdate(root, core);
            block.setPlacedBy(level, root, core, null, ItemStack.EMPTY);
        }
        level.setBlockAndUpdate(tank, Pyrion.TANK.get().defaultBlockState());
        pumpLine(level, tank.west(2), Direction.WEST);
        connect(level, blast);
        connect(level, press);
        belt(level, oreFeed);
        belt(level, crystalFeed);
        belt(level, delivery);
        test.runAfterDelay(5, () -> {
            arm(test, blast.offset(2, 1, -2), oreFeed.south(4), blast.above(2));
            arm(test, retort.offset(2, 1, -2), crystalFeed.south(4), retort.above(2));
            arm(test, loader, blast, press.east().above());
            arm(test, unloader, press.above(), drop);
        });
        test.runAfterDelay(16, () -> {
            verifyLoad(test, blast, 4);
            verifyLoad(test, press, 4);
            put(test, oreFeed, new ItemStack(Items.IRON_INGOT, 4));
            put(test, crystalFeed, new ItemStack(Pyrion.CRYSTAL.get(), 2));
        });
        test.runAfterDelay(64, () -> {
            put(test, oreFeed, new ItemStack(Items.COAL, 4));
            put(test, crystalFeed, new ItemStack(Items.COAL));
        });
        var furnace = (SteelFurnace) level.getBlockEntity(blast);
        var kiln = (Kiln) level.getBlockEntity(retort);
        var table = (ForgingTable) level.getBlockEntity(press);
        var reservoir = level.getCapability(Capabilities.FluidHandler.BLOCK, tank, Direction.WEST);
        test.assertTrue(reservoir != null && reservoir.getFluidInTank(0).isEmpty(), "Expected empty tank");
        var sink = new Object() {
            int count;
            int pausedAt = -1;
            int queued;
            long disconnected;
            boolean restarted;
            boolean seenUpstream;

            void verifyPressStop() {
                if (restarted) return;
                int work = table.data.get(1);
                if (pausedAt < 0) {
                    if (work < 5 || work > 60 || WorkshopMotion.released(work, table.data.get(2))) return;
                    queued = table.inventory.getItem(0).getCount();
                    test.assertTrue(queued >= 2 && table.inventory.getItem(0).is(SteelGear.INGOT.get()), "Press started without steel");
                    level.removeBlock(press.west(2), false);
                    pausedAt = work;
                    disconnected = test.getTick();
                    return;
                }
                test.assertTrue(table.data.get(4) == 5 && work == pausedAt && table.inventory.getItem(0).getCount() >= queued
                        && table.inventory.getItem(ForgingTable.OUTPUT).isEmpty() && count == 0,
                        "Disconnected press advanced or lost feed: " + pausedAt + " -> " + work + " inventory " + table.inventory.getItems());
                if (test.getTick() - disconnected < 50) return;
                var registries = level.registryAccess();
                var snapshot = table.saveWithoutMetadata(registries);
                table.loadWithComponents(snapshot, registries);
                test.assertTrue(work == table.data.get(1) && snapshot.equals(table.saveWithoutMetadata(registries)),
                        "Paused press changed during serialization");
                connect(level, press);
                restarted = true;
            }

            void collect() {
                verifyPressStop();
                if (!seenUpstream) {
                    var upstream = level.getCapability(Capabilities.ItemHandler.BLOCK, drop, Direction.UP);
                    test.assertTrue(upstream != null, "Missing upstream belt");
                    seenUpstream = upstream.extractItem(0, 64, true).is(Pyrion.STEEL_PLATE.get());
                }
                var belt = level.getCapability(Capabilities.ItemHandler.BLOCK, delivery.south(4), Direction.UP);
                test.assertTrue(belt != null, "Missing delivery belt");
                var stack = belt.extractItem(0, 64, false);
                if (!stack.isEmpty()) {
                    test.assertTrue(stack.is(Pyrion.STEEL_PLATE.get()), "Unexpected product " + stack);
                    count += stack.getCount();
                }
                test.assertTrue(count <= 4, "Duplicated plates");
                if (test.getTick() < 2250) {
                    test.runAfterDelay(10, this::collect);
                    return;
                }
                test.assertTrue(seenUpstream, "No steel plate observed at arm drop point " + drop);
                test.assertTrue(restarted && count == 4 && kiln.isEmpty() && kiln.menuValue(2) == 0
                        && reservoir.getFluidInTank(0).isEmpty() && furnace.inventory.isEmpty()
                        && furnace.data.get(1) == 0 && table.inventory.isEmpty() && table.data.get(0) == 0,
                        "plates=" + count + " kiln=" + kiln.menuValue(1) + " tank=" + reservoir.getFluidInTank(0)
                        + " steel=" + furnace.inventory.getItems() + " fluid=" + furnace.data.get(1)
                        + " forge=" + table.inventory.getItems());
                test.succeed();
            }
        };
        test.runAfterDelay(100, sink::collect);
    }

    static void coreLine(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(12, 4, 12));
        var input = root.offset(4, 0, -5);
        var output = root.offset(-4, 0, -3);
        var frame = Pyrion.FORGING_TABLE.get();
        var state = frame.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var machine = (ForgingTable) level.getBlockEntity(root);
        var source = root.south(2);
        level.setBlockAndUpdate(source, Pyrion.TANK.get().defaultBlockState());
        var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, source, Direction.NORTH);
        test.assertTrue(tank != null && tank.fill(new FluidStack(Pyrion.SOURCE.get(), 1250), FluidAction.EXECUTE) == 1250,
                "Failed to prime core reservoir");
        connect(level, root);
        belt(level, input);
        belt(level, output);
        test.runAfterDelay(5, () -> {
            arm(test, root.offset(2, 0, -2), input.south(4), root.east());
            arm(test, root.offset(-2, 0, -2), root.above(), output);
        });
        test.runAfterDelay(16, () -> put(test, input, new ItemStack(Pyrion.RING_RESIN.get())));
        test.runAfterDelay(160, () -> put(test, input, new ItemStack(Pyrion.RING_INGOT.get(), 2)));
        test.runAfterDelay(315, () -> put(test, input, new ItemStack(Pyrion.FOCUS.get(), 2)));
        test.runAfterDelay(470, () -> put(test, input, new ItemStack(Pyrion.STEEL_PLATE.get(), 4)));
        test.runAfterDelay(2060, () -> {
            var end = level.getCapability(Capabilities.ItemHandler.BLOCK, output.south(4), Direction.UP);
            test.assertTrue(end != null, "No core belt");
            var core = end.extractItem(0, 64, false);
            test.assertTrue(core.is(Pyrion.DRIVE_CORE.get()) && core.getCount() == 1 && machine.inventory.isEmpty()
                    && machine.data.get(0) == 0 && tank.getFluidInTank(0).getAmount() == 250
                    && machine.displayInput().isEmpty() && machine.displayOutput().isEmpty(),
                    "Reverse feed result=" + core + " table=" + machine.inventory.getItems() + " tank=" + tank.getFluidInTank(0));
            test.succeed();
        });
    }

    static void forgeLine(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(12, 4, 12));
        var input = root.offset(4, 0, -5);
        var output = root.offset(-4, 0, -3);
        var table = Pyrion.FORGING_TABLE.get();
        var state = table.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        table.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var machine = (ForgingTable) level.getBlockEntity(root);
        connect(level, root);
        belt(level, input);
        belt(level, output);
        test.runAfterDelay(5, () -> {
            var feed = root.east().above();
            var entry = ArmInteractionPoint.create(level, feed, level.getBlockState(feed));
            var exit = ArmInteractionPoint.create(level, root.above(), level.getBlockState(root.above()));
            test.assertTrue(entry != null && exit != null && !exit.insert(null, new ItemStack(SteelGear.INGOT.get()), false).isEmpty(),
                    "Forge take point accepted input");
            test.assertTrue(ArmInteractionPoint.create(level, root.west(), level.getBlockState(root.west())) == null, "Shaft became an arm target");
            arm(test, root.offset(2, 0, -2), input.south(4), feed);
            arm(test, root.offset(-2, 0, -2), root, output);
        });
        test.runAfterDelay(16, () -> {
            verifyLoad(test, root, 4);
            put(test, input, new ItemStack(SteelGear.INGOT.get(), 2));
        });
        test.runAfterDelay(1150, () -> {
            var end = level.getCapability(Capabilities.ItemHandler.BLOCK, output.south(4), Direction.UP);
            test.assertTrue(end != null, "Missing plate belt");
            var plates = end.extractItem(0, 64, false);
            test.assertTrue(plates.is(Pyrion.STEEL_PLATE.get()) && plates.getCount() == 2 && machine.inventory.isEmpty()
                    && end.extractItem(0, 64, true).isEmpty(), "Expected two plates on belt, got " + plates + " table " + machine.inventory.getItems());
            test.succeed();
        });
    }

    static void switchPressRecipe(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(12, 4, 12));
        var input = root.offset(4, 0, -5);
        var output = root.offset(-4, 0, -3);
        var press = Pyrion.FORGING_TABLE.get();
        var state = press.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        press.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(root);
        var tank = ForgingGameTest.connectPressTank(test, root);
        connect(level, root);
        belt(level, input);
        belt(level, output);
        test.runAfterDelay(5, () -> arm(test, root.offset(2, 0, -2), input.south(4), root.east()));
        test.runAfterDelay(16, () -> put(test, input, new ItemStack(SteelGear.INGOT.get(), 2)));
        test.runAfterDelay(490, () -> {
            test.assertTrue(table.inventory.getItem(ForgingTable.OUTPUT).getCount() == 2, "First batch not ready");
            put(test, input, new ItemStack(WorkshopMaterials.SAND.get()));
        });
        test.runAfterDelay(630, () -> put(test, input, new ItemStack(Pyrion.CRYSTAL.get())));
        test.runAfterDelay(1050, () -> {
            ForgingGameTest.checkBlockedPress(test, table, tank);
            arm(test, root.offset(-2, 0, -2), root, output);
        });
        test.runAfterDelay(1050, () -> new PressDelivery(test, output.south(4), table, tank).collect(false));
    }

    private record PressDelivery(GameTestHelper test, BlockPos end, ForgingTable table, Tank tank) {
        void collect(boolean receivedPlates) {
            test.runAfterDelay(5, () -> {
                var belt = test.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, end, Direction.UP);
                test.assertTrue(belt != null, "Disconnected output belt");
                var stack = belt.extractItem(0, 64, false);
                if (stack.isEmpty()) {
                    if (test.getTick() > 2030) test.fail("Delivery stalled, plates received=" + receivedPlates);
                    else collect(receivedPlates);
                    return;
                }
                if (!receivedPlates) {
                    test.assertTrue(stack.is(Pyrion.STEEL_PLATE.get()) && stack.getCount() == 2, "Missing plates on belt " + stack);
                    collect(true);
                    return;
                }
                test.assertTrue(stack.is(Pyrion.FOCUS.get()) && stack.getCount() == 1, "Missing focus on belt " + stack);
                ForgingGameTest.checkFinishedPress(test, table, tank);
                test.succeed();
            });
        }
    }

    static void variablePress(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(10, 4, 10));
        var block = Pyrion.FORGING_TABLE.get();
        var state = block.defaultBlockState();
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(root);
        connect(level, root);
        var motor = (CreativeMotorBlockEntity) level.getBlockEntity(root.west(3));
        motor.generatedSpeed.setValue(5);
        var registry = level.registryAccess();
        test.runAfterDelay(20, () -> {
            verifyLoad(test, root, 4);
            table.inventory.setItem(0, new ItemStack(SteelGear.INGOT.get(), 2));
            test.runAfterDelay(9, () -> {
                var tag = table.saveWithoutMetadata(registry);
                var clock = WorkView.read(table.getUpdateTag(registry));
                test.assertTrue(clock.rate() == .5 && tag.getInt("LiftFraction") == 500 && table.data.get(1) == 4,
                        "Expected 4.5 ticks of work at 5 RPM: " + tag + " clock " + clock);
                table.loadWithComponents(tag, registry);
                motor.generatedSpeed.setValue(-64);
            });
            test.runAfterDelay(13, () -> {
                var clock = WorkView.read(table.getUpdateTag(registry));
                test.assertTrue(clock.rate() == 2 && table.data.get(1) > 7, "Reversed drive failed: " + clock);
            });
            test.runAfterDelay(17, () -> {
                int at = table.data.get(1);
                test.assertTrue(at >= 15 && at < 20, "Expected falling hammer at disconnect, got " + at);
                level.removeBlock(root.west(2), false);
            });
            test.runAfterDelay(26, () -> {
                test.assertTrue(table.data.get(1) == 20 && table.data.get(4) == 5 && table.inventory.getItem(0).getCount() == 2,
                        "Released hammer should settle once then wait");
                test.succeed();
            });
        });
    }


    static BlockState straightPipe() {
        return create("fluid_pipe").setValue(BlockStateProperties.WEST, true).setValue(BlockStateProperties.EAST, true)
                .setValue(BlockStateProperties.NORTH, false).setValue(BlockStateProperties.SOUTH, false)
                .setValue(BlockStateProperties.UP, false).setValue(BlockStateProperties.DOWN, false);
    }

    static void pumpLine(ServerLevel level, BlockPos pump, Direction direction) {
        var pipe = straightPipe();
        level.setBlockAndUpdate(pump.west(), pipe);
        level.setBlockAndUpdate(pump.east(), pipe);
        level.setBlockAndUpdate(pump, create("mechanical_pump").setValue(BlockStateProperties.FACING, direction));
        level.setBlockAndUpdate(pump.above(), create("cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        motor(level, pump.above().east(), Direction.WEST);
    }

    private static void supplyByPump(GameTestHelper test, BlockPos port) {
        var level = test.getLevel();
        var pump = port.east(2);
        var tank = port.east(4);
        level.setBlockAndUpdate(tank, Pyrion.TANK.get().defaultBlockState());
        var source = level.getCapability(Capabilities.FluidHandler.BLOCK, tank, Direction.WEST);
        test.assertTrue(source != null && source.fill(new FluidStack(Pyrion.SOURCE.get(), 250), FluidAction.EXECUTE) == 250, "Missing reservoir");
        pumpLine(level, pump, Direction.WEST);
        test.runAfterDelay(180, () -> {
            var entity = (KineticBlockEntity) level.getBlockEntity(pump);
            test.assertTrue(entity != null && entity.getSpeed() != 0, "Pump unpowered");
            var inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, port, Direction.EAST);
            test.assertTrue(inlet != null && inlet.getFluidInTank(0).getAmount() == 250 && source.getFluidInTank(0).isEmpty(),
                    "Pump transfer failed: " + source.getFluidInTank(0) + " pipe=" + level.getBlockState(port.east()));
        });
    }

    static void turnUnderLoad(GameTestHelper test, BlockPos root, Runnable turn) {
        var level = test.getLevel();
        connect(level, root);
        test.runAfterDelay(16, () -> {
            verifyLoad(test, root, 4);
            var old = (KineticBlockEntity) level.getBlockEntity(root.west());
            var firstNetwork = old.getOrCreateNetwork();
            turn.run();
            level.setBlockAndUpdate(root.north(2), create("shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
            motor(level, root.north(3), Direction.SOUTH);
            test.runAfterDelay(16, () -> {
                test.assertTrue(old.isRemoved() && !firstNetwork.members.containsKey(old), "Old bearing still consumes stress");
                var bearing = (KineticBlockEntity) level.getBlockEntity(root.north());
                test.assertTrue(bearing != null && bearing.getSpeed() != 0 && bearing.hasNetwork(), "Turned bearing unpowered");
                var nextNetwork = bearing.getOrCreateNetwork();
                test.assertTrue(nextNetwork.getActualStressOf(bearing) == Math.abs(bearing.getSpeed()) * 4, "Lost load after turn");
                level.removeBlock(root, false);
                test.runAfterDelay(8, () -> {
                    test.assertTrue(bearing.isRemoved() && !nextNetwork.members.containsKey(bearing), "Removed machine still consumes stress");
                    test.succeed();
                });
            });
        });
    }

    static void run(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(12, 4, 12));
        var input = root.offset(-4, 1, -5);
        var output = root.offset(4, 0, -5);
        var loader = root.offset(-2, 1, -2);
        var unloader = root.offset(2, 0, -2);
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE)
                .setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnace) level.getBlockEntity(root);
        var port = SteelFurnaceBlock.location(root, Direction.NORTH, SteelFurnaceBlock.PORT);
        supplyByPump(test, port);
        belt(level, input);
        belt(level, output);
        test.runAfterDelay(5, () -> {
            arm(test, loader, input.south(4), root.above(2));
            arm(test, unloader, root, output);
        });
        test.runAfterDelay(16, () -> {
            for (var pos : java.util.List.of(loader, unloader)) {
                var arm = (ArmBlockEntity) level.getBlockEntity(pos);
                test.assertTrue(arm != null && arm.getSpeed() != 0, "Unpowered arm at " + pos);
            }
            for (var pos : java.util.List.of(input, output)) {
                var belt = (BeltBlockEntity) level.getBlockEntity(pos);
                test.assertTrue(belt != null && belt.getSpeed() != 0 && belt.getMovementFacing() == Direction.SOUTH, "Wrong belt movement at " + pos);
            }
            put(test, input, new ItemStack(Items.IRON_INGOT));
        });
        test.runAfterDelay(64, () -> put(test, input, new ItemStack(Items.COAL)));
        // A slow belt may still hold the second item while the first is being delivered.
        // Start the furnace only after both slots have been filled by the loading arm.
        new Batch(test, root, input, output, loader, unloader, furnace).checkInput(100);
    }

    private record Batch(GameTestHelper test, BlockPos root, BlockPos input, BlockPos output,
                         BlockPos loader, BlockPos unloader, SteelFurnace furnace) {
        private String status(BlockPos pos, BlockPos start) {
            var level = test.getLevel();
            var arm = level.getBlockEntity(pos).saveWithoutMetadata(level.registryAccess());
            var belt = level.getBlockEntity(start).saveWithoutMetadata(level.registryAccess());
            return "arm=" + arm + " belt=" + belt + " slots=" + furnace.inventory.getItems();
        }

        void checkInput(int delay) {
            test.runAfterDelay(delay, () -> {
                var iron = furnace.inventory.getItem(SteelFurnace.IRON);
                var coal = furnace.inventory.getItem(SteelFurnace.COAL);
                if (iron.isEmpty() || coal.isEmpty()) {
                    if (test.getTick() >= 850) test.fail("Missing input " + status(loader, input));
                    else checkInput(5);
                    return;
                }
                test.assertTrue(iron.is(Items.IRON_INGOT) && coal.is(Items.COAL) && iron.getCount() == 1 && coal.getCount() == 1,
                        "Loader changed ingredients");
                test.assertTrue(furnace.data.get(0) == 0 && furnace.data.get(1) == 250, "Unpowered furnace consumed materials");
                connect(test.getLevel(), root);
                test.runAfterDelay(12, () -> verifyLoad(test, root, 4));
                checkOutput(SteelFurnace.TICKS);
            });
        }

        void checkOutput(int delay) {
            test.runAfterDelay(delay, () -> {
                var end = test.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, output.south(4), Direction.UP);
                test.assertTrue(end != null, "Missing output belt");
                var ingot = end.extractItem(0, 64, false);
                if (ingot.isEmpty()) {
                    if (test.getTick() >= 1480) test.fail("No ingot at belt end " + status(unloader, output));
                    else checkOutput(5);
                    return;
                }
                test.assertTrue(ingot.is(SteelGear.INGOT.get()) && ingot.getCount() == 1 && furnace.inventory.isEmpty()
                        && furnace.data.get(1) == 250 - SteelFurnace.FLUID_COST && !furnace.hasFinishedIngot(), "Wrong steel output " + ingot);
                test.succeed();
            });
        }
    }

    private static void put(GameTestHelper test, BlockPos start, ItemStack stack) {
        var handler = test.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, start, Direction.UP);
        test.assertTrue(handler != null && handler.insertItem(0, stack, false).isEmpty(), "Belt rejected " + stack);
    }
}
