package dev.kansamu.pyrion;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

final class TankMenu extends AbstractContainerMenu {
    private final Tank tank;
    private final SimpleContainerData levels = new SimpleContainerData(4);

    TankMenu(int id, Inventory inventory) {
        this(id, (Tank) null);
    }

    TankMenu(int id, Tank tank) {
        super(Pyrion.TANK_MENU.get(), id);
        this.tank = tank;
        refresh();
        addDataSlots(levels);
    }

    private void refresh() {
        if (tank == null || tank.isRemoved()) return;
        var group = Tank.members(tank);
        int amount = Tank.totalAmount(group);
        // Send two bounded words so signed 16-bit menu data covers all 216,000 mB.
        levels.set(0, amount % Tank.UNIT);
        levels.set(1, amount / Tank.UNIT);
        levels.set(2, group.size());
        levels.set(3, Tank.reserve(group));
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    int amount() { return levels.get(1) * Tank.UNIT + levels.get(0); }
    int capacity() { return levels.get(2) * Tank.UNIT; }
    int reserve() { return levels.get(3); }

    @Override public boolean stillValid(Player player) {
        return tank == null || (!tank.isRemoved() && Container.stillValidBlockEntity(tank, player));
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
