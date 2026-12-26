package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** Keep automation on the same inventory as the menu. Only finished items may leave. */
final class WorkshopItems implements IItemHandler {
    private final BlockEntity owner;
    private final Container inventory;
    private final InvWrapper slots;
    private final int output;

    WorkshopItems(BlockEntity owner, Container inventory, int output) {
        this.owner = owner;
        this.inventory = inventory;
        this.slots = new InvWrapper(inventory);
        this.output = output;
    }

    // Remember which shell cell supplied the interface, even when the controller stays in place.
    static IItemHandler forgePort(ForgingTable table, BlockPos pos, Direction front, int cell, WorkshopFace face) {
        return new ForgePort(table, pos.immutable(), front, cell, face);
    }

    private record ForgePort(ForgingTable table, BlockPos pos, Direction front, int cell, WorkshopFace face) implements IItemHandler {
        private boolean connected() {
            var level = table.getLevel();
            if (table.isRemoved() || level == null || !level.isLoaded(pos)) return false;
            var state = level.getBlockState(pos);
            return state.is(Pyrion.FORGING_TABLE.get()) && state.getValue(WorkshopFrame.CELL) == cell
                    && state.getValue(WorkshopFrame.FACING) == front && WorkshopFrame.machine(level, pos) == table;
        }

        @Override public int getSlots() { return table.automation.getSlots(); }
        @Override public int getSlotLimit(int slot) { return table.automation.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return face != WorkshopFace.PRODUCT && connected() && table.automation.isItemValid(slot, stack);
        }
        @Override public ItemStack getStackInSlot(int slot) {
            if (face == WorkshopFace.PRODUCT && slot != ForgingTable.OUTPUT
                    || face == WorkshopFace.FEED && slot == ForgingTable.OUTPUT) return ItemStack.EMPTY;
            return connected() ? table.automation.getStackInSlot(slot) : ItemStack.EMPTY;
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return face != WorkshopFace.PRODUCT && connected() ? table.automation.insertItem(slot, stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return face != WorkshopFace.FEED && connected() ? table.automation.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
    }

    @Override public int getSlots() { return slots.getSlots(); }
    @Override public int getSlotLimit(int slot) { return slots.getSlotLimit(slot); }
    @Override public ItemStack getStackInSlot(int slot) {
        return owner.isRemoved() ? ItemStack.EMPTY : slots.getStackInSlot(slot).copy();
    }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return !owner.isRemoved() && inventory.canPlaceItem(slot, stack);
    }
    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (owner instanceof ForgingTable && !ForgingPlan.canFeed(owner.getLevel(), inventory, slot, stack)) return stack;
        if (!isItemValid(slot, stack)) return stack;
        return slots.insertItem(slot, stack, simulate);
    }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (owner.isRemoved() || slot != output || amount <= 0) return ItemStack.EMPTY;
        // The kiln leaves empty fuel containers in the fuel slot.
        if (owner instanceof Kiln && Kiln.burnTime(inventory.getItem(slot)) > 0) return ItemStack.EMPTY;
        return slots.extractItem(slot, amount, simulate);
    }
}
