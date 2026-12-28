package dev.kansamu.pyrion.forge.machine.kinetics;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Stores the server-authoritative motion state for the five-block kinetic slice. */
public final class KineticBlockEntity extends BlockEntity {
    private static final String SPEED = "Speed";
    private static final String ANGLE = "Angle";
    private static final String WORK = "Work";
    private static final String BATCHES = "Batches";
    private static final String POWERED = "Powered";

    private int speed;
    private int angle;
    private long crankedUntil;
    private int spin;
    private long lastUpdate = Long.MIN_VALUE;
    private long lastMotion = Long.MIN_VALUE;
    private int work;
    private int batches;
    private boolean powered;

    public KineticBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeMachineRegistries.KINETIC_BLOCK_ENTITY, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, KineticBlockEntity unit) {
        if (!level.isClientSide && unit.lastUpdate != level.getGameTime()) KineticNetwork.update(level, pos);
    }

    public void crank() {
        crank(false);
    }

    public void crank(boolean reverse) {
        if (level == null || level.isClientSide || isRemoved() || blockKind() != KineticBlock.Kind.HAND_CRANK) return;
        spin = reverse ? -1 : 1;
        crankedUntil = level.getGameTime() + 10;
        KineticNetwork.update(level, worldPosition);
    }

    void applyMotion(long now, int newSpeed) {
        lastUpdate = now;
        boolean changed = speed != newSpeed || powered != (newSpeed != 0);
        speed = newSpeed;
        powered = newSpeed != 0;
        if (powered && lastMotion != now) {
            lastMotion = now;
            changed = true;
            angle = Math.floorMod(angle + newSpeed, 360);
            if (blockKind() == KineticBlock.Kind.SAIL_HUB) {
                work += Math.abs(newSpeed);
                if (work >= 128) {
                    work -= 128;
                    batches++;
                }
            }
        }
        if (changed) setChanged();
    }

    KineticBlock.Kind blockKind() {
        return ((KineticBlock) getBlockState().getBlock()).kind();
    }

    int crankDirection() {
        return level != null && level.getGameTime() < crankedUntil ? spin : 0;
    }

    public int speed() {
        return speed;
    }

    public int angle() {
        return angle;
    }

    public int work() {
        return work;
    }

    public int completedBatches() {
        return batches;
    }

    public boolean powered() {
        if (level != null && !level.isClientSide) {
            if (isRemoved() || !KineticNetwork.canOutput(level, worldPosition, getBlockState())) return false;
            // A furnace may tick before its axle or immediately after a topology change.
            KineticNetwork.update(level, worldPosition);
        }
        return powered;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(SPEED, speed);
        tag.putInt(ANGLE, angle);
        tag.putInt(WORK, work);
        tag.putInt(BATCHES, batches);
        tag.putBoolean(POWERED, powered);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        speed = tag.getInt(SPEED);
        angle = tag.getInt(ANGLE);
        crankedUntil = 0;
        spin = 0;
        lastUpdate = lastMotion = Long.MIN_VALUE;
        work = tag.getInt(WORK);
        batches = tag.getInt(BATCHES);
        powered = tag.getBoolean(POWERED);
    }
}
