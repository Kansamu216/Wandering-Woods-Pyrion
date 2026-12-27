package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import net.minecraftforge.network.NetworkHooks;

/** Server-authoritative menu shared by the workshop machines. */
public final class WorkshopMachineMenu extends AbstractContainerMenu {

    private final BlockPos machinePos;
    private final ItemStackHandler machineInventory;
    private final BlockEntity machineEntity;
    private final boolean brewPot;
    private int clientProgress;
    private int clientDuration = 1;
    private int clientWater;

    public WorkshopMachineMenu(int containerId, Inventory playerInventory, BlockEntity machineEntity) {
        super(PyrionForgeMachineRegistries.WORKSHOP_MACHINE_MENU, containerId);
        this.machineEntity = machineEntity;
        this.machinePos = machineEntity.getBlockPos().immutable();
        this.machineInventory = inventoryOf(machineEntity);
        this.brewPot = machineEntity instanceof BrewPotBlockEntity;
        addMachineSlots();
        addPlayerInventory(playerInventory);
        addDataSlots();
    }

    public WorkshopMachineMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data) {
        this(containerId, playerInventory, blockEntityAt(playerInventory, data.readBlockPos()));
    }

    private WorkshopMachineMenu(int containerId, Inventory playerInventory, BlockPos position) {
        this(containerId, playerInventory, blockEntityAt(playerInventory, position));
    }

    private static BlockEntity blockEntityAt(Inventory inventory, BlockPos position) {
        BlockEntity blockEntity = inventory.player.level().getBlockEntity(position);
        if (blockEntity instanceof WorkshopMachine || blockEntity instanceof BrewPotBlockEntity) {
            return blockEntity;
        }
        throw new IllegalStateException("No workshop machine at " + position);
    }

    private static ItemStackHandler inventoryOf(BlockEntity blockEntity) {
        if (blockEntity instanceof WorkshopMachine machine) {
            return machine.inventory();
        }
        if (blockEntity instanceof BrewPotBlockEntity brewPotBlockEntity) {
            return brewPotBlockEntity.inventory();
        }
        throw new IllegalArgumentException("Unsupported workshop menu block entity " + blockEntity);
    }

    public static void open(Player player, BlockEntity machineEntity, Component title) {
        SimpleMenuProvider provider = new SimpleMenuProvider(
                (containerId, inventory, ignoredPlayer) ->
                        new WorkshopMachineMenu(containerId, inventory, machineEntity),
                title);
        if (player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, provider, buffer -> buffer.writeBlockPos(machineEntity.getBlockPos()));
        } else {
            player.openMenu(provider);
        }
    }

    public BlockPos getMachinePos() {
        return machinePos;
    }

    public boolean isBrewPot() {
        return brewPot;
    }

    public int getProgress() {
        if (isServerSide()) {
            if (machineEntity instanceof WorkshopMachine machine) {
                return machine.progress();
            }
            if (machineEntity instanceof BrewPotBlockEntity machine) {
                return machine.progress();
            }
        }
        return clientProgress;
    }

    public int getDuration() {
        if (isServerSide()) {
            if (machineEntity instanceof WorkshopMachine machine) {
                return machine.duration();
            }
            if (machineEntity instanceof BrewPotBlockEntity) {
                return BrewPotBlockEntity.BREW_TIME;
            }
        }
        return clientDuration;
    }

    public int getWaterAmount() {
        if (isServerSide() && machineEntity instanceof BrewPotBlockEntity machine) {
            return machine.waterAmount();
        }
        return clientWater;
    }

    private boolean isServerSide() {
        return machineEntity.getLevel() != null && !machineEntity.getLevel().isClientSide;
    }

    public int getWaterCapacity() {
        return BrewPotBlockEntity.WATER_CAPACITY;
    }

    public Component getStatus() {
        if (machineEntity instanceof WorkshopMachine machine) {
            return machine.status();
        }
        if (machineEntity instanceof BrewPotBlockEntity machine) {
            return machine.status();
        }
        return Component.empty();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity current = player.level().getBlockEntity(machinePos);
        return (current instanceof WorkshopMachine || current instanceof BrewPotBlockEntity)
                && player.distanceToSqr(
                machinePos.getX() + 0.5D,
                machinePos.getY() + 0.5D,
                machinePos.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size()) {
            return ItemStack.EMPTY;
        }

        net.minecraft.world.inventory.Slot sourceSlot = slots.get(slotIndex);
        ItemStack sourceStack = sourceSlot.getItem();
        if (sourceStack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack moved = sourceStack.copy();

        int playerStart = machineInventory.getSlots();
        if (slotIndex < playerStart) {
            if (!moveItemStackTo(sourceStack, playerStart, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Vanilla's stack merge pass can bypass mayPlace. Never include the output.
            if (!moveItemStackTo(sourceStack, 0, WorkshopMachine.OUTPUT, false)
                    && (playerStart <= WorkshopMachine.OUTPUT + 1
                    || !moveItemStackTo(sourceStack, WorkshopMachine.OUTPUT + 1, playerStart, false))) {
                return ItemStack.EMPTY;
            }
        }

        if (sourceStack.isEmpty()) {
            sourceSlot.set(ItemStack.EMPTY);
        } else {
            sourceSlot.setChanged();
        }
        return moved;
    }

    public int inventoryOffset() {
        return machineEntity instanceof AssemblyTableBlockEntity ? 36 : 0;
    }

    private void addMachineSlots() {
        if (machineEntity instanceof AssemblyTableBlockEntity) {
            addSlot(new SlotItemHandler(machineInventory, WorkshopMachine.INPUT, 24, 38));
            addSlot(new SlotItemHandler(machineInventory, WorkshopMachine.AUXILIARY, 62, 20));
            addSlot(new SlotItemHandler(machineInventory, WorkshopMachine.OUTPUT, 136, 38));
            for (int cell = 1; cell < AssemblyTableBlockEntity.MATERIAL_COUNT; cell++) {
                addSlot(new SlotItemHandler(machineInventory, AssemblyTableBlockEntity.materialSlot(cell),
                        62 + 18 * (cell % 3), 20 + 18 * (cell / 3)));
            }
            return;
        }
        boolean forging = machineEntity instanceof ForgingTableBlockEntity;
        addSlot(new SlotItemHandler(machineInventory, WorkshopMachine.INPUT, 44, 20));
        addSlot(new SlotItemHandler(machineInventory, WorkshopMachine.AUXILIARY, forging ? 62 : 80, 20));
        addSlot(new SlotItemHandler(machineInventory, WorkshopMachine.OUTPUT, 116, 20));
        if (forging) {
            addSlot(new SlotItemHandler(machineInventory, ForgingTableBlockEntity.THIRD, 80, 20));
            addSlot(new SlotItemHandler(machineInventory, ForgingTableBlockEntity.FOURTH, 98, 20));
        }
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new net.minecraft.world.inventory.Slot(
                        inventory,
                        column + row * 9 + 9,
                        8 + column * 18,
                        72 + inventoryOffset() + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new net.minecraft.world.inventory.Slot(inventory, column, 8 + column * 18, 130 + inventoryOffset()));
        }
    }

    private void addDataSlots() {
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                if (machineEntity instanceof WorkshopMachine machine) {
                    return machine.progress();
                }
                if (machineEntity instanceof BrewPotBlockEntity machine) {
                    return machine.progress();
                }
                return clientProgress;
            }

            @Override
            public void set(int value) {
                clientProgress = value;
            }
        });
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                if (machineEntity instanceof WorkshopMachine machine) {
                    return machine.duration();
                }
                if (machineEntity instanceof BrewPotBlockEntity) {
                    return BrewPotBlockEntity.BREW_TIME;
                }
                return clientDuration;
            }

            @Override
            public void set(int value) {
                clientDuration = Math.max(1, value);
            }
        });
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return machineEntity instanceof BrewPotBlockEntity machine
                        ? machine.waterAmount()
                        : 0;
            }

            @Override
            public void set(int value) {
                clientWater = Math.max(0, value);
            }
        });
    }
}
