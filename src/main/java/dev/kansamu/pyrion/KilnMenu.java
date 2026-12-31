package dev.kansamu.pyrion;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class KilnMenu extends AbstractContainerMenu {
    private final Container machine;
    private final ContainerData data;

    KilnMenu(int id, Inventory player) {
        this(id, player, new SimpleContainer(2), new SimpleContainerData(3));
    }

    KilnMenu(int id, Inventory player, Container machine, ContainerData data) {
        super(Pyrion.KILN_MENU.get(), id);
        this.machine = machine;
        this.data = data;
        addSlot(new Slot(machine, 0, 28, 53) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(Pyrion.CRYSTAL.get()); }
        });
        addSlot(new Slot(machine, 1, 70, 53) {
            @Override public boolean mayPlace(ItemStack stack) { return Kiln.burnTime(stack) > 0; }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(player, 9 + row * 9 + col, 22 + col * 18, 133 + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(player, col, 22 + col * 18, 191));
        addDataSlots(data);
    }

    int progress() { return data.get(0); }
    int status() { return data.get(1); }
    int buffered() { return data.get(2); }

    @Override public boolean stillValid(Player player) { return machine.stillValid(player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (index < 2) {
            moved = moveItemStackTo(stack, 2, slots.size(), true);
        } else {
            // Vanilla merges into occupied slots without checking mayPlace, including spent fuel buckets.
            moved = false;
            for (int input = 0; input < 2 && !stack.isEmpty(); input++) {
                if (getSlot(input).mayPlace(stack)) moved |= moveItemStackTo(stack, input, input + 1, false);
            }
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
