package dev.kansamu.pyrion;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Shared ingredients can arrive before the item that determines their position. */
final class ForgingFeed implements IItemHandler {
    private final ForgingTable table;
    private final WorkshopItems slots;

    ForgingFeed(ForgingTable table) {
        this.table = table;
        slots = new WorkshopItems(table, table.inventory, ForgingTable.OUTPUT);
    }

    @Override public int getSlots() { return slots.getSlots(); }
    @Override public int getSlotLimit(int slot) { return slots.getSlotLimit(slot); }
    @Override public ItemStack getStackInSlot(int slot) { return slots.getStackInSlot(slot); }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return slots.isItemValid(slot, stack) || rearrange(slot, stack) != null;
    }
    @Override public ItemStack extractItem(int slot, int count, boolean simulate) {
        return slots.extractItem(slot, count, simulate);
    }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        var remainder = slots.insertItem(slot, stack, simulate);
        if (remainder.getCount() != stack.getCount()) return remainder;
        var layout = rearrange(slot, stack);
        if (layout == null) return stack;
        if (!simulate) {
            // Notify once so observers never see a displaced stack in two slots.
            for (int i = 0; i < layout.length; i++) {
                table.inventory.getItems().set(i, layout[i] == null ? ItemStack.EMPTY : layout[i]);
            }
            table.inventory.setChanged();
        }
        return stack.copyWithCount(stack.getCount() - accepted(slot, stack));
    }

    private int accepted(int slot, ItemStack stack) {
        return Math.min(stack.getCount(), Math.min(stack.getMaxStackSize(), getSlotLimit(slot)));
    }

    private ItemStack[] rearrange(int slot, ItemStack stack) {
        if (slot < 0 || slot >= ForgingTable.OUTPUT || stack.isEmpty() || !table.canRearrange()) return null;
        var level = table.getLevel();
        var inventory = table.inventory;
        if (!inventory.getItem(slot).isEmpty() || !ForgingPlan.hasInputs(inventory)) return null;

        // Prefer an ordinary insert anywhere, especially a second plate in the same stack.
        for (int i = 0; i < ForgingTable.OUTPUT; i++) {
            var held = inventory.getItem(i);
            if (!held.isEmpty() && !ItemStack.isSameItemSameComponents(held, stack)) continue;
            if (ForgingPlan.canFeed(level, inventory, i, stack)) return null;
        }
        // Resin can be in slot 1 (garden) or 3 (core), a pearl in 0 or 2.
        // Only move whole stacks when all of them fit one ordered forge recipe.
        for (var holder : ForgingPlan.plans(level)) {
            var plan = holder.value();
            if (slot >= plan.inputs.size()) continue;
            for (int target = 0; target < plan.inputs.size(); target++) {
                if (!plan.allows(target, stack) || EquipmentAssembly.isEquipment(plan)) continue;
                var layout = new ItemStack[ForgingTable.OUTPUT];
                layout[target] = stack.copyWithCount(accepted(slot, stack));
                // Stacked insertion probes empty slots only. The probed slot may
                // receive the displaced material, e.g. resin when focus arrives.
                if (place(plan, layout, 0) && layout[slot] != null) return layout;
            }
        }
        return null;
    }

    private boolean place(ForgingPlan plan, ItemStack[] layout, int source) {
        if (source == layout.length) return true;
        var held = table.inventory.getItem(source);
        if (held.isEmpty()) return place(plan, layout, source + 1);
        for (int i = 0; i < plan.inputs.size(); i++) {
            if (layout[i] != null || !plan.allows(i, held)) continue;
            layout[i] = held;
            if (place(plan, layout, source + 1)) return true;
            layout[i] = null;
        }
        return false;
    }
}
