package dev.kansamu.pyrion;

import java.util.function.Consumer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;

final class AssemblyMenu extends AbstractContainerMenu {
    static final int OUTPUT = EquipmentAssembly.OUTPUT, PREVIEW = EquipmentAssembly.PREVIEW;
    static final int RETURN = EquipmentAssembly.RETURN;
    private final Player owner;
    private final Container items;
    private final ContainerData data;
    private final Consumer<EquipmentAssembly.Operation> start;

    AssemblyMenu(int id, Inventory inv) {
        this(id, inv, new SimpleContainer(RETURN + 1), new SimpleContainerData(5), operation -> {});
    }

    AssemblyMenu(int id, Inventory inv, Container items, ContainerData data, Consumer<EquipmentAssembly.Operation> start) {
        super(Pyrion.ASSEMBLY_MENU.get(), id);
        owner = inv.player;
        this.items = items;
        this.data = data;
        this.start = start;
        addInput(0, 20, 48);
        for (int i = 0; i < 9; i++) addInput(i + 1, 51 + i % 3 * 18, 30 + i / 3 * 18);
        addSlot(new Slot(items, OUTPUT, 118, 45) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return state() == 5; }
        });
        // Keep a synchronized stack for tooltips without exposing a clickable copy of the product.
        addSlot(new Slot(items, PREVIEW, 118, 45) {
            @Override public boolean isActive() { return false; }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        });
        addSlot(new Slot(items, RETURN, 159, 45) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return !locked(); }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, 9 + row * 9 + col, 22 + col * 18, 133 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 22 + col * 18, 191));
        addDataSlots(data);
    }

    private void addInput(int input, int x, int y) {
        addSlot(new Slot(items, input, x, y) {
            @Override public boolean mayPlace(ItemStack stack) {
                var item = stack.getItem();
                boolean equipment = item instanceof ArmorItem || item instanceof TieredItem
                        || item instanceof ShieldItem || item instanceof ProjectileWeaponItem || item instanceof HuntingGear.Spear;
                return !locked() && (input == 0) == equipment && items.canPlaceItem(input, stack);
            }
            @Override public boolean mayPickup(Player player) { return !locked(); }
            @Override public int getMaxStackSize() { return input == 0 ? 1 : super.getMaxStackSize(); }
        });
    }

    int reading(int index) { return data.get(index); }
    int state() { return reading(3); }
    EquipmentAssembly.Operation operation() {
        return EquipmentAssembly.operation(getSlot(0).getItem(), getSlot(PREVIEW).getItem());
    }
    private boolean locked() { return state() == 3 || state() == 4; }

    @Override public boolean stillValid(Player player) {
        return player == owner && items.stillValid(player);
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        var operation = operation();
        if (id != operation.ordinal() || player.level().isClientSide || player.isSpectator() || !stillValid(player) || state() != 2) {
            return false;
        }
        start.accept(operation);
        broadcastChanges();
        return true;
    }

    @Override public void clicked(int slotId, int button, ClickType type, Player player) {
        // Creative clone clicks bypass Slot.mayPickup.
        if (slotId == PREVIEW || player.isSpectator() || !stillValid(player)) return;
        if (slotId >= 0 && slotId < OUTPUT && locked()) return;
        super.clicked(slotId, button, type, player);
    }

    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.index != PREVIEW && slot.mayPickup(owner);
    }

    @Override public boolean canDragTo(Slot slot) {
        return slot.index > RETURN || slot.index < OUTPUT && !locked();
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || index == PREVIEW || player.isSpectator() || !stillValid(player)) {
            return ItemStack.EMPTY;
        }
        Slot slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        // Machine reads can return snapshots. Commit every transfer through remove or safeInsert.
        if (index <= RETURN) {
            ItemStack remaining = original.copy();
            if (!moveItemStackTo(remaining, RETURN + 1, slots.size(), true)) return ItemStack.EMPTY;
            ItemStack taken = slot.remove(original.getCount() - remaining.getCount());
            slot.onTake(player, taken);
            return original;
        }
        for (int i = 0; i < OUTPUT && !stack.isEmpty(); i++) getSlot(i).safeInsert(stack);
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
