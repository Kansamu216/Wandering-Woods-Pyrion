package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;

/** Loaded 1:1 shaft networks. One socket per machine, one source domain per socket. */
public final class MechanicalDrive {
    static final int WHEEL_CAPACITY = 16;
    static final int RPM = 32;
    private static final int LIMIT = 64;
    private static final Direction[] SIDES = Direction.values();
    private MechanicalDrive() {}

    // An optional adapter can expose a Create stress consumer on its output face.
    public interface ExternalInput {
        boolean canDrive(int load);
    }
    public static final BlockCapability<ExternalInput, Direction> EXTERNAL = BlockCapability.createSided(
            Pyrion.id("mechanical_input"), ExternalInput.class);

    record Line(int supply, int load, int direction, String status, float rpm) {
        Line(int supply, int load, int direction, String status) {
            this(supply, load, direction, status, status.equals("running") ? RPM * direction : 0f);
        }
        boolean running() { return status.equals("running"); }
        boolean overloaded() { return status.equals("overload"); }
    }
    private static final Line OFF = new Line(0, 0, 0, "idle");

    static Line input(WorkshopMachine machine, int demand) {
        Level level = machine.getLevel();
        if (level == null || machine.isRemoved()) return OFF;
        Direction side = machine.getBlockState().getValue(DriveBlock.FACING).getCounterClockWise();
        int distance = machine.getBlockState().getBlock() instanceof WorkshopFrame frame ? frame.anchor + 1 : 2;
        var socket = machine.getBlockPos().relative(side, distance);
        var port = socket.relative(side.getOpposite());
        if (!level.isLoaded(socket) || owner(level, port, side.getOpposite()) != machine) return OFF;
        var state = level.getBlockState(socket);
        if (state.getBlock() instanceof DriveBlock) {
            if (!DriveBlock.feeds(state, side.getAxis())) return OFF;
            return scan(level, socket);
        }
        if (Pyrion.withCreate()) {
            var line = CreateDrive.read(level, port, side, demand);
            if (line != null) return line;
        }
        var adapter = level.getCapability(EXTERNAL, socket, side.getOpposite());
        return adapter != null && adapter.canDrive(demand) ? new Line(demand, demand, 1, "running") : OFF;
    }

    static int demand(BlockState state, Direction toMachine) {
        if (state.getBlock() instanceof SteelFurnaceBlock) {
            int cell = state.getValue(SteelFurnaceBlock.CELL);
            if (cell != 0) return 0;
        } else if (state.getBlock() instanceof WorkshopFrame frame) {
            if (state.getValue(frame.cellProperty()) != 0) return 0;
        } else return 0;
        if (state.getValue(DriveBlock.FACING).getClockWise() != toMachine) return 0;
        return loadFor(state);
    }

    static int loadFor(BlockState state) {
        return 4;
    }

    // Both ends must agree on the same live machine. A rotated shell can outlive its old controller.
    static WorkshopMachine owner(Level level, BlockPos port, Direction toMachine) {
        if (!level.isLoaded(port)) return null;
        var shell = level.getBlockState(port);
        if (demand(shell, toMachine) == 0) return null;
        // Standalone sockets are plain shell cells. Only Create installs a kinetic bearing here.
        if (Pyrion.withCreate()) {
            var bearing = level.getBlockEntity(port);
            if (!CreateDrive.isBearing(bearing) || bearing.isRemoved()) return null;
        }
        if (shell.getBlock() instanceof SteelFurnaceBlock) {
            var root = SteelFurnaceBlock.controller(port, shell);
            if (!level.isLoaded(root)) return null;
            var core = level.getBlockState(root);
            if (!core.is(shell.getBlock()) || core.getValue(SteelFurnaceBlock.CELL) != SteelFurnaceBlock.CORE
                    || core.getValue(DriveBlock.FACING) != shell.getValue(DriveBlock.FACING)) return null;
            return level.getBlockEntity(root) instanceof SteelFurnace furnace && !furnace.isRemoved() ? furnace : null;
        }
        return WorkshopFrame.machine(level, port) instanceof WorkshopMachine machine && !machine.isRemoved() ? machine : null;
    }

    static boolean aligned(Level level, BlockPos pos, Direction.Axis axis) {
        if (!level.isLoaded(pos)) return false;
        return DriveBlock.connects(level.getBlockState(pos), axis);
    }

    static Line scan(Level level, BlockPos pos) {
        return trace(level, pos, new ArrayList<>(), null);
    }

    // Follow matching faces, once per block. All our gears are 1:1 and share a signed phase.
    static Line trace(Level level, BlockPos start, List<BlockPos> members, List<DriveRotor.Generator> generators) {
        if (!level.isLoaded(start) || !(level.getBlockState(start).getBlock() instanceof DriveBlock)) return OFF;
        var seen = new HashSet<BlockPos>();
        var origin = start.immutable();
        seen.add(origin);
        members.add(origin);
        int load = 0, supply = 0, spin = 0;
        boolean blocked = false, conflict = false, stalled = false;
        for (int index = 0; index < members.size(); index++) {
            var pos = members.get(index);
            var state = level.getBlockState(pos);
            var kind = ((DriveBlock) state.getBlock()).kind;
            for (Direction side : SIDES) {
                if (!DriveBlock.feeds(state, side.getAxis())) continue;
                var neighbor = pos.relative(side);
                if (!level.isLoaded(neighbor)) continue;
                var next = level.getBlockState(neighbor);
                if (next.getBlock() instanceof DriveBlock) {
                    if (!DriveBlock.connects(state, side.getAxis()) || !DriveBlock.connects(next, side.getAxis())) continue;
                    if (seen.add(neighbor)) {
                        if (seen.size() > LIMIT) return new Line(0, 0, 0, "length");
                        members.add(neighbor);
                    }
                } else if (SailHub.bearing(next) && next.getValue(SailHub.FRONT) == side
                        && level.getBlockEntity(neighbor) instanceof SailRotor rotor) {
                    if (rotor.assembly != null) load += rotor.assembly.load();
                } else if (side.getAxis().isHorizontal()) {
                    int cost = demand(next, side);
                    if (cost > 0 && owner(level, neighbor, side) != null) load += cost;
                }
            }
            int torque = 0;
            if (kind == DriveBlock.Kind.CRANK && level.getBlockEntity(pos) instanceof DriveUnit unit) {
                torque = unit.crankDirection();
            }
            if (kind == DriveBlock.Kind.WHEEL) {
                torque = wheel(level, pos, DriveBlock.axis(state) == Direction.Axis.X ? Direction.EAST : Direction.SOUTH);
                if (torque == 2) {
                    blocked = true;
                    continue;
                }
                if (torque != 0 && level.getBlockEntity(pos) instanceof DriveRotor.Generator generator) {
                    // Generator updates need the unloaded speed even while Create is stalled.
                    if (generators != null) generators.add(generator);
                    else if (generator.isOverStressed()) stalled = true;
                }
            }
            if (torque != 0) {
                if (spin != 0 && spin != torque) conflict = true;
                spin = torque;
                supply += kind == DriveBlock.Kind.CRANK ? 4 : WHEEL_CAPACITY;
            }
        }
        if (blocked || conflict) return new Line(0, load, 0, blocked ? "blocked" : "conflict");
        String status = supply == 0 ? "idle" : stalled || load > supply ? "overload" : "running";
        return new Line(supply, load, spin == 0 ? 1 : spin, status);
    }

    /** Torque around the axle from the local horizontal flow and descending water on either side. */
    static int wheel(Level level, BlockPos hub, Direction axle) {
        Direction across = axle.getClockWise();
        double moment = 0;
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) {
            if (x == 0 && y == 0) continue;
            var pos = hub.relative(across, x).above(y);
            if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) return 2;
            var state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty()) return 2;
            var fluid = state.getFluidState();
            if (!fluid.is(FluidTags.WATER)) continue;
            for (Direction side : Direction.Plane.HORIZONTAL) if (!level.isLoaded(pos.relative(side))) return 2;
            var flow = fluid.getFlow(level, pos);
            double horizontal = flow.x * across.getStepX() + flow.z * across.getStepZ();
            double vertical = fluid.hasProperty(net.minecraft.world.level.material.FlowingFluid.FALLING)
                    && fluid.getValue(net.minecraft.world.level.material.FlowingFluid.FALLING) ? -1 : flow.y;
            moment += y * horizontal - x * vertical;
        }
        return Math.abs(moment) < .1 ? 0 : moment > 0 ? 1 : -1;
    }
}
