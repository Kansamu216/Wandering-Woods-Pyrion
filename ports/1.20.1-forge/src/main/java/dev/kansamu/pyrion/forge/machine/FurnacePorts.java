package dev.kansamu.pyrion.forge.machine;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;

import static dev.kansamu.pyrion.forge.machine.SteelFurnaceBlock.*;

/** Bind a cached Forge capability to the original port and controller. */
public final class FurnacePorts {
    static final int HATCH = 13;
    static final int TRAY = CORE;
    private final SteelFurnaceBlockEntity port;
    private SteelFurnaceBlockEntity owner;
    private LazyOptional<IItemHandler> items = LazyOptional.empty();
    private LazyOptional<IFluidHandler> fluids = LazyOptional.empty();

    FurnacePorts(SteelFurnaceBlockEntity port) {
        this.port = port;
    }

    public static LazyOptional<IItemHandler> items(BlockEntity entity, Direction side) {
        return entity.getCapability(ForgeCapabilities.ITEM_HANDLER, side);
    }

    void invalidate() {
        owner = null;
        items.invalidate();
        fluids.invalidate();
        items = LazyOptional.empty();
        fluids = LazyOptional.empty();
    }

    private SteelFurnaceBlockEntity controller() {
        var level = port.getLevel();
        var pos = port.getBlockPos();
        if (port.isRemoved() || level == null || !level.isLoaded(pos) || level.getBlockEntity(pos) != port) return null;
        return machine(level, pos, port.getBlockState());
    }

    <T> LazyOptional<T> capability(Capability<T> cap, Direction side) {
        var state = port.getBlockState();
        int cell = state.getValue(CELL);
        var front = state.getValue(FACING);
        boolean feed = cell == HATCH && (side == null || side == Direction.UP || side == front);
        boolean take = cell == TRAY && (side == null || side == Direction.DOWN || side == front);
        boolean fill = cell == PORT && (side == null || side == front.getClockWise());
        if (cap == ForgeCapabilities.ITEM_HANDLER ? !feed && !take : !fill) return LazyOptional.empty();
        var furnace = controller();
        if (owner != furnace) {
            invalidate();
            owner = furnace;
        }
        if (furnace == null) return LazyOptional.empty();
        if (fill) {
            if (!fluids.isPresent()) fluids = LazyOptional.of(() -> new Inlet(furnace));
            return fluids.cast();
        }
        if (!items.isPresent()) items = LazyOptional.of(() -> new Items(furnace, feed));
        return items.cast();
    }

    private final class Items implements IItemHandler {
        private final SteelFurnaceBlockEntity core;
        private final boolean input;

        Items(SteelFurnaceBlockEntity core, boolean input) {
            this.core = core;
            this.input = input;
        }

        private boolean live() { return core == owner && controller() == core; }
        @Override public int getSlots() { return core.inventory().getSlots(); }
        @Override public int getSlotLimit(int slot) { return core.inventory().getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return input && live() && core.inventory().isItemValid(slot, stack);
        }
        @Override public ItemStack getStackInSlot(int slot) {
            return live() && input == (slot != WorkshopMachine.OUTPUT) ? core.getItem(slot) : ItemStack.EMPTY;
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? core.inventory().insertItem(slot, stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return !input && slot == WorkshopMachine.OUTPUT && live()
                    ? core.inventory().extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
    }

    private final class Inlet implements IFluidHandler {
        private final SteelFurnaceBlockEntity core;
        Inlet(SteelFurnaceBlockEntity core) { this.core = core; }
        private boolean live() { return core == owner && controller() == core && core.inletReady(); }
        @Override public int getTanks() { return 1; }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? core.fluidCapacity() : 0; }
        @Override public FluidStack getFluidInTank(int tank) {
            return tank == 0 && live() ? core.fluid() : FluidStack.EMPTY;
        }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && live() && core.fluidHandler().isFluidValid(tank, stack);
        }
        @Override public int fill(FluidStack stack, FluidAction action) {
            return live() ? core.fillFuel(stack, action) : 0;
        }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
    }
}
