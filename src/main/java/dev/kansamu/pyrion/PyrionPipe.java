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
    private static final Direction[] DIRECTIONS = Direction.values();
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

    private List<Endpoint> endpoints(Set<BlockPos> scanned) {
        if (!level.isLoaded(entry) || !level.getBlockState(entry).is(Pyrion.PIPE.get())) return List.of();
        var remaining = new ArrayDeque<BlockPos>();
        Set<BlockPos> visited = new HashSet<>();
        var ordered = new ArrayList<Endpoint>();
        var storage = new ArrayList<Endpoint>();
        remaining.add(entry);
        visited.add(entry);
        while (!remaining.isEmpty()) {
            BlockPos current = remaining.removeFirst();
            for (Direction dir : DIRECTIONS) {
                BlockPos next = current.relative(dir);
                if (next.equals(caller) || visited.contains(next) || !level.isLoaded(next)) continue;
                var state = level.getBlockState(next);
                if (state.is(Pyrion.PIPE.get())) {
                    if (visited.size() >= NETWORK_LIMIT) return List.of();
                    visited.add(next);
                    remaining.addLast(next);
                } else {
                    // Each face borders exactly one pipe, and each pipe is visited once.
                    var targets = state.is(Pyrion.TANK.get()) ? storage : ordered;
                    targets.add(new Endpoint(next, dir.getOpposite()));
                }
            }
        }
        if (scanned != null) scanned.addAll(visited);
        // Keep discovery order within each group, with overflow tanks last.
        if (!storage.isEmpty()) ordered.addAll(storage);
        return ordered;
    }

    private static Direction direction(BlockPos center, BlockPos neighbor) {
        var offset = neighbor.subtract(center);
        return Direction.getNearest(offset.getX(), offset.getY(), offset.getZ());
    }

    private static BlockPos inletOf(SteelFurnace furnace) {
        var state = furnace.getBlockState();
        if (state.getValue(SteelFurnaceBlock.CELL) != SteelFurnaceBlock.CORE) return furnace.getBlockPos();
        return SteelFurnaceBlock.location(furnace.getBlockPos(), state.getValue(SteelFurnaceBlock.FACING), SteelFurnaceBlock.PORT);
    }

    private static void traceTank(Tank tank, SteelFurnace receiver) {
        var inlet = inletOf(receiver);
        var members = new HashSet<BlockPos>();
        for (var member : Tank.members(tank)) members.add(member.getBlockPos());
        var side = receiver.getBlockState().getValue(SteelFurnaceBlock.FACING).getClockWise();
        trace(receiver.getLevel(), inlet, inlet.relative(side), members, true);
    }

    private static void trace(Level level, BlockPos start, BlockPos first, Set<BlockPos> ends) {
        trace(level, start, first, ends, false);
    }

    // A burst from a continuously pumping endpoint should cost at most one trace per half second.
    private static final java.util.Map<Level, java.util.Map<BlockPos, Long>> LAST_PULSE = new java.util.WeakHashMap<>();

    private static void trace(Level level, BlockPos start, BlockPos first, Set<BlockPos> ends, boolean reverse) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || !server.getServer().isSameThread()
                || server.players().isEmpty() || !server.isLoaded(first) || !server.getBlockState(first).is(Pyrion.PIPE.get())) return;
        long tick = level.getGameTime();
        var times = LAST_PULSE.computeIfAbsent(level, key -> new java.util.LinkedHashMap<>());
        if (tick - times.getOrDefault(first, tick - 10) < 10) return;
        if (times.size() >= 1024) times.remove(times.keySet().iterator().next());
        times.put(first.immutable(), tick);

        var queue = new ArrayDeque<BlockPos>();
        var parent = new java.util.HashMap<BlockPos, BlockPos>();
        parent.put(first, start);
        queue.add(first);
        while (!queue.isEmpty()) {
            var pos = queue.removeFirst();
            for (var side : DIRECTIONS) {
                var next = pos.relative(side);
                if (next.equals(start) || !level.isLoaded(next)) continue;
                if (ends.contains(next)) {
                    var path = new ArrayList<BlockPos>();
                    path.add(next);
                    for (var cursor = pos; cursor != null; cursor = parent.get(cursor)) path.add(cursor);
                    if (!reverse) java.util.Collections.reverse(path);
                    int duration = Math.min(84, (path.size() - 2) * 6);
                    for (int i = 1; i < path.size() - 1; i++) {
                        var at = path.get(i);
                        var from = direction(at, path.get(i - 1));
                        var to = direction(at, path.get(i + 1));
                        PyrionPipeBlock.pulse(server, at, from, to, (i - 1) * duration / (path.size() - 2));
                    }
                    return;
                }
                if (parent.size() < NETWORK_LIMIT && level.getBlockState(next).is(Pyrion.PIPE.get())
                        && parent.putIfAbsent(next, pos) == null) queue.addLast(next);
            }
        }
    }

    // An automatic pull competes only with real inlets that have a recipe ready.
    // Keep everyone ahead of the requester, including the second and later inlets.
    private static void queueAhead(Level level, BlockPos pos, Direction face, SteelFurnace requester,
            List<SteelFurnace> queue) {
        if (!level.isLoaded(pos)) return;
        var state = level.getBlockState(pos);
        if (!state.is(Pyrion.STEEL_FURNACE.get())) return;
        var root = SteelFurnaceBlock.controller(pos, state);
        if (!level.isLoaded(root) || !(level.getBlockEntity(root) instanceof SteelFurnace candidate)
                || !candidate.needsSupplyBefore(requester) || candidate.requestedDose() == 0) return;
        var inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face);
        if (inlet != null && inlet.isFluidValid(0, new FluidStack(Pyrion.SOURCE.get(), 1))) queue.add(candidate);
    }

    private static int priority(SteelFurnace a, SteelFurnace b) {
        if (a.needsSupplyBefore(b)) return -1;
        return b.needsSupplyBefore(a) ? 1 : 0;
    }

    static void supplyFromTank(Level level, Tank tank, SteelFurnace requester) {
        supplyFromTank(level, tank, requester, Set.of(), List.of(requester));
    }

    // Every outlet of a merged tank draws from one inventory. Check the attached
    // pipe networks once each, stopping at other tanks, even for a direct pull.
    private static void supplyFromTank(Level level, Tank tank, SteelFurnace requester,
            Set<BlockPos> inletNetwork, List<SteelFurnace> inlets) {
        if (tank.port().drain(1, FluidAction.SIMULATE).isEmpty()) return;
        var queue = new ArrayList<>(inlets);
        var scanned = new HashSet<BlockPos>(inletNetwork);
        for (Tank member : Tank.members(tank)) {
            for (Direction direction : DIRECTIONS) {
                BlockPos neighbor = member.getBlockPos().relative(direction);
                if (!level.isLoaded(neighbor) || scanned.contains(neighbor)) continue;
                Direction face = direction.getOpposite();
                if (level.getBlockState(neighbor).is(Pyrion.PIPE.get())) {
                    var pipe = new PyrionPipe(level, neighbor, face);
                    for (Endpoint port : pipe.endpoints(scanned)) {
                        queueAhead(level, port.pos(), port.face(), requester, queue);
                    }
                } else {
                    queueAhead(level, neighbor, face, requester, queue);
                }
            }
        }
        // Each recipient will skip its own pull once funded. Stop at the requester
        // or the first short dose, without advancing past a higher-priority inlet.
        queue.sort(PyrionPipe::priority);
        for (var receiver : queue) {
            if (receiver.pullDose(tank.port())) traceTank(tank, receiver);
            if (receiver == requester || receiver.requestedDose() > 0) break;
        }
    }

    void supplyFurnace(SteelFurnace requester) {
        if (ROUTING.get()) return;
        ROUTING.set(true);
        try {
            var network = new HashSet<BlockPos>();
            var ports = endpoints(network);
            var inlets = new ArrayList<SteelFurnace>();
            inlets.add(requester);
            for (Endpoint port : ports) {
                queueAhead(level, port.pos(), port.face(), requester, inlets);
            }
            inlets.sort(PyrionPipe::priority);
            var visitedTanks = new HashSet<Tank>();
            for (Endpoint port : ports) {
                if (level.getBlockState(port.pos()).is(Pyrion.TANK.get())
                        && level.getBlockEntity(port.pos()) instanceof Tank tank) {
                    if (visitedTanks.contains(tank)) continue;
                    visitedTanks.addAll(Tank.members(tank));
                    supplyFromTank(level, tank, requester, network, inlets);
                } else {
                    var source = level.getCapability(Capabilities.FluidHandler.BLOCK, port.pos(), port.face());
                    if (source == null) continue;
                    for (var receiver : inlets) {
                        if (receiver.requestedDose() == 0) continue;
                        if (!receiver.pullDose(source)) break;
                        trace(level, port.pos(), port.pos().relative(port.face()), Set.of(inletOf(receiver)));
                        if (receiver.requestedDose() > 0) break;
                    }
                }
                if (requester.requestedDose() == 0) break;
            }
        } finally {
            ROUTING.remove();
        }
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
            Endpoint destination = null;
            SteelFurnace furnace = null;
            boolean sawFurnaceDemand = false;
            boolean storage = false;
            int capacity = 0;
            for (Endpoint endpoint : endpoints(null)) {
                // Stop at the storage boundary when any machine accepted fluid.
                if (capacity > 0 && !storage && level.getBlockState(endpoint.pos()).is(Pyrion.TANK.get())) break;
                var target = level.getCapability(Capabilities.FluidHandler.BLOCK, endpoint.pos(), endpoint.face());
                if (target == null) continue;
                int accepted = target.fill(resource.copy(), FluidAction.SIMULATE);
                if (accepted <= 0) continue;
                var state = level.getBlockState(endpoint.pos());
                SteelFurnace candidate = null;
                if (state.is(Pyrion.STEEL_FURNACE.get())) {
                    var root = SteelFurnaceBlock.controller(endpoint.pos(), state);
                    if (level.isLoaded(root) && level.getBlockEntity(root) instanceof SteelFurnace steel) candidate = steel;
                }
                boolean prefer = accepted > capacity;
                if (candidate != null) {
                    // Once any furnace needs fuel, keep prefill out of contention even
                    // if another type of machine subsequently becomes the best receiver.
                    boolean demand = candidate.hasUnfundedBatch();
                    if (sawFurnaceDemand && !demand) continue;
                    if (furnace != null) {
                        if (demand && !sawFurnaceDemand) prefer = true;
                        else if (accepted == capacity) prefer = demand
                                ? candidate.needsPushBefore(furnace, accepted) : candidate.needsSupplyBefore(furnace);
                    }
                    sawFurnaceDemand |= demand;
                }
                if (prefer) {
                    furnace = candidate;
                    storage = state.is(Pyrion.TANK.get());
                    selected = target;
                    destination = endpoint;
                    capacity = accepted;
                    if (furnace == null && capacity >= resource.getAmount()) break;
                }
            }
            if (action.simulate() || selected == null) return capacity;
            int sent = selected.fill(resource.copy(), action);
            if (sent > 0 && caller != null) trace(level, caller, entry, Set.of(destination.pos()));
            return sent;
        } finally {
            ROUTING.remove();
        }
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) {
        if (!isFluidValid(0, resource) || ROUTING.get()) return FluidStack.EMPTY;
        ROUTING.set(true);
        try {
            for (Endpoint endpoint : endpoints(null)) {
                var source = level.getCapability(Capabilities.FluidHandler.BLOCK, endpoint.pos(), endpoint.face());
                if (source == null) continue;
                FluidStack found = source.drain(resource.copy(), action);
                if (!found.isEmpty()) {
                    if (!action.simulate() && caller != null) {
                        trace(level, endpoint.pos(), endpoint.pos().relative(endpoint.face()), Set.of(caller));
                    }
                    return found;
                }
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
