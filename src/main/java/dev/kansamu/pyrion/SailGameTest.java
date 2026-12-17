package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SailGameTest {
    @GameTest(template = "root_walk_test")
    public static void airshipIntake(GameTestHelper test) {
        var east = new Vec3(1, 0, 0);
        var up = new Vec3(0, 1, 0);
        var breeze = new Vec3(12, -40, 0);
        test.assertTrue(SableBridge.windBonus(test.getLevel(), test.absolutePos(BlockPos.ZERO), Direction.EAST) == -1,
                "A stationary ground bearing was treated as an airship");
        test.assertTrue(SableBridge.intakeBonus(breeze, east, false) == 25
                && SableBridge.intakeBonus(breeze.scale(10), east, false) == 25
                && SableBridge.intakeBonus(breeze.scale(.5), east, false) == 10, "Headwind curve");
        test.assertTrue(SableBridge.intakeBonus(breeze.reverse(), east, false) == 0
                && SableBridge.intakeBonus(breeze, new Vec3(0, 0, 1), false) == 0, "Tailwind or side wind");
        test.assertTrue(SableBridge.intakeBonus(breeze, up, true) == 20
                && SableBridge.intakeBonus(breeze.reverse(), up, true) == 20
                && SableBridge.intakeBonus(new Vec3(1, 100, 0), up, true) == 0, "Tower drift or vertical motion");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void sailYieldAndPorts(GameTestHelper test) {
        int[] sails = {8, 32, 33, 64, 65, 80};
        int[] quarters = {32, 128, 130, 192, 193, 208};
        for (int i = 0; i < sails.length; i++) {
            int work = SailRotor.workQuarters(sails[i], 101, false);
            test.assertTrue(work == 5 * 101 * quarters[i] && SailRotor.workQuarters(sails[i], 101, true) == 2 * work,
                    "Yield at " + sails[i]);
        }
        for (var axis : Direction.values()) {
            var state = Pyrion.HUB.get().defaultBlockState().setValue(SailHub.FRONT, axis);
            for (var side : Direction.values()) {
                var expected = side == axis ? WorkshopFace.SAILS : side == axis.getOpposite() ? WorkshopFace.POWER : WorkshopFace.MIST_OUT;
                test.assertTrue(WorkshopFace.at(state, side) == expected, "Wrong port " + axis + " " + side);
            }
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void glazedCondenserFootprint(GameTestHelper test) {
        var level = test.getLevel();
        var floor = test.absolutePos(new BlockPos(4, 1, 4));
        var base = floor.above();
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var item = (net.minecraft.world.item.BlockItem) Pyrion.STILL.get().asItem();
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(floor).add(0,.5,0), Direction.UP, floor, false);
        for (var front : Direction.Plane.HORIZONTAL) {
            player.setYRot(front.getOpposite().toYRot());
            var stack = new net.minecraft.world.item.ItemStack(item);
            var placement = new net.minecraft.world.item.context.BlockPlaceContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, stack, hit);
            var far = CondenserBlock.location(base, front, 12);
            level.setBlockAndUpdate(far, Blocks.STONE.defaultBlockState());
            test.assertTrue(!item.place(placement).consumesAction() && !stack.isEmpty() && level.isEmptyBlock(base), "blocked lid");
            level.removeBlock(far, false);
            test.assertTrue(item.place(placement).consumesAction() && stack.isEmpty(), "place " + front);
            var unit = (SailRotor)level.getBlockEntity(base);
            for (int i=1; i<=12; i++) {
                var part = CondenserBlock.location(base, front, i);
                var state = level.getBlockState(part);
                test.assertTrue(CondenserBlock.root(part, state).equals(base) && CondenserBlock.inlet(state) == (i>4), "port " + i);
                var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, part, Direction.DOWN);
                test.assertTrue(handler == (i<=4 ? unit.output : null), "liquid port " + i);
            }
            var tank = far.below(2).relative(front.getOpposite());
            level.setBlockAndUpdate(tank, Pyrion.TANK.get().defaultBlockState());
            unit.output.setFluid(new net.neoforged.neoforge.fluids.FluidStack(Pyrion.SOURCE.get(), SailRotor.BATCH));
            unit.cycle(level);
            test.assertTrue(((Tank)level.getBlockEntity(tank)).stored().getAmount() == SailRotor.BATCH && unit.output.isEmpty(), "remote foot export");
            level.removeBlock(tank, false);
            level.removeBlock(far, false);
            for (int i=1; i<=12; i++) test.assertTrue(level.isEmptyBlock(CondenserBlock.location(base, front, i)), "orphan " + i);
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void mistTurnsIntoActiveInlet(GameTestHelper test) {
        var level = test.getLevel();
        var hub = test.absolutePos(new BlockPos(4, 5, 4));
        var player = test.makeMockPlayer(GameType.CREATIVE);
        level.setBlockAndUpdate(hub, Pyrion.HUB.get().defaultBlockState().setValue(SailHub.FRONT, Direction.NORTH));
        level.setBlockAndUpdate(hub.south(), Pyrion.GEARBOX.get().defaultBlockState());
        DriveGameTest.crank(level, hub.south().west());
        var rotor = (SailRotor)level.getBlockEntity(hub);
        player.setShiftKeyDown(true);
        rotor.toggle(player);
        var elbow = hub.below(2);
        var duct = Pyrion.MIST.get().defaultBlockState();
        level.setBlockAndUpdate(hub.below(), duct);
        level.setBlockAndUpdate(elbow, duct);
        level.setBlockAndUpdate(elbow.east(), duct);
        var base = elbow.east(2).below();
        level.setBlockAndUpdate(base, Pyrion.STILL.get().defaultBlockState());
        Pyrion.STILL.get().setPlacedBy(level,base,level.getBlockState(base),player,net.minecraft.world.item.ItemStack.EMPTY);
        test.assertTrue(level.getBlockState(hub.below()).getValue(SailLink.LINKS) == 3, "vertical pipe has stubs");
        test.assertTrue(level.getBlockState(elbow).getValue(SailLink.LINKS) == 34, "elbow needs only up and east");
        test.assertTrue(level.getBlockState(elbow.east()).getValue(SailLink.LINKS) == 48, "horizontal pipe has stubs");
        rotor.cycle(level);
        test.assertTrue(rotor.mistPath.equals(java.util.List.of(BlockPos.ZERO.below(), BlockPos.ZERO.below(2),
                BlockPos.ZERO.below(2).east(), BlockPos.ZERO.below(2).east(2))), "wrong vapor path");
        var packet = rotor.getUpdateTag(level.registryAccess());
        test.assertTrue(packet.getLongArray("MistPath").length == 4, "missing path on client");
        int air = PyrionConcentration.at(level, hub);
        int before = rotor.saveWithoutMetadata(level.registryAccess()).getInt("Work");
        var cluster = hub.west(2).above();
        level.setBlockAndUpdate(cluster.above(), WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState());
        level.setBlockAndUpdate(cluster, Pyrion.DRIFTFRUIT.get().defaultBlockState());
        rotor.cycle(level);
        int boosted = rotor.saveWithoutMetadata(level.registryAccess()).getInt("Work");
        test.assertTrue(before > 0 && (boosted - before) * air == before * (air + (air + 2) / 4),
                "Sail hub did not use driftfruit at the stationary shaft");
        level.removeBlock(elbow.east(), false);
        rotor.cycle(level);
        test.assertTrue(rotor.saveWithoutMetadata(level.registryAccess()).getInt("Work") == boosted,
                "Driftfruit bypassed the vapor duct");
        test.assertTrue(rotor.mistPath.isEmpty() && !rotor.collecting, "stale flow after disconnect");
        test.assertTrue(level.getBlockState(elbow).getValue(SailLink.LINKS) == 2, "stale elbow arm");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void movingClothOnlyPushesAtContact(GameTestHelper test) {
        var level = test.getLevel();
        var hub = test.absolutePos(new BlockPos(4, 3, 4));
        var center = net.minecraft.world.phys.Vec3.atCenterOf(hub);
        var pig = test.spawn(net.minecraft.world.entity.EntityType.PIG, 4, 3, 4);
        pig.setNoAi(true);
        var sweep = new SailSweep(hub, Direction.Axis.Y, SailAssembly.example(Direction.UP));
        pig.setPos(center.x + 2, center.y + .6, center.z);
        pig.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        sweep.push(level, Direction.UP, 45, 3);
        test.assertTrue(pig.getDeltaMovement().lengthSqr() == 0, "pushed through empty arc");
        sweep.push(level, Direction.UP, 0, 3);
        double speed = pig.getDeltaMovement().z;
        test.assertTrue(speed < -.08 && speed >= -.16, "wrong vertical axle impulse");
        sweep.push(level, Direction.UP, 0, 3);
        test.assertTrue(pig.getDeltaMovement().z == speed, "stacked impulse");
        pig.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        sweep.push(level, Direction.UP, 0, -3);
        test.assertTrue(pig.getDeltaMovement().z > .08, "reversed impulse");
        pig.setPos(center.x + 2, center.y, center.z - 1);
        pig.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        var mill = new SailSweep(hub, Direction.Axis.Z, SailAssembly.example(Direction.NORTH));
        mill.push(level, Direction.NORTH, 0, -3);
        test.assertTrue(pig.getDeltaMovement().y > .08, "horizontal axle impulse");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void examplesRunThroughDuctToTank(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absolutePos(new BlockPos(4, 4, 4));
        var player = test.makeMockPlayer(GameType.CREATIVE);
        for (var hubBlock : java.util.List.of(Pyrion.HUB.get(), Pyrion.PRECISION_HUB.get())) {
        for (var side : new Direction[]{Direction.UP, Direction.NORTH}) {
            var socket = origin.relative(side.getOpposite());
            var crank = socket.west();
            var duct = origin.east();
            var bottom = origin.east(2).below();
            var tankPos = bottom.east();
            level.setBlockAndUpdate(origin, hubBlock.defaultBlockState().setValue(SailHub.FRONT, side));
            level.setBlockAndUpdate(socket, Pyrion.GEARBOX.get().defaultBlockState());
            level.setBlockAndUpdate(bottom, Pyrion.STILL.get().defaultBlockState());
            Pyrion.STILL.get().setPlacedBy(level, bottom, level.getBlockState(bottom), player, net.minecraft.world.item.ItemStack.EMPTY);
            level.setBlockAndUpdate(tankPos, Pyrion.TANK.get().defaultBlockState());
            var rotor = (SailRotor)level.getBlockEntity(origin);
            var pot = (SailRotor)level.getBlockEntity(bottom);
            var tank = (Tank)level.getBlockEntity(tankPos);
            player.setShiftKeyDown(true);
            var first = origin.relative(side);
            level.setBlockAndUpdate(first, Blocks.STONE.defaultBlockState());
            rotor.toggle(player);
            test.assertTrue(rotor.assembly == null && level.getBlockState(first).is(Blocks.STONE), "occupied example");
            level.removeBlock(first, false);
            rotor.toggle(player);
            var example = rotor.assembly;
            test.assertTrue(example != null && example.sails() == (side == Direction.UP ? 12 : 8), "example " + side);
            long mounts = example.parts().values().stream().filter(state -> state.is(Pyrion.CANVAS.get())
                    && state.getValue(SailCloth.MOUNT) != 0).count();
            test.assertTrue(mounts == (side == Direction.UP ? 12 : 0), "wrong spar joints");
            var saved = rotor.saveWithoutMetadata(level.registryAccess());
            test.assertTrue(saved.getUUID("Assembler").equals(player.getUUID())
                    && !rotor.getUpdateTag(level.registryAccess()).contains("Assembler"), "Assembler persistence");
            rotor.loadWithComponents(saved, level.registryAccess());
            test.assertTrue(example.equals(rotor.assembly), "joined cloth persisted");
            test.assertTrue(example.parts().values().stream().anyMatch(s -> s.is(Pyrion.CANVAS.get())
                    && s.getValue(SailCloth.JOIN) != 0), "missing joined edge");
            player.setShiftKeyDown(false);
            rotor.toggle(player);
            rotor.toggle(player);
            test.assertTrue(example.equals(rotor.assembly), "rebuild " + side);
            DriveGameTest.crank(level, crank);
            for (int i = 0; i < 350; i++) rotor.cycle(level);
            test.assertTrue(rotor.step != 0 && pot.output.isEmpty(), "broken duct " + side);
            level.setBlockAndUpdate(duct, Pyrion.MIST.get().defaultBlockState());
            var diagonal = side == Direction.UP ? first.east().north() : first.east().above();
            level.setBlockAndUpdate(diagonal, Blocks.STONE.defaultBlockState());
            for (int i = 0; i < 350; i++) rotor.cycle(level);
            test.assertTrue(rotor.step == 0 && !rotor.collecting && pot.output.isEmpty(), "swept obstacle");
            level.removeBlock(diagonal, false);
            var outside = first.east(4);
            level.setBlockAndUpdate(outside, Blocks.STONE.defaultBlockState());
            int rate = PyrionConcentration.at(level, origin) * 5 * example.sails();
            int cycles = Math.ceilDiv(SailRotor.BASIC_WORK * 8, hubBlock == Pyrion.HUB.get() ? rate : 2 * rate);
            for (int i = 1; i < cycles; i++) rotor.cycle(level);
            test.assertTrue(rotor.step != 0 && rotor.collecting, "clearance restored");
            level.removeBlock(outside, false);
            test.assertTrue(pot.output.isEmpty(), "early liquid");
            level.removeBlock(crank, false);
            rotor.cycle(level);
            test.assertTrue(rotor.step == 0 && pot.output.isEmpty(), "unpowered");
            DriveGameTest.crank(level, crank);
            pot.output.setFluid(new net.neoforged.neoforge.fluids.FluidStack(Pyrion.SOURCE.get(), 4000));
            int before = rotor.saveWithoutMetadata(level.registryAccess()).getInt("Work");
            rotor.cycle(level);
            test.assertTrue(!rotor.collecting && rotor.saveWithoutMetadata(level.registryAccess()).getInt("Work") == before,
                    "Full still consumed work");
            pot.output.setFluid(net.neoforged.neoforge.fluids.FluidStack.EMPTY);
            rotor.cycle(level);
            pot.cycle(level);
            pot.cycle(level);
            test.assertTrue(tank.stored().getAmount() == SailRotor.BATCH && pot.output.isEmpty(), "one batch " + side);
            for (var pos : new BlockPos[]{origin, socket, crank, duct, bottom, tankPos}) level.removeBlock(pos, false);
        }
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void bothAxesRestoreCanvas(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absolutePos(new BlockPos(3, 3, 3));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        for (var side : new Direction[]{Direction.NORTH, Direction.UP}) {
            var start = origin.relative(side);
            var cloth = start.east();
            var socket = origin.relative(side.getOpposite());
            var state = Pyrion.CANVAS.get().defaultBlockState().setValue(SailCloth.AXIS, Direction.Axis.Z);
            level.setBlockAndUpdate(origin, Pyrion.HUB.get().defaultBlockState().setValue(SailHub.FRONT, side));
            level.setBlockAndUpdate(socket, Pyrion.GEARBOX.get().defaultBlockState());
            level.setBlockAndUpdate(start, Pyrion.SPAR.get().defaultBlockState());
            level.setBlockAndUpdate(cloth, state);
            var rotor = (SailRotor)level.getBlockEntity(origin);
            rotor.toggle(player);
            test.assertTrue(rotor.assembly != null && level.isEmptyBlock(cloth), "assembly " + side);
            test.assertTrue(MechanicalDrive.scan(level, socket).load() == 2, "load " + side);
            var tag = rotor.saveWithoutMetadata(level.registryAccess());
            rotor.loadWithComponents(tag, level.registryAccess());
            level.setBlockAndUpdate(cloth, Blocks.STONE.defaultBlockState());
            rotor.toggle(player);
            test.assertTrue(rotor.assembly != null && level.isEmptyBlock(start), "blocked restore");
            level.removeBlock(cloth, false);
            rotor.toggle(player);
            test.assertTrue(level.getBlockState(cloth) == state && rotor.assembly == null, "restore " + side);
            for (var pos : new BlockPos[]{origin, start, cloth, socket}) level.removeBlock(pos, false);
        }
        test.succeed();
    }
}
