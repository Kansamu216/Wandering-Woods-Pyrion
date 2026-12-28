package dev.kansamu.pyrion.forge.machine.kinetics;

import dev.kansamu.pyrion.forge.machine.SteelFurnaceBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopFrame;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import static dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE;
import static dev.kansamu.pyrion.forge.machine.kinetics.KineticBlock.Kind.*;

/** A loaded 1:1 transmission shares one signed speed and one load budget. */
final class KineticNetwork {
    private static final int LIMIT = 64;
    private static final Direction[] SIDES = Direction.values();
    // Same property as the package-private WorkshopStateBlocks.Furnace.
    private static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 17);
    private static final Line IDLE = new Line(0, 0, 0, "idle");

    private KineticNetwork() {}

    record Line(int supply, int load, int rpm, String status) {
        boolean running() { return rpm != 0; }
        boolean overloaded() { return status.equals("overload"); }
    }

    static void update(Level level, BlockPos pos) {
        var members = new ArrayList<KineticBlockEntity>();
        var line = trace(level, pos, members);
        for (var member : members) member.applyMotion(level.getGameTime(), line.rpm());
    }

    static Line scan(Level level, BlockPos pos) {
        return trace(level, pos, new ArrayList<>());
    }

    private static KineticBlockEntity entity(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof KineticBlockEntity unit
                && !unit.isRemoved() ? unit : null;
    }

    private static boolean furnacePort(Level level, BlockPos port, Direction side) {
        if (!side.getAxis().isHorizontal() || !level.isLoaded(port)) return false;
        var shell = level.getBlockState(port);
        if (!shell.is(PYRION_BLAST_FURNACE) || shell.getValue(CELL) != 0
                || shell.getValue(WorkshopFrame.FACING).getClockWise() != side) return false;
        var root = port.relative(side);
        if (!level.isLoaded(root)) return false;
        var core = level.getBlockState(root);
        return core.is(PYRION_BLAST_FURNACE) && core.getValue(CELL) == 1
                && core.getValue(WorkshopFrame.FACING) == shell.getValue(WorkshopFrame.FACING)
                && level.getBlockEntity(root) instanceof SteelFurnaceBlockEntity furnace && !furnace.isRemoved();
    }

    // The Forge furnace asks the socket for a boolean without passing its input face.
    static boolean canOutput(Level level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof KineticBlock block && block.kind() == SAIL_HUB) return false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!KineticBlock.feeds(state, side.getAxis()) && furnacePort(level, pos.relative(side), side)) return false;
        }
        return true;
    }

    private static Line trace(Level level, BlockPos start, List<KineticBlockEntity> members) {
        var first = entity(level, start);
        if (first == null) return IDLE;
        // A sail bearing is a terminal. It cannot bridge two independent lines.
        if (first.blockKind() == SAIL_HUB) {
            var front = first.getBlockState().getValue(BlockStateProperties.FACING);
            var input = entity(level, start.relative(front.getOpposite()));
            if (input == null || !KineticBlock.feeds(input.getBlockState(), front.getAxis())) {
                members.add(first);
                return IDLE;
            }
            first = input;
        }

        var seen = new HashSet<BlockPos>();
        seen.add(first.getBlockPos());
        members.add(first);
        int supply = 0, load = 0, spin = 0;
        boolean blocked = false, conflict = false;
        for (int i = 0; i < members.size(); i++) {
            var unit = members.get(i);
            var kind = unit.blockKind();
            if (kind == SAIL_HUB) continue;
            var pos = unit.getBlockPos();
            var state = unit.getBlockState();
            for (Direction side : SIDES) {
                var axis = side.getAxis();
                if (!KineticBlock.feeds(state, axis)) continue;
                var next = pos.relative(side);
                if (seen.contains(next) || !level.isLoaded(next)) continue;
                var nextState = level.getBlockState(next);
                if (nextState.is(PYRION_BLAST_FURNACE)) {
                    if (furnacePort(level, next, side)) load += 4;
                    continue;
                }
                if (!(nextState.getBlock() instanceof KineticBlock)) continue;
                var neighbor = entity(level, next);
                if (neighbor == null) continue;
                if (neighbor.blockKind() == SAIL_HUB) {
                    if (nextState.getValue(BlockStateProperties.FACING) == side) members.add(neighbor);
                } else if (KineticBlock.connects(state, axis) && KineticBlock.connects(nextState, axis)) {
                    if (seen.size() == LIMIT) return new Line(0, 0, 0, "length");
                    seen.add(next);
                    members.add(neighbor);
                }
            }
            int torque = 0;
            if (kind == HAND_CRANK) torque = unit.crankDirection();
            if (kind == WATER_WHEEL) {
                torque = wheel(level, pos, KineticBlock.axis(state) == Direction.Axis.X ? Direction.EAST : Direction.SOUTH);
                if (torque == 2) {
                    blocked = true;
                    continue;
                }
            }
            if (torque != 0) {
                if (spin != 0 && spin != torque) conflict = true;
                spin = torque;
                supply += kind == HAND_CRANK ? 4 : 16;
            }
        }
        if (blocked || conflict) return new Line(0, load, 0, blocked ? "blocked" : "conflict");
        if (supply == 0) return new Line(0, load, 0, "idle");
        if (load > supply) return new Line(supply, load, 0, "overload");
        return new Line(supply, load, 32 * spin, "running");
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
