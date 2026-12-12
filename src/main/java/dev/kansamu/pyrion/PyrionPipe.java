package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A passive conduit. Its endpoints own the fluid; the pipe does not hold a second inventory. */
final class PyrionPipe implements IFluidHandler {
    private static final int NETWORK_LIMIT = 128;
    private static final ThreadLocal<Boolean> ROUTING = ThreadLocal.withInitial(() -> false);
    private final Level level;
    private final BlockPos entry;
    private final BlockPos caller;

    PyrionPipe(Level level, BlockPos entry, Direction face) {
        this.level = level;
        this.entry = entry.immutable();
        this.caller = face == null ? null : entry.relative(face);
    }

    private record Endpoint(BlockPos pos, Direction face) { }

    private List<Endpoint> endpoints() {
        if (!level.isLoaded(entry) || !level.getBlockState(entry).is(Pyrion.PIPE.get())) return List.of();
        var remaining = new ArrayDeque<BlockPos>();
        Set<BlockPos> visited = new HashSet<>();
        Set<Endpoint> found = new java.util.LinkedHashSet<>();
        remaining.add(entry);
        visited.add(entry);
        while (!remaining.isEmpty()) {
            BlockPos current = remaining.removeFirst();
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (next.equals(caller) || !level.isLoaded(next)) continue;
                if (level.getBlockState(next).is(Pyrion.PIPE.get())) {
                    if (visited.add(next)) {
                        if (visited.size() > NETWORK_LIMIT) return List.of();
                        remaining.addLast(next);
                    }
                } else {
                    found.add(new Endpoint(next, dir.getOpposite()));
                }
            }
        }
        var ordered = new ArrayList<>(found);
        // Supply machines before filling overflow storage.
        ordered.sort(java.util.Comparator.comparing(endpoint -> level.getBlockState(endpoint.pos()).is(Pyrion.TANK.get())));
        return ordered;
    }

    @Override public int getTanks() { return 1; }
    @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
    @Override public int getTankCapacity(int tank) { return tank == 0 ? 8000 : 0; }
    @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank == 0 && Tank.isPyrion(stack); }

    @Override public int fill(FluidStack resource, FluidAction action) {
        if (!isFluidValid(0, resource) || ROUTING.get()) return 0;
        ROUTING.set(true);
        try {
            // Use one receiver per offered stack so simulation cannot count two faces of one tank twice.
            IFluidHandler selected = null;
            int capacity = 0;
            for (Endpoint endpoint : endpoints()) {
                var target = level.getCapability(Capabilities.FluidHandler.BLOCK, endpoint.pos(), endpoint.face());
                if (target == null) continue;
                int accepted = target.fill(resource.copy(), FluidAction.SIMULATE);
                if (accepted > capacity) {
                    selected = target;
                    capacity = accepted;
                    if (capacity >= resource.getAmount()) break;
                }
            }
            return action.simulate() || selected == null ? capacity : selected.fill(resource.copy(), action);
        } finally {
            ROUTING.remove();
        }
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) {
        if (!isFluidValid(0, resource) || ROUTING.get()) return FluidStack.EMPTY;
        ROUTING.set(true);
        try {
            for (Endpoint endpoint : endpoints()) {
                var source = level.getCapability(Capabilities.FluidHandler.BLOCK, endpoint.pos(), endpoint.face());
                if (source == null) continue;
                FluidStack found = source.drain(resource.copy(), action);
                if (!found.isEmpty()) return found;
            }
            return FluidStack.EMPTY;
        } finally {
            ROUTING.remove();
        }
    }

    @Override public FluidStack drain(int amount, FluidAction action) {
        return amount <= 0 ? FluidStack.EMPTY : drain(new FluidStack(Pyrion.SOURCE.get(), amount), action);
    }
}
