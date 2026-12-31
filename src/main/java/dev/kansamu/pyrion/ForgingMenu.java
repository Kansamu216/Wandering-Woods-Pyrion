package dev.kansamu.pyrion;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class ForgingMenu extends AbstractContainerMenu {
    private final Container machine;
    private final ContainerData data;
    private final Player owner;

    ForgingMenu(int id, Inventory player) {
        this(id, player, new SimpleContainer(5), new SimpleContainerData(ForgingTable.DATA_COUNT));
    }

    ForgingMenu(int id, Inventory player, Container machine, ContainerData data) {
        super(Pyrion.FORGING_MENU.get(), id);
        this.machine = machine;
        this.data = data;
        this.owner = player.player;
        for (int input = 0; input < ForgingTable.OUTPUT; input++) {
            int slot = input;
            addSlot(new Slot(machine, slot, 20 + slot * 23, 53) {
                @Override public boolean mayPlace(ItemStack stack) { return ForgingPlan.canFeed(player.player.level(), machine, slot, stack); }
            });
        }
        addSlot(new Slot(machine, ForgingTable.OUTPUT, 164, 53) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(player, 9 + row * 9 + col, 22 + col * 18, 133 + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(player, col, 22 + col * 18, 191));
        addDataSlots(data);
    }

    ForgingPlan preview(net.minecraft.world.level.Level level) {
        var holder = ForgingPlan.find(level, machine);
        return holder == null ? null : holder.value();
    }

    int reading(int index) { return data.get(index); }

    @Override public boolean stillValid(Player player) { return player == owner && machine.stillValid(player); }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (player.level().isClientSide || player.isSpectator() || !stillValid(player)
                || !ForgingTable.LIMITS.contains(id)) return false;
        data.set(ForgingTable.LIMIT, id);
        broadcastChanges();
        return true;
    }

    // Vanilla stack merging may skip Slot.mayPlace. Check compatibility before each merge.
    private boolean feedCompatibleSlots(ItemStack stack) {
        boolean moved = false;
        for (int input = 0; input < ForgingTable.OUTPUT && !stack.isEmpty(); input++) {
            if (getSlot(input).mayPlace(stack)) {
                moved |= moveItemStackTo(stack, input, input + 1, false);
            }
        }
        return moved;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index <= ForgingTable.OUTPUT
                ? moveItemStackTo(stack, ForgingTable.OUTPUT + 1, slots.size(), true)
                : feedCompatibleSlots(stack);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
