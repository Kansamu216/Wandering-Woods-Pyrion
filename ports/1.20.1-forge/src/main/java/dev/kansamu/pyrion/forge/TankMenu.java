package dev.kansamu.pyrion.forge;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public final class TankMenu extends AbstractContainerMenu {
    private final BlockPos tankPos;

    public TankMenu(int containerId, Inventory inventory, TankBlockEntity tank) {
        this(containerId, inventory, tank.getBlockPos());
    }

    public TankMenu(int containerId, Inventory inventory, FriendlyByteBuf data) {
        this(containerId, inventory, data.readBlockPos());
    }

    private TankMenu(int containerId, Inventory inventory, BlockPos tankPos) {
        super(PyrionForgeRegistries.TANK_MENU.get(), containerId);
        this.tankPos = tankPos.immutable();
    }

    public BlockPos getTankPos() {
        return tankPos;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(tankPos).is(PyrionForgeRegistries.TANK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }
}
