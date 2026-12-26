package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/** The shell routes each physical port to the single controller inventory. */
final class FurnacePorts {
    static final int HATCH = 13;
    static final int TRAY = 1;

    static IItemHandler items(Level level, BlockPos pos, BlockState state, Direction side) {
        int cell = state.getValue(SteelFurnaceBlock.CELL);
        Direction front = state.getValue(SteelFurnaceBlock.FACING);
        boolean feed = cell == HATCH && (side == null || side == Direction.UP || side == front);
        boolean take = cell == TRAY && (side == null || side == Direction.DOWN || side == front);
        if (!feed && !take) return null;
        BlockPos root = SteelFurnaceBlock.controller(pos, state);
        if (!level.isLoaded(root)) return null;
        BlockState controller = level.getBlockState(root);
        if (!controller.is(state.getBlock()) || controller.getValue(SteelFurnaceBlock.FACING) != front
                || controller.getValue(SteelFurnaceBlock.CELL) != TRAY) return null;
        var entity = level.getBlockEntity(root);
        WorkshopItems inventory;
        if (entity instanceof SteelFurnace furnace) inventory = furnace.automation;
        else if (entity instanceof Kiln kiln) inventory = kiln.automation;
        else return null;
        return new Port(level, pos.immutable(), state, root.immutable(), inventory, feed);
    }

    private record Port(Level level, BlockPos pos, BlockState original, BlockPos root,
                        WorkshopItems inventory, boolean input) implements IItemHandler {
        private boolean connected() {
            if (!level.isLoaded(pos) || !level.isLoaded(root)) return false;
            var core = level.getBlockState(root);
            if (!core.is(original.getBlock()) || core.getValue(SteelFurnaceBlock.CELL) != TRAY
                    || core.getValue(SteelFurnaceBlock.FACING) != original.getValue(SteelFurnaceBlock.FACING)) return false;
            var current = level.getBlockState(pos);
            return current.is(original.getBlock()) && current.getValue(SteelFurnaceBlock.FACING) == original.getValue(SteelFurnaceBlock.FACING)
                    && current.getValue(SteelFurnaceBlock.CELL).equals(original.getValue(SteelFurnaceBlock.CELL));
        }
        @Override public int getSlots() { return inventory.getSlots(); }
        @Override public int getSlotLimit(int slot) { return inventory.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return input && connected() && inventory.isItemValid(slot, stack);
        }
        @Override public ItemStack getStackInSlot(int slot) {
            if (!connected()) return ItemStack.EMPTY;
            var stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) return stack;
            return inventory.isItemValid(slot, stack) == input ? stack : ItemStack.EMPTY;
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return input && connected() ? inventory.insertItem(slot, stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return !input && connected() ? inventory.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
    }
}
