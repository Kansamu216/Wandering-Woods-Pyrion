package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class DriveGameTest {
    @GameTest(template = "kiln_test")
    public static void externalWorkshopCadence(GameTestHelper test) {
        var table = new ForgingTable(BlockPos.ZERO, Pyrion.FORGING_TABLE.get().defaultBlockState());
        double previous = 0;
        for (int rpm = 1; rpm <= 512; rpm++) {
            double speed = WorkshopCadence.visualRpm(rpm);
            test.assertTrue(speed > previous && speed < 72 && speed == -WorkshopCadence.visualRpm(-rpm),
                    "Invalid signed cadence at " + rpm);
            if (rpm <= 32) test.assertTrue(speed == rpm, "Slow input lost its 1:1 speed");
            previous = speed;
        }
        float start = table.trackExternal(0, 15, 256);
        float next = table.trackExternal(1, 95, 256);
        test.assertTrue(start == 15 && next > 34 && next < 35, "High-speed shaft drove crank directly");
        test.assertTrue(next == table.trackExternal(1, 95, -256), "Direction change snapped the crank");
        test.assertTrue(next == table.trackExternal(1, 95, -256), "Repeated pass changed the pose");
        test.assertTrue(Math.abs(table.trackExternal(5, 120, -256) - next) < .001, "Reversal lost phase");
        test.assertTrue(table.trackExternal(6, 0, -256) < next, "Reverse input did not drive backwards");
        float held = table.holdInput();
        test.assertTrue(held == table.trackExternal(1000, 280, 32), "Reconnection skipped ahead");
        test.assertTrue(Math.abs(table.trackInput(0) - held) < .001, "Native clutch snapped");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void disconnectedRotorRejoinsWithoutSnapping(GameTestHelper test) {
        for (int sign : new int[]{1, -1}) {
            for (int held : new int[]{-179, -70, 0, 103, 165, 180}) {
                var machine = new ForgingTable(BlockPos.ZERO, Pyrion.FORGING_TABLE.get().defaultBlockState());
                test.assertTrue(machine.trackInput(held) == held && machine.holdInput() == held,
                        "Detached crank lost its angle");
                float shaft = 359;
                test.assertTrue(!machine.inputConnected(), "Disconnected clutch is engaged");
                float previous = machine.trackInput(shaft);
                test.assertTrue(machine.inputConnected(), "Reconnected clutch missed its first sample");
                test.assertTrue(net.minecraft.util.Mth.wrapDegrees(previous - held) == 0, "Snapped on reconnect");
                for (int frame = 1; frame <= 400; frame++) {
                    int step = frame % 20 == 0 ? 0 : frame < 122 ? sign : -sign;
                    shaft = (shaft + step + 360) % 360;
                    float next = machine.trackInput(shaft);
                    float delta = net.minecraft.util.Mth.wrapDegrees(next - previous);
                    test.assertTrue(step == 0 ? delta == 0 : delta * step >= .5f && delta * step <= 1.5f,
                            "Clutch moved against shaft at frame " + frame + " delta=" + delta);
                    previous = next;
                }
                test.assertTrue(previous == shaft && machine.trackInput(Float.NaN) == shaft, "Did not synchronize");
                machine.trackInput(190);
                float partial = machine.trackInput(191);
                machine.holdInput();
                test.assertTrue(net.minecraft.util.Mth.wrapDegrees(machine.trackInput(0) - partial) == 0,
                        "Repeated interruption reset a partially engaged crank");
            }
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void rotorTimeCorrection(GameTestHelper test) {
        var clock = new RotorClock();
        var positive = new AxleMotion(8480, 0, 10, 10);
        var negative = new AxleMotion(8480, 0, -10, -10);
        clock.advance(8518);
        double last = clock.sample(.8f);
        for (long tick = 8513; tick <= 8575; tick++) {
            clock.advance(tick);
            for (float partial : new float[]{0, .2f, .8f}) {
                double time = clock.sample(partial);
                test.assertTrue(time > last && time - last < 1, "Clock jumped during server correction");
                test.assertTrue(net.minecraft.util.Mth.wrapDegrees(positive.angleAt(time) - positive.angleAt(last)) > 0
                        && net.minecraft.util.Mth.wrapDegrees(negative.angleAt(time) - negative.angleAt(last)) < 0,
                        "Clock correction reversed the shaft");
                last = time;
            }
        }
        test.assertTrue(clock.sample(.5f) == 8575.5, "Visual time did not converge");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void clutchTracksShaftAndRelease(GameTestHelper test) {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            Direction outward = front.getCounterClockWise();
            test.assertTrue(WorkshopMotion.handleDirection(front, true, false) == front.getOpposite()
                    && WorkshopMotion.handleDirection(front, false, true) == front
                    && WorkshopMotion.handleDirection(front, false, false) == front
                    && WorkshopMotion.handleDirection(front, true, true) == front, "Crank handle faces the connected socket");
            for (float spin : new float[]{-90, 90}) {
                float model = WorkshopMotion.localInputAngle(outward, spin);
                test.assertTrue(model * front.getClockWise().getAxisDirection().getStep() == spin,
                        "Coupling reversed at " + front);
            }
        }
        for (int ticks : new int[]{40, 80, 101, 240}) {
            int engaged = 0;
            for (int tick = 0; tick < ticks; tick++) {
                float phase = tick / (float) ticks;
                float clutch = WorkshopMotion.clutchTravel(phase, ticks, true);
                if (clutch > .99f) engaged++;
                if (WorkshopMotion.released(tick, ticks)) test.assertTrue(clutch < .001f, "Clutch followed falling ram");
                test.assertTrue(WorkshopMotion.clutchTravel(phase, ticks, false) == 0, "Paused drive engaged");
            }
            test.assertTrue(engaged >= 4, "Clutch never seated");
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void forgeLiftAndFreeFall(GameTestHelper test) {
        for (int rpm : new int[]{5, 10, 20, -20, 64}) {
            int units = 0;
            int falls = 0;
            int ticks = 0;
            while (units < 80 * WorkshopMotion.UNIT && ticks < 200) {
                int work = units / WorkshopMotion.UNIT;
                boolean free = WorkshopMotion.released(work, 80);
                if (free) falls++;
                units += WorkshopMotion.step(work, units % WorkshopMotion.UNIT, 80, free ? 0 : rpm);
                ticks++;
            }
            int expected = rpm == 5 ? 140 : rpm == 10 ? 80 : 52;
            test.assertTrue(falls == 20 && ticks == expected && units == 80 * WorkshopMotion.UNIT,
                    "Lift at " + rpm + " RPM took " + ticks + " ticks with " + falls + " falling");
        }
        if (Pyrion.withCreate()) CreateSteelLine.variablePress(test);
        else test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void workshopFromPlayersView(GameTestHelper test) {
        var level = test.getLevel();
        var fluid = net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK;
        var origin = test.absolutePos(new BlockPos(8, 3, 8));
        for (Direction view : Direction.Plane.HORIZONTAL) {
            Direction front = view.getOpposite();
            Direction right = view.getClockWise();
            Direction left = right.getOpposite();
            for (var machine : java.util.List.of(Pyrion.FORGING_TABLE.get(), Pyrion.STEEL_FURNACE.get())) {
                var state = machine.defaultBlockState().setValue(WorkshopFrame.FACING, front);
                if (machine instanceof SteelFurnaceBlock) {
                    state = state.setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE);
                }
                level.setBlockAndUpdate(origin, state);
                machine.setPlacedBy(level, origin, state, null, ItemStack.EMPTY);
                var bearing = level.getBlockState(origin.relative(right));
                String label = machine + " viewed towards " + view;
                test.assertTrue(MechanicalDrive.demand(bearing, left) > 0 && MechanicalDrive.demand(bearing, right) == 0,
                        label + " missing drive on player right");
                if (machine instanceof SteelFurnaceBlock) {
                    var inlet = origin.relative(view).relative(left);
                    test.assertTrue(level.getCapability(fluid, inlet, left) != null && level.getCapability(fluid, inlet, right) == null,
                            label + " wrong rear-left inlet");
                } else if (machine instanceof ForgingTableBlock) {
                    test.assertTrue(level.getCapability(fluid, origin.relative(view), view) != null, label + " missing rear inlet");
                    test.assertTrue(level.getBlockState(origin.relative(left)).getValue(WorkshopFrame.CELL) == 2
                            && level.getBlockState(origin).getValue(WorkshopFrame.CELL) == 1, label + " mirrored anvil");
                    if (Pyrion.withCreate()) CreateArmGameTestSupport.verifyAnvil(test, origin, left);
                }
                level.removeBlock(origin, false);
            }
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 135)
    public static void mechanicalArmBrewing(GameTestHelper test) {
        if (Pyrion.withCreate()) CreateArmGameTestSupport.verifyBrewing(test);
        else test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void inertialTransitions(GameTestHelper test) {
        var run = AxleMotion.REST.change(100, 10, false);
        var stop = run.change(128, 0, false);
        var reverse = stop.change(133, -10, false);
        test.assertTrue(run.angle(128, 0) == stop.angle(128, 0) && stop.angle(133, 0) == reverse.angle(133, 0), "Angle jumped");
        test.assertTrue(stop.rpm(133) == reverse.rpm(133) && reverse.rpm(145) == -10, "Reversal discontinuity");
        test.assertTrue(stop.angle(140, 0) == stop.angle(1000, 0), "Stopped shaft drifted");
        var blocked = run.change(135, 0, true);
        test.assertTrue(blocked.angle(135, 0) == blocked.angle(142, 0), "Blocked wheel kept spinning");
        for (int ticks : new int[]{80, 100, 160, 240}) {
            int release = ticks / 4 - 5;
            test.assertTrue(!WorkshopMotion.released(release - 1, ticks) && WorkshopMotion.released(release, ticks)
                    && !WorkshopMotion.released(ticks / 4, ticks), "Release latch crossed a stroke");
            float half = WorkshopMotion.lift((release + 2.5f) / ticks, ticks);
            test.assertTrue(Math.abs(half - .80625f) < .001, "Fall depended on recipe length");
        }
        test.succeed();
    }

    static void holdCrank(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        crank(level, pos);
        var handle = (DriveUnit) level.getBlockEntity(pos);
        test.startSequence().thenExecuteFor(480, () -> {
            if (test.getTick() % 4 == 0 && !handle.isRemoved() && level.getBlockEntity(pos) == handle) handle.turn(false);
        });
    }

    static void crank(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Pyrion.CRANK.get().defaultBlockState());
        ((DriveUnit) level.getBlockEntity(pos)).turn(false);
    }

    @GameTest(template = "root_walk_test")
    public static void sharedWheelCapacity(GameTestHelper test) {
        if (Pyrion.withCreate()) CreateSteelLine.wheel(test);
        else test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void wheelReversesAndStops(GameTestHelper test) {
        // Directly replace the flowing block when swapping sides.
        var level = test.getLevel();
        var hub = test.absolutePos(new BlockPos(7, 4, 7));
        level.setBlockAndUpdate(hub, Pyrion.WHEEL.get().defaultBlockState());
        test.assertTrue(!MechanicalDrive.scan(level, hub).running(), "Dry wheel generated power");
        var falling = Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock();
        level.setBlockAndUpdate(hub.south(), falling);
        var line = MechanicalDrive.scan(level, hub);
        test.assertTrue(line.supply() == 16 && Math.abs(line.rpm()) == 32 && line.running(), "Falling water did not drive the wheel");
        level.setBlockAndUpdate(hub.south(), Blocks.AIR.defaultBlockState());
        test.assertTrue(level.getFluidState(hub.south()).isEmpty(), "First stream was not cleared");
        level.setBlockAndUpdate(hub.north(), falling);
        test.assertTrue(MechanicalDrive.scan(level, hub).direction() == -line.direction(), "Wrong water torque " + line + " -> " + MechanicalDrive.scan(level, hub));
        level.setBlockAndUpdate(hub.above(), Blocks.STONE.defaultBlockState());
        test.assertTrue(!MechanicalDrive.scan(level, hub).running(), "Wheel clipped through solid block");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void rotatedBearingCannotDriveAnotherFrame(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 3, 8));
        for (var front : Direction.Plane.HORIZONTAL) {
            for (var block : java.util.List.of(Pyrion.STEEL_FURNACE.get(), Pyrion.FORGING_TABLE.get())) {
                boolean furnace = block instanceof SteelFurnaceBlock;
                var state = block.defaultBlockState().setValue(DriveBlock.FACING, front);
                if (furnace) state = state.setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE);
                int cost = MechanicalDrive.loadFor(state);
                level.setBlockAndUpdate(root, state);
                block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
                var machine = (WorkshopMachine) level.getBlockEntity(root);
                var side = front.getCounterClockWise();
                var socket = root.relative(side);
                var source = socket.relative(side);
                level.setBlockAndUpdate(source, Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING, side));
                ((DriveUnit) level.getBlockEntity(source)).turn(false);
                var bearing = level.getBlockState(socket);
                test.assertTrue(MechanicalDrive.input(machine, cost).running() && MechanicalDrive.scan(level, source).load() == cost,
                        "Missing input on " + block + " facing " + front);
                level.setBlockAndUpdate(socket, bearing.setValue(DriveBlock.FACING, front.getOpposite()));
                test.assertTrue(!MechanicalDrive.input(machine, cost).running() && MechanicalDrive.scan(level, source).load() == 0,
                        "Detached bearing still supplies " + block + " facing " + front);
                level.setBlockAndUpdate(socket, bearing);
                test.assertTrue(MechanicalDrive.input(machine, cost).running(), "Bearing failed to reattach");
                level.removeBlock(source, false);
                level.removeBlock(root, false);
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void furnaceBellowsStroke(GameTestHelper test) {
        float low = 32, high = 0;
        for (int sample = -720; sample <= 720; sample++) {
            var p = WorkshopMotion.bellows(sample * .5f);
            double length = Math.hypot(p.pinZ() - 11, p.pinY() - p.sliderY());
            double throwRadius = Math.hypot(p.pinZ() - 8, p.pinY() - 8);
            test.assertTrue(Math.abs(length - 13) < .00001 && Math.abs(throwRadius - 2.75) < .00001,
                    "Bellows joint separated at " + sample);
            low = Math.min(low, p.sliderY());
            high = Math.max(high, p.sliderY());
        }
        test.assertTrue(low > 16.75f && high < 24 && high - low > 5.5f, "Bellows left the side recess");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void detachedDriveSocket(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(9, 4, 8));
        var frame = Pyrion.FORGING_TABLE.get();
        var state = frame.defaultBlockState();
        level.setBlockAndUpdate(root, state);
        frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(root);
        var port = root.west();
        var source = root.west(2);
        crank(level, source);
        table.inventory.setItem(0, new ItemStack(SteelGear.INGOT.get(), 2));
        ForgingTable.tick(level, root, table.getBlockState(), table);
        test.assertTrue(table.data.get(1) == 2 && MechanicalDrive.scan(level, source).load() == 4, "Press did not engage");
        var bearing = level.getBlockState(port);
        level.setBlockAndUpdate(port, bearing.setValue(WorkshopFrame.FACING, Direction.SOUTH));
        ForgingTable.tick(level, root, table.getBlockState(), table);
        var line = MechanicalDrive.scan(level, source);
        test.assertTrue(line.load() == 0 && table.data.get(1) == 2 && table.data.get(4) == 5,
                "Misaligned press drew free power: load=" + line.load() + " work=" + table.data.get(1));
        level.setBlockAndUpdate(port, bearing);
        ForgingTable.tick(level, root, table.getBlockState(), table);
        test.assertTrue(table.data.get(1) == 4 && MechanicalDrive.scan(level, source).load() == 4,
                "Reattached press failed to resume");
        var running = table.getBlockState();
        level.setBlockAndUpdate(root, running.setValue(WorkshopFrame.FACING, Direction.SOUTH));
        test.assertTrue(MechanicalDrive.scan(level, source).load() == 0, "Orphan bearing still charged the drive line");
        level.setBlockAndUpdate(root, running);
        test.assertTrue(MechanicalDrive.scan(level, source).load() == 4, "Controller failed to rejoin");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void forgeRunsOnlyOnConnectedPower(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(9, 4, 8));
        var frame = Pyrion.FORGING_TABLE.get();
        var state = frame.defaultBlockState();
        level.setBlockAndUpdate(root, state);
        frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(root);
        table.inventory.setItem(0, new ItemStack(SteelGear.INGOT.get(), 2));
        ForgingTable.tick(level, root, state, table);
        test.assertTrue(table.data.get(1) == 0 && table.data.get(4) == 5, "Unpowered press started");
        var hub = root.west(4);
        level.setBlockAndUpdate(hub, Pyrion.WHEEL.get().defaultBlockState());
        level.setBlockAndUpdate(hub.south(), Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock());
        level.setBlockAndUpdate(root.west(3), Pyrion.SHAFT.get().defaultBlockState());
        level.setBlockAndUpdate(root.west(2), Pyrion.SHAFT.get().defaultBlockState());
        ForgingTable.tick(level, root, table.getBlockState(), table);
        test.assertTrue(table.data.get(1) == 2, "Drive shaft failed to transmit water power");
        level.removeBlock(root.west(3), false);
        ForgingTable.tick(level, root, table.getBlockState(), table);
        test.assertTrue(table.data.get(1) == 2 && table.data.get(4) == 5, "Disconnected machine must pause");
        crank(level, root.west(3));
        for (int i = 0; i < 79; i++) ForgingTable.tick(level, root, table.getBlockState(), table);
        test.assertTrue(table.inventory.getItem(4).getCount() == 2 && table.data.get(0) == 0, "Dry plate process failed");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 190)
    public static void crankExpiresAndRestarts(GameTestHelper test) {
        var level = test.getLevel();
        var handle = new BlockPos(5, 3, 5);
        var pos = test.absolutePos(handle);
        test.setBlock(handle, Pyrion.CRANK.get());
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 3));
        test.useBlock(handle, player);
        test.assertTrue(player.getMainHandItem().getCount() == 3, "Cranking consumed iron");
        test.assertTrue(MechanicalDrive.scan(level, pos).supply() == 4, "Crank did not engage");
        test.assertTrue(MechanicalDrive.scan(level, pos).rpm() == 32, "Forward speed");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        test.useBlock(handle, player);
        test.assertTrue(MechanicalDrive.scan(level, pos).rpm() == -32, "Reverse speed");
        test.runAfterDelay(9, () -> test.assertTrue(MechanicalDrive.scan(level, pos).running(), "Released early"));
        test.runAfterDelay(10, () -> {
            test.assertTrue(!MechanicalDrive.scan(level, pos).running(), "Crank ran past ten ticks");
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL));
            test.useBlock(handle, player);
            test.assertTrue(MechanicalDrive.scan(level, pos).rpm() == 32 && player.getMainHandItem().is(Items.COAL),
                    "Crank failed to reengage with coal in hand");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test")
    public static void gearboxBranchesAndReconnects(GameTestHelper test) {
        var world = test.getLevel();
        var junction = test.absolutePos(new BlockPos(8, 3, 8));
        var box = Pyrion.GEARBOX.get().defaultBlockState();
        var top = junction.above(4);
        var hub = junction.west(2);
        world.setBlockAndUpdate(hub, Pyrion.WHEEL.get().defaultBlockState());
        world.setBlockAndUpdate(hub.south(), Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock());
        world.setBlockAndUpdate(junction.west(), Pyrion.SHAFT.get().defaultBlockState());
        world.setBlockAndUpdate(junction, box);
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var shafts = new ItemStack(Pyrion.SHAFT.get(), 3);
        for (int i = 0; i < 3; i++) {
            var support = junction.above(i);
            var hit = new BlockHitResult(support.getCenter().add(0, .5, 0), Direction.UP, support, false);
            var placement = new BlockPlaceContext(world, player, InteractionHand.MAIN_HAND, shafts, hit);
            var shaft = Pyrion.SHAFT.get().getStateForPlacement(placement);
            test.assertTrue(DriveBlock.axis(shaft) == Direction.Axis.Y, "Top placement lost vertical axis");
            world.setBlockAndUpdate(support.above(), shaft);
        }
        world.setBlockAndUpdate(top, box);
        var press = Pyrion.FORGING_TABLE.get();
        var lower = junction.south(2);
        var upper = top.east(2);
        var southFeed = press.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.EAST);
        world.setBlockAndUpdate(lower, southFeed);
        press.setPlacedBy(world, lower, southFeed, null, ItemStack.EMPTY);
        world.setBlockAndUpdate(upper, press.defaultBlockState());
        press.setPlacedBy(world, upper, press.defaultBlockState(), null, ItemStack.EMPTY);
        var machine = (ForgingTable) world.getBlockEntity(upper);
        var line = MechanicalDrive.input(machine, 4);
        test.assertTrue(line.running() && line.supply() == 16 && line.load() == 8, "Split wheel failed: " + line);
        world.removeBlock(junction.above(2), false);
        test.assertTrue(!MechanicalDrive.input(machine, 4).running() && MechanicalDrive.scan(world, hub).load() == 4,
                "Disconnected floor retained power");
        world.setBlockAndUpdate(junction.above(2), Pyrion.SHAFT.get().defaultBlockState());
        test.assertTrue(!MechanicalDrive.input(machine, 4).running(), "Horizontal shaft bridged a vertical gap");
        world.setBlockAndUpdate(junction.above(2), DriveBlock.verticalShaft());
        crank(world, hub);
        test.assertTrue(MechanicalDrive.input(machine, 4).overloaded(), "Split line ignored combined load");
        world.removeBlock(lower, false);
        test.assertTrue(MechanicalDrive.input(machine, 4).running(), "Split line stayed overloaded");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void closedGearboxLoopCountsEachWheelOnce(GameTestHelper test) {
        var world = test.getLevel();
        var start = test.absolutePos(new BlockPos(7, 4, 7));
        var box = Pyrion.GEARBOX.get().defaultBlockState();
        for (var pos : java.util.List.of(start, start.south(), start.east(), start.south().east())) {
            world.setBlockAndUpdate(pos, box);
        }
        var left = start.west();
        var right = start.east(2);
        var water = Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock();
        world.setBlockAndUpdate(left, Pyrion.WHEEL.get().defaultBlockState());
        world.setBlockAndUpdate(left.north(), water);
        test.assertTrue(MechanicalDrive.scan(world, start).supply() == 16, "Loop duplicated torque");
        world.setBlockAndUpdate(right, Pyrion.WHEEL.get().defaultBlockState());
        world.setBlockAndUpdate(right.south(), water);
        test.assertTrue(MechanicalDrive.scan(world, start).status().equals("conflict"), "Opposing wheels should stall");
        world.setBlockAndUpdate(right.south(), Blocks.AIR.defaultBlockState());
        world.setBlockAndUpdate(right.north(), water);
        test.assertTrue(MechanicalDrive.scan(world, start).supply() == 32, "Aligned wheels failed to restart");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void overloadAndRecovery(GameTestHelper test) {
        var level = test.getLevel();
        var start = test.absolutePos(new BlockPos(4, 3, 8));
        crank(level, start);
        for (int i = 1; i <= 6; i++) level.setBlockAndUpdate(start.east(i), Pyrion.SHAFT.get().defaultBlockState());
        var frame = Pyrion.FORGING_TABLE.get();
        var state = frame.defaultBlockState().setValue(DriveBlock.FACING, Direction.EAST);
        for (int i : new int[]{2, 6}) {
            var core = start.east(i).south(2);
            level.setBlockAndUpdate(core, state);
            frame.setPlacedBy(level, core, state, null, ItemStack.EMPTY);
        }
        var line = MechanicalDrive.scan(level, start);
        test.assertTrue(line.load() == 8 && line.overloaded(), "Two presses on one hand crank must stall");
        level.removeBlock(start.east(4), false);
        test.assertTrue(MechanicalDrive.scan(level, start).running(), "Line failed to recover");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 2100)
    public static void reverseCoreFeed(GameTestHelper test) {
        if (Pyrion.withCreate()) {
            CreateSteelLine.coreLine(test);
            return;
        }
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(10, 4, 12));
        var frame = Pyrion.FORGING_TABLE.get();
        var state = frame.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(root);
        var tank = root.south(2);
        level.setBlockAndUpdate(tank, Pyrion.TANK.get().defaultBlockState());
        var storage = ((Tank) level.getBlockEntity(tank)).port();
        storage.fill(new net.neoforged.neoforge.fluids.FluidStack(Pyrion.SOURCE.get(), 1250),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        var inputs = java.util.List.of(new ItemStack(Pyrion.RING_RESIN.get()), new ItemStack(Pyrion.RING_INGOT.get(), 2),
                new ItemStack(Pyrion.FOCUS.get(), 2), new ItemStack(Pyrion.STEEL_PLATE.get(), 4));
        for (var stack : inputs) {
            var rest = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(table.automation, stack, false);
            test.assertTrue(rest.isEmpty(), "Rejected input " + rest);
        }
        holdCrank(test, root.west(2));
        test.runAfterDelay(265, () -> {
            var core = table.automation.extractItem(ForgingTable.OUTPUT, 64, false);
            test.assertTrue(core.is(Pyrion.DRIVE_CORE.get()) && core.getCount() == 1 && table.inventory.isEmpty()
                    && table.data.get(0) == 0 && storage.getFluidInTank(0).getAmount() == 250, "Reverse core feed failed");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 140)
    public static void anvilHopperTransfer(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(10, 4, 12));
        var block = Pyrion.FORGING_TABLE.get();
        var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(root);
        var feed = root.east().above().north();
        var drain = root.below();
        var hopper = net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState();
        level.setBlockAndUpdate(feed, hopper.setValue(net.minecraft.world.level.block.HopperBlock.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(drain, hopper);
        var source = (net.minecraft.world.Container) level.getBlockEntity(feed);
        var sink = (net.minecraft.world.Container) level.getBlockEntity(drain);
        source.setItem(0, new ItemStack(SteelGear.INGOT.get(), 2));
        test.runAfterDelay(24, () -> {
            test.assertTrue(source.isEmpty() && table.inventory.countItem(SteelGear.INGOT.get()) == 2
                    && sink.isEmpty(), "Hoppers failed to stage steel on the unpowered anvil");
            holdCrank(test, root.west(2));
        });
        test.runAfterDelay(128, () -> {
            test.assertTrue(sink.countItem(Pyrion.STEEL_PLATE.get()) == 2 && sink.countItem(SteelGear.INGOT.get()) == 0
                    && table.inventory.isEmpty() && source.isEmpty(), "Hopper delivery did not conserve one batch");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 140)
    public static void pressOutputCapacity(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(10, 4, 12));
        var block = Pyrion.FORGING_TABLE.get();
        var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(root);
        var items = net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK;
        var input = level.getCapability(items, root.east().above(), Direction.UP);
        var output = level.getCapability(items, root.above(), Direction.NORTH);
        test.assertTrue(input != null && output != null, "Missing anvil ports");
        int slot = ForgingTable.OUTPUT;
        var full = new ItemStack(Pyrion.STEEL_PLATE.get());
        int capacity = full.getMaxStackSize();
        full.setCount(capacity);
        table.inventory.setItem(slot, full);
        test.assertTrue(input.insertItem(0, new ItemStack(SteelGear.INGOT.get(), 2), false).isEmpty(), "Queued feed rejected");
        holdCrank(test, root.west(2));
        test.runAfterDelay(8, () -> {
            test.assertTrue(table.data.get(4) == 2 && table.data.get(1) == 0 && input.getStackInSlot(0).getCount() == 2,
                    "Full press started or consumed ingots");
            test.assertTrue(output.extractItem(slot, 1, false).is(Pyrion.STEEL_PLATE.get()), "First plate missing");
        });
        test.runAfterDelay(16, () -> {
            test.assertTrue(table.data.get(4) == 2 && table.data.get(1) == 0 && input.getStackInSlot(0).getCount() == 2
                    && output.getStackInSlot(slot).getCount() == capacity - 1, "One free space must not start a two-plate batch");
            test.assertTrue(output.extractItem(slot, 1, false).is(Pyrion.STEEL_PLATE.get()), "Second plate missing");
        });
        test.runAfterDelay(22, () -> test.assertTrue(table.data.get(1) > 0, "Clearing space did not restart press"));
        test.runAfterDelay(105, () -> {
            var plates = output.extractItem(slot, capacity, false);
            test.assertTrue(plates.is(Pyrion.STEEL_PLATE.get()) && plates.getCount() == capacity && table.inventory.isEmpty()
                    && output.extractItem(slot, capacity, true).isEmpty(), "Incorrect recovery yield");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 2300)
    public static void compactWorkshop(GameTestHelper test) {
        if (Pyrion.withCreate()) CreateSteelLine.continuousLine(test, true);
        else test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 2300)
    public static void continuousWorkshop(GameTestHelper test) {
        if (Pyrion.withCreate()) {
            CreateSteelLine.continuousLine(test, false);
            return;
        }
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(10, 4, 12));
        var block = Pyrion.FORGING_TABLE.get();
        var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var items = net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK;
        var input = level.getCapability(items, root.east(), Direction.UP);
        var output = level.getCapability(items, root, Direction.NORTH);
        test.assertTrue(input != null && output != null, "Missing forge ports");
        holdCrank(test, root.west(2));
        test.assertTrue(input.insertItem(0, new ItemStack(SteelGear.INGOT.get(), 4), false).isEmpty(), "Rejected four ingots");
        test.runAfterDelay(70, () -> {
            test.assertTrue(output.getStackInSlot(ForgingTable.OUTPUT).getCount() == 2, "First pair missing");
            holdCrank(test, root.west(2));
        });
        test.runAfterDelay(190, () -> {
            var plates = output.extractItem(ForgingTable.OUTPUT, 64, false);
            test.assertTrue(plates.is(Pyrion.STEEL_PLATE.get()) && plates.getCount() == 4
                    && input.getStackInSlot(0).isEmpty(), "Two batches failed");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 1240)
    public static void forgeArmRoundTrip(GameTestHelper test) {
        if (Pyrion.withCreate()) {
            CreateSteelLine.forgeLine(test);
            return;
        }
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 3, 8));
        var block = Pyrion.FORGING_TABLE.get();
        level.setBlockAndUpdate(root, block.defaultBlockState());
        block.setPlacedBy(level, root, block.defaultBlockState(), null, ItemStack.EMPTY);
        holdCrank(test, root.west(2));
        var feed = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, root.east(), Direction.UP);
        test.assertTrue(feed != null && feed.insertItem(0, new ItemStack(SteelGear.INGOT.get(), 2), false).isEmpty(), "Missing press input");
        test.runAfterDelay(90, () -> {
            var output = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, root, Direction.NORTH);
            test.assertTrue(output != null && output.extractItem(4, 64, false).getCount() == 2, "Missing press output");
            test.succeed();
        });
    }
}
