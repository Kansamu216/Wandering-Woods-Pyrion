package dev.kansamu.pyrion;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

final class SailRotor extends BlockEntity {
    static final int BATCH = SteelFurnace.FLUID_COST;
    static final int BASIC_WORK = 800 * PyrionConcentration.BASELINE;
    SailAssembly assembly;
    float angle, step;
    boolean collecting;
    List<BlockPos> mistPath = List.of();
    private SailSweep sweep;
    private BlockPos blocked;
    static final int DROP_TIME = 30;
    int dropTicks;
    private long mistUntil;
    float filterAngle, filterSpeed;
    private int work;
    private int remainder;
    private UUID assembler;
    private boolean overloaded;
    private boolean exporting;
    boolean harvesting;
    final FluidTank output = new FluidTank(4000) {
        @Override public int fill(FluidStack stack, FluidAction action) { return 0; }
        @Override protected void onContentsChanged() { setChanged(); }
        @Override public FluidStack drain(int amount, FluidAction action) {
            return exporting || harvesting || isRemoved() ? FluidStack.EMPTY : super.drain(amount, action);
        }
    };

    SailRotor(BlockPos pos, BlockState state) { super(Pyrion.ROTOR.get(), pos, state); }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    Component toggle(Player player) {
        if (getBlockState().is(Pyrion.STILL.get())) return Component.literal(output.getFluidAmount() + " / 4000 mB");
        var axis = getBlockState().getValue(SailHub.FRONT);
        if (player.isCreative() && player.isShiftKeyDown() && assembly == null) {
            var example = SailAssembly.example(axis);
            for (var offset : example.parts().keySet()) {
                var pos = worldPosition.offset(offset);
                if (!level.isInWorldBounds(pos) || !level.isLoaded(pos) || !level.isEmptyBlock(pos)
                        || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos)) {
                    return Component.translatable("pyrion.sail.blocked", pos.toShortString());
                }
            }
            assembly = example;
            assembler = player.getUUID();
            sweep = null;
            angle = step = 0;
            sync();
            return Component.translatable("pyrion.sail.ready", example.sails(), example.load());
        }
        boolean assembling = assembly == null;
        var plan = assembling ? SailAssembly.scan(level, worldPosition, getBlockState().getValue(SailHub.FRONT)) : assembly;
        if (plan == null) return Component.translatable("pyrion.sail.invalid");
        for (var entry : plan.parts().entrySet()) {
            var pos = worldPosition.offset(entry.getKey());
            if (!level.isLoaded(pos) || !level.mayInteract(player, pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !(assembling ? level.getBlockState(pos).is(entry.getValue().getBlock()) : level.isEmptyBlock(pos))) {
                return Component.translatable("pyrion.sail.blocked", pos.toShortString());
            }
        }
        for (var entry : plan.parts().entrySet()) {
            var pos = worldPosition.offset(entry.getKey());
            level.setBlock(pos, assembling ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : entry.getValue(), 2 | 16);
        }
        assembly = assembling ? plan : null;
        assembler = assembling ? player.getUUID() : null;
        overloaded = false;
        sweep = null;
        blocked = null;
        collecting = false;
        mistPath = List.of();
        angle = step = 0;
        sync();
        for (var offset : plan.parts().keySet()) {
            var pos = worldPosition.offset(offset);
            level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
        }
        return assembling ? Component.translatable("pyrion.sail.ready", plan.sails(), plan.load()) : Component.translatable("pyrion.sail.edit");
    }

    Component inspect(ServerLevel server) {
        if (getBlockState().is(Pyrion.STILL.get())) return Component.literal(output.getFluidAmount() + " / 4000 mB");
        if (assembly == null) return Component.translatable("pyrion.sail.invalid");
        if (blocked != null) return level.isLoaded(blocked)
                ? Component.translatable("pyrion.sail.obstruction", blocked.toShortString())
                : Component.translatable("pyrion.sail.unloaded");
        var axis = getBlockState().getValue(SailHub.FRONT);
        if (step == 0) return Component.translatable(overloaded ? "pyrion.sail.overload" : "pyrion.sail.stopped", assembly.load());
        var still = receiver(axis, null);
        if (still == null) return Component.translatable("pyrion.sail.disconnected");
        if (still.output.getSpace() < SailRotor.BATCH) return Component.translatable("pyrion.sail.full");
        var intake = intake(server, axis);
        int cycles = Math.ceilDiv(BASIC_WORK * 8 * 4, intake.quarters);
        var report = Component.translatable("pyrion.sail.progress", assembly.sails(), intake.air,
                work * 100 / (SailRotor.BASIC_WORK * 8), SailRotor.BATCH)
                .append(Component.translatable("pyrion.sail.period", assembly.load(), Math.ceilDiv(cycles, 4)));
        if (intake.fruit) report.append(Component.translatable("pyrion.drift_bonus"));
        if (intake.wind >= 0) report.append(Component.translatable("pyrion.sail.wind", intake.wind));
        return report;
    }

    private record Intake(int air, boolean fruit, int wind, int quarters) {}

    private Intake intake(ServerLevel server, Direction axis) {
        int air = PyrionConcentration.at(server, worldPosition);
        int rate = Driftfruit.rate(server, worldPosition, air);
        int wind = SableBridge.windBonus(server, worldPosition, axis);
        boolean precision = getBlockState().is(Pyrion.PRECISION_HUB.get());
        int quarters = workQuarters(assembly.sails(), rate, precision);
        // Both bonuses use the local base concentration so neither amplifies the other.
        if (wind > 0) quarters += workQuarters(assembly.sails(), air, precision) * wind / 100;
        return new Intake(air, rate > air, wind, quarters);
    }

    // Quarter units keep odd concentrations exact even on the last tier.
    static int workQuarters(int sails, int rate, boolean precision) {
        int effective = 4 * Math.min(32, sails) + 2 * Math.clamp(sails - 32, 0, 32) + Math.max(0, sails - 64);
        return 5 * rate * effective * (precision ? 2 : 1);
    }

    private void creditBatch(ServerLevel server) {
        if (assembler == null) return;
        var player = server.getServer().getPlayerList().getPlayer(assembler);
        if (player == null) return;
        FieldJournal.record(player, FieldStudy.AIR, FieldStudy.APPLICATION);
        var flow = server.getServer().getAdvancements().get(Pyrion.id("highwood/flow"));
        if (flow == null) return;
        player.getAdvancements().award(flow, "produced");
        assembler = null;
    }

    // The optional route terminates at the actual inlet, including upper-half connections.
    private SailRotor receiver(Direction axis, List<BlockPos> route) {
        SailRotor full = null;
        var queue = new ArrayDeque<BlockPos>();
        var parent = new HashMap<BlockPos, BlockPos>();
        parent.put(worldPosition, worldPosition);
        for (var side : Direction.values()) if (side.getAxis() != axis.getAxis()) {
            var start = worldPosition.relative(side);
            queue.add(start);
            parent.put(start, worldPosition);
        }
        int visited = 0;
        while (!queue.isEmpty() && visited++ < 256) {
            var inlet = queue.remove();
            if (!level.isLoaded(inlet)) continue;
            var pos = inlet;
            var state = level.getBlockState(pos);
            if (state.is(Pyrion.STILL.get())) {
                if (!CondenserBlock.inlet(state)) continue;
                pos = CondenserBlock.root(inlet, state);
                if (!level.isLoaded(pos)) continue;
                state = level.getBlockState(pos);
            }
            if (state.is(Pyrion.STILL.get()) && level.getBlockEntity(pos) instanceof SailRotor still) {
                if (still.output.getSpace() >= SailRotor.BATCH) {
                    if (route != null) {
                        for (var point = inlet; !point.equals(worldPosition); point = parent.get(point)) {
                            route.add(point.subtract(worldPosition));
                        }
                        if (pos.equals(inlet)) route.addFirst(pos.above().subtract(worldPosition));
                        Collections.reverse(route);
                    }
                    return still;
                }
                full = still;
            }
            if (state.is(Pyrion.MIST.get())) {
                if (state.getValue(SailLink.LINKS) == SailLink.UNFITTED) level.scheduleTick(pos, Pyrion.MIST.get(), 1);
                for (var side : Direction.values()) {
                    var next = pos.relative(side);
                    if (parent.putIfAbsent(next, pos) == null) queue.add(next);
                }
            }
        }
        return route == null ? full : null;
    }

    private void receiveMist() {
        mistUntil = level.getGameTime() + 8;
        if (!collecting) {
            collecting = true;
            sync();
        }
    }

    private void export(BlockPos foot) {
        for (var side : Direction.values()) {
            if (output.isEmpty()) break;
            var pos = foot.relative(side);
            if (side == Direction.UP || !level.isLoaded(pos) || level.getBlockState(pos).is(Pyrion.STILL.get())) continue;
            var target = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side.getOpposite());
            if (target == null) continue;
            exporting = true;
            int sent;
            try { sent = target.fill(output.getFluid().copy(), IFluidHandler.FluidAction.EXECUTE); }
            finally { exporting = false; }
            if (sent > 0) output.drain(sent, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    void tick() {
        if (level.isClientSide && getBlockState().is(Pyrion.STILL.get())) {
            if (dropTicks > 0) dropTicks--;
            filterSpeed += ((collecting ? 1f : 0f) - filterSpeed) * .15f;
            filterAngle = (filterAngle + filterSpeed * 2.4f) % 360;
            return;
        }
        if (!level.isClientSide && step != 0 && sweep != null) {
            sweep.push(level, getBlockState().getValue(SailHub.FRONT), angle, step);
        }
        angle = (angle + step) % 360;
        if (!(level instanceof ServerLevel server) || (level.getGameTime() + worldPosition.asLong()) % 5 != 0) return;
        cycle(server);
    }

    void cycle(ServerLevel server) {
        if (isRemoved() || harvesting) return;
        if (getBlockState().is(Pyrion.STILL.get())) {
            if (collecting && level.getGameTime() > mistUntil) {
                collecting = false;
                sync();
            }
            export(worldPosition);
            if (getBlockState().getValue(CondenserBlock.CELL) == 1) {
                for (int i = 2; i <= 4 && !output.isEmpty(); i++) {
                    var foot = CondenserBlock.location(worldPosition, getBlockState().getValue(SailHub.FRONT), i);
                    if (level.isLoaded(foot) && level.getBlockState(foot) == getBlockState().setValue(CondenserBlock.CELL, i)) export(foot);
                }
            }
            return;
        }
        if (assembly == null) return;
        var axis = getBlockState().getValue(SailHub.FRONT);
        var input = worldPosition.relative(axis.getOpposite());
        float speed = 0;
        overloaded = false;
        if (level.isLoaded(input) && level.getBlockState(input).getBlock() instanceof DriveBlock
                && DriveBlock.feeds(level.getBlockState(input), axis.getAxis())) {
            var line = MechanicalDrive.scan(level, input);
            overloaded = line.overloaded();
            if (line.running()) speed = line.rpm() * .3f * axis.getAxisDirection().getStep();
        }
        if (sweep == null) sweep = new SailSweep(worldPosition, axis.getAxis(), assembly);
        blocked = speed == 0 ? null : sweep.obstruction(level);
        if (blocked != null) speed = 0;
        var route = new ArrayList<BlockPos>();
        var still = speed == 0 ? null : receiver(axis, route);
        if (speed != step || !route.equals(mistPath)) {
            step = speed;
            collecting = still != null;
            mistPath = List.copyOf(route);
            sync();
        }
        if (still == null) return;
        still.receiveMist();
        int previousDrop = work / SailRotor.BASIC_WORK;
        int earned = intake(server, axis).quarters + remainder;
        work += earned / 4;
        remainder = earned % 4;
        if (work / SailRotor.BASIC_WORK != previousDrop) {
            server.blockEvent(still.getBlockPos(), Pyrion.STILL.get(), SailHub.DROP, 0);
        }
        setChanged();
        if (work >= SailRotor.BASIC_WORK * 8) {
            work -= SailRotor.BASIC_WORK * 8;
            still.output.setFluid(new FluidStack(Pyrion.SOURCE.get(), still.output.getFluidAmount() + SailRotor.BATCH));
            still.sync();
            creditBatch(server);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Stored", output.getFluidAmount());
        tag.putInt("Work", work);
        tag.putInt("Remainder", remainder);
        if (assembler != null) tag.putUUID("Assembler", assembler);
        tag.putFloat("Angle", angle);
        if (assembly == null) return;
        tag.putLongArray("Spars", positions(Pyrion.SPAR.get().defaultBlockState()));
        for (var axis : Direction.Axis.values()) {
            tag.putLongArray("Cloth_" + axis, positions(Pyrion.CANVAS.get().defaultBlockState().setValue(SailCloth.AXIS, axis)));
        }
    }

    private long[] positions(BlockState state) {
        return assembly.parts().entrySet().stream().filter(e -> e.getValue().is(state.getBlock())
                        && e.getValue().getOptionalValue(SailCloth.AXIS).equals(state.getOptionalValue(SailCloth.AXIS)))
                .mapToLong(e -> e.getKey().asLong()).toArray();
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        angle = tag.getFloat("Angle");
        step = tag.getFloat("Step");
        collecting = tag.getBoolean("Collecting");
        mistPath = Arrays.stream(tag.getLongArray("MistPath")).mapToObj(BlockPos::of).toList();
        sweep = null;
        blocked = null;
        work = Math.clamp(tag.getInt("Work"), 0, BASIC_WORK * 8 - 1);
        remainder = Math.clamp(tag.getInt("Remainder"), 0, 3);
        assembler = tag.hasUUID("Assembler") ? tag.getUUID("Assembler") : null;
        int stored = Math.clamp(tag.getInt("Stored"), 0, 4000);
        output.setFluid(stored == 0 ? FluidStack.EMPTY : new FluidStack(Pyrion.SOURCE.get(), stored));
        var parts = new HashMap<BlockPos, BlockState>();
        for (long pos : tag.getLongArray("Spars")) parts.put(BlockPos.of(pos), Pyrion.SPAR.get().defaultBlockState());
        int spars = parts.size();
        for (var axis : Direction.Axis.values()) {
            for (long pos : tag.getLongArray("Cloth_" + axis)) {
                parts.put(BlockPos.of(pos), Pyrion.CANVAS.get().defaultBlockState().setValue(SailCloth.AXIS, axis));
            }
        }
        assembly = parts.size() == spars ? null : new SailAssembly(Map.copyOf(parts), parts.size() - spars);

    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveWithoutMetadata(registries);
        tag.remove("Assembler");
        tag.putFloat("Step", step);
        tag.putBoolean("Collecting", collecting);
        tag.putLongArray("MistPath", mistPath.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
