package dev.kansamu.pyrion.forge.machine;

import net.minecraft.core.Direction;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * Sided capability adapters shared by the workshop machines.
 * Items enter through non-bottom faces and leave through the bottom face.
 * Fluids use the same fill/drain routing.
 */
final class MachinePorts {
    private MachinePorts() {
    }

    static IItemHandler itemPort(IItemHandler delegate, Direction side, int outputSlot) {
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return delegate.getSlots();
            }

            @Override
            public net.minecraft.world.item.ItemStack getStackInSlot(int slot) {
                return delegate.getStackInSlot(slot);
            }

            @Override
            public net.minecraft.world.item.ItemStack insertItem(
                    int slot, net.minecraft.world.item.ItemStack stack, boolean simulate) {
                if (side == Direction.DOWN || slot == outputSlot) {
                    return stack;
                }
                return delegate.insertItem(slot, stack, simulate);
            }

            @Override
            public net.minecraft.world.item.ItemStack extractItem(
                    int slot, int amount, boolean simulate) {
                if (side != Direction.DOWN || slot != outputSlot) {
                    return net.minecraft.world.item.ItemStack.EMPTY;
                }
                return delegate.extractItem(slot, amount, simulate);
            }

            @Override
            public int getSlotLimit(int slot) {
                return delegate.getSlotLimit(slot);
            }

            @Override
            public boolean isItemValid(
                    int slot, net.minecraft.world.item.ItemStack stack) {
                return side != Direction.DOWN
                        && slot != outputSlot
                        && delegate.isItemValid(slot, stack);
            }
        };
    }

    static IFluidHandler fluidPort(IFluidHandler delegate, Direction side) {
        return new IFluidHandler() {
            @Override
            public int getTanks() {
                return delegate.getTanks();
            }

            @Override
            public FluidStack getFluidInTank(int tank) {
                return delegate.getFluidInTank(tank);
            }

            @Override
            public int getTankCapacity(int tank) {
                return delegate.getTankCapacity(tank);
            }

            @Override
            public boolean isFluidValid(int tank, FluidStack stack) {
                return side != Direction.DOWN && delegate.isFluidValid(tank, stack);
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return side == Direction.DOWN ? 0 : delegate.fill(resource, action);
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                return side == Direction.DOWN
                        ? delegate.drain(resource, action)
                        : FluidStack.EMPTY;
            }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                return side == Direction.DOWN
                        ? delegate.drain(maxDrain, action)
                        : FluidStack.EMPTY;
            }
        };
    }
}
