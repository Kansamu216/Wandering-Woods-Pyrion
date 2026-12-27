package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeCapabilities;
import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;

/** Persisted, capability-backed fluid pipe with local neighbor transfer. */
public final class PyrionPipeBlockEntity extends BlockEntity {
    public static final int CAPACITY = 1_000;
    private static final int TRANSFER_PER_TICK = 250;
    private static final String FLUID_TAG = "Fluid";

    private final FluidTank tank = new FluidTank(
            CAPACITY,
            stack -> PyrionForgeCapabilities.isAcceptedFluid(stack.getFluid())) {
        @Override
        protected void onContentsChanged() {
            setChangedAndSync();
        }
    };
    private LazyOptional<IFluidHandler> fluidHandler = LazyOptional.of(() -> tank);

    public PyrionPipeBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeMachineRegistries.PYRION_PIPE_BLOCK_ENTITY, pos, state);
    }

    public int fluidAmount() {
        return tank.getFluidAmount();
    }

    public FluidStack fluid() {
        return tank.getFluid().copy();
    }

    public static void serverTick(
            Level level, BlockPos pos, BlockState state, PyrionPipeBlockEntity pipe) {
        if (level.isClientSide) {
            return;
        }
        pipe.transferOneStep(level, pos);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return fluidHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(FLUID_TAG, tank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(FLUID_TAG)) {
            tank.readFromNBT(tag.getCompound(FLUID_TAG));
        }
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidHandler.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        fluidHandler = LazyOptional.of(() -> tank);
    }

    private void transferOneStep(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockEntity neighbor = level.getBlockEntity(pos.relative(direction));
            if (neighbor == null) {
                continue;
            }
            IFluidHandler handler = neighbor.getCapability(
                    ForgeCapabilities.FLUID_HANDLER,
                    direction.getOpposite()).orElse(null);
            if (handler == null) {
                continue;
            }
            if (!tank.isEmpty()) {
                FluidStack offered = new FluidStack(
                        tank.getFluid(),
                        Math.min(TRANSFER_PER_TICK, tank.getFluidAmount()));
                int accepted = handler.fill(offered, IFluidHandler.FluidAction.SIMULATE);
                if (accepted > 0) {
                    FluidStack moved = tank.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
                    handler.fill(moved, IFluidHandler.FluidAction.EXECUTE);
                    return;
                }
            } else {
                FluidStack offered = handler.drain(
                        TRANSFER_PER_TICK, IFluidHandler.FluidAction.SIMULATE);
                if (!offered.isEmpty() && PyrionForgeCapabilities.isAcceptedFluid(offered.getFluid())) {
                    int accepted = tank.fill(offered, IFluidHandler.FluidAction.SIMULATE);
                    if (accepted > 0) {
                        FluidStack moved = handler.drain(
                                accepted, IFluidHandler.FluidAction.EXECUTE);
                        tank.fill(moved, IFluidHandler.FluidAction.EXECUTE);
                        return;
                    }
                }
            }
        }
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }
}
