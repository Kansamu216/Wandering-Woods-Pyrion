package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Authoritative work counter plus a compact, read-only client clock. */
abstract class WorkshopMachine extends BlockEntity {
    protected int progress;
    private int goal;
    private double rate;
    private long batch;
    private long lastTick = Long.MIN_VALUE;
    private WorkView view = WorkView.IDLE;

    // Client-side clutch pose. Only shaft travel can take up a mismatch after reconnecting.
    private float inputDegrees;
    private float lastShaftDegrees;
    private float phaseError;
    private boolean sampled, detached;
    private WorkshopCadence cadence;

    final float trackExternal(double time, float seed, float rpm) {
        if (!Float.isFinite(seed) || !Float.isFinite(rpm) || rpm == 0) return holdInput();
        if (cadence == null) {
            cadence = new WorkshopCadence(time, sampled ? inputDegrees : seed, rpm);
            sampled = true;
            detached = false;
        }
        inputDegrees = cadence.sample(time, rpm);
        return inputDegrees;
    }

    final boolean inputConnected() {
        return sampled && !detached;
    }

    final float holdInput() {
        cadence = null;
        detached = sampled;
        return inputDegrees;
    }

    final float trackInput(float degrees) {
        if (!Float.isFinite(degrees)) return holdInput();
        if (cadence != null) holdInput();
        if (detached) {
            phaseError = net.minecraft.util.Mth.wrapDegrees(inputDegrees - degrees);
            detached = false;
        } else if (phaseError != 0) {
            // Keep at least half of each signed step, including when the drive reverses mid-engagement.
            float travel = Math.abs(net.minecraft.util.Mth.wrapDegrees(degrees - lastShaftDegrees));
            float limit = travel * .5f;
            phaseError -= Math.clamp(phaseError, -limit, limit);
        }
        lastShaftDegrees = degrees;
        sampled = true;
        inputDegrees = degrees + phaseError;
        return inputDegrees;
    }

    WorkshopMachine(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Called once after checking inputs, heat and output space. Carry fractional batch work. */
    protected final boolean advance(int speed, int duration) {
        progress += speed;
        setChanged();
        if (progress < duration) return false;
        progress -= duration;
        batch++;
        return true;
    }

    protected final void publish(int duration, int speed) {
        publish(duration, speed, progress);
    }

    protected final void publish(int duration, double speed, double completed) {
        long now = level.getGameTime();
        int nextGoal = Math.max(duration, 1);
        double predicted = view.work() + (now - view.sampledAt()) * view.rate();
        boolean changed = goal != nextGoal || rate != speed || view.batch() != batch
                || Math.abs(completed - predicted) > 1.0e-7 || (speed > 0 && now != lastTick + 1);
        lastTick = now;
        goal = nextGoal;
        rate = speed;
        if (!changed) return;
        view = new WorkView(batch, completed, goal, rate, now);
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    final int animationDuration() { return view.goal(); }
    final boolean working() { return view.rate() > 0; }

    final float animationPhase(float partialTick) {
        return view.fraction(level.getGameTime(), partialTick);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return view.save();
    }

    @Override public final ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        view = WorkView.read(tag);
    }

    @Override public final void onDataPacket(net.minecraft.network.Connection connection,
            ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        boolean wasWorking = working();
        long previousBatch = view.batch();
        handleUpdateTag(packet.getTag(), registries);
        if (level != null && level.isClientSide && !wasWorking && working()) WorkshopAudio.started(this);
        if (level != null && level.isClientSide && view.batch() > previousBatch) {
            if (this instanceof Kiln) WorkshopAudio.accent(level, worldPosition, PyrionSounds.WORKSHOP_POUR.get(), .47f, 12);
            if (this instanceof SteelFurnace) WorkshopAudio.accent(level, worldPosition, PyrionSounds.WORKSHOP_TEMPER.get(), .52f, 14);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("Batch", batch);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        batch = tag.getLong("Batch");
        goal = 0;
        rate = 0;
        view = WorkView.IDLE;
        lastTick = Long.MIN_VALUE;
    }
}
