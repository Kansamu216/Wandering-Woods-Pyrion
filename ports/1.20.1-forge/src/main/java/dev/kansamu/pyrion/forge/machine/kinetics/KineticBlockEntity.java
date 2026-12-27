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
    private static final String MANUAL_TICKS = "ManualTicks";
    private static final String WORK = "Work";
    private static final String BATCHES = "Batches";
    private static final String POWERED = "Powered";

    private int speed;
    private int angle;
    private int manualTicks;
    private int work;
    private int batches;
    private boolean powered;

    public KineticBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeMachineRegistries.KINETIC_BLOCK_ENTITY, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, KineticBlockEntity ignored) {
        KineticNetwork.tick(level, pos);
    }

    public void crank() {
        manualTicks = Math.max(manualTicks, 40);
        setChanged();
    }

    void applyMotion(int newSpeed, boolean isPowered) {
        speed = newSpeed;
        powered = isPowered;
        if (newSpeed != 0) {
            angle = Math.floorMod(angle + newSpeed, 360);
            if (blockKind() == KineticBlock.Kind.SAIL_HUB) {
                work += Math.abs(newSpeed);
                if (work >= 128) {
                    work -= 128;
                    batches++;
                }
            }
        }
        if (manualTicks > 0) {
            manualTicks--;
        }
        setChanged();
    }

    KineticBlock.Kind blockKind() {
        return ((KineticBlock) getBlockState().getBlock()).kind();
    }

    int manualTicks() {
        return manualTicks;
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
        return powered;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(SPEED, speed);
        tag.putInt(ANGLE, angle);
        tag.putInt(MANUAL_TICKS, manualTicks);
        tag.putInt(WORK, work);
        tag.putInt(BATCHES, batches);
        tag.putBoolean(POWERED, powered);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        speed = tag.getInt(SPEED);
        angle = tag.getInt(ANGLE);
        manualTicks = tag.getInt(MANUAL_TICKS);
        work = tag.getInt(WORK);
        batches = tag.getInt(BATCHES);
        powered = tag.getBoolean(POWERED);
    }
}
