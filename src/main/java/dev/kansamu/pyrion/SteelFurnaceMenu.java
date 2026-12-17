package dev.kansamu.pyrion;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class SteelFurnaceMenu extends AbstractContainerMenu {
    private final Container machine;
    private final ContainerData data;

    SteelFurnaceMenu(int id, Inventory player) {
        this(id, player, new SimpleContainer(3), new SimpleContainerData(3));
    }

    SteelFurnaceMenu(int id, Inventory player, Container machine, ContainerData data) {
        super(Pyrion.STEEL_FURNACE_MENU.get(), id);
        this.machine = machine;
        this.data = data;
        addSlot(new Slot(machine, SteelFurnace.IRON, 28, 53) {
            @Override public boolean mayPlace(ItemStack stack) { return SteelFurnace.canFeed(machine, SteelFurnace.IRON, stack); }
        });
        addSlot(new Slot(machine, SteelFurnace.COAL, 70, 53) {
            @Override public boolean mayPlace(ItemStack stack) { return SteelFurnace.canFeed(machine, SteelFurnace.COAL, stack); }
        });
        addSlot(new Slot(machine, SteelFurnace.OUTPUT, 159, 53) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(player, 9 + row * 9 + col, 22 + col * 18, 133 + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(player, col, 22 + col * 18, 191));
        addDataSlots(data);
    }

    int progress() { return data.get(0); }
    int fluid() { return data.get(1); }
    int status() { return data.get(2); }

    @Override public boolean stillValid(Player player) { return machine.stillValid(player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack moving = slot.getItem();
        ItemStack original = moving.copy();
        boolean moved = index < 3 ? moveItemStackTo(moving, 3, slots.size(), true) : moveItemStackTo(moving, 0, 2, false);
        if (!moved) return ItemStack.EMPTY;
        if (moving.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, moving);
        return original;
    }
}
