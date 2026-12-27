package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import java.util.EnumMap;

/** Persisted water and item inventory for the Forge 1.20.1 brew pot. */
public final class BrewPotBlockEntity extends BlockEntity {
    public static final int SOURCE = 0;
    public static final int CATALYST = 1;
    public static final int OUTPUT = 2;
    public static final int WATER_PER_BATCH = 250;
    public static final int BREW_TIME = 80;
    public static final int WATER_CAPACITY = 1000;

    private static final String INVENTORY_TAG = "Inventory";
    private static final String FLUID_TAG = "Fluid";
    private static final String PROGRESS_TAG = "Progress";
    private static final String COMPLETED_TAG = "CompletedBatches";

    private final ItemStackHandler inventory = new ItemStackHandler(3) {
        @Override
        protected void onContentsChanged(int slot) {
            markChangedAndSync();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return BrewPotBlockEntity.this.isItemValid(slot, stack);
        }
    };
    private final FluidTank waterTank = new FluidTank(
            WATER_CAPACITY,
            fluid -> fluid.getFluid() == net.minecraft.world.level.material.Fluids.WATER) {
        @Override
        protected void onContentsChanged() {
            markChangedAndSync();
        }
    };
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> inventory);
    private LazyOptional<IFluidHandler> fluidHandler = LazyOptional.of(() -> waterTank);
    private final EnumMap<Direction, LazyOptional<IItemHandler>> itemPorts =
            new EnumMap<>(Direction.class);
    private final EnumMap<Direction, LazyOptional<IFluidHandler>> fluidPorts =
            new EnumMap<>(Direction.class);
    private int progress;
    private int completedBatches;

    public BrewPotBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeMachineRegistries.BREW_POT_BLOCK_ENTITY, pos, state);
        for (Direction direction : Direction.values()) {
            itemPorts.put(direction, LazyOptional.of(
                    () -> MachinePorts.itemPort(inventory, direction, OUTPUT)));
            fluidPorts.put(direction, LazyOptional.of(
                    () -> MachinePorts.fluidPort(waterTank, direction)));
        }
    }

    public ItemStack getItem(int slot) {
        return inventory.getStackInSlot(slot);
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    public int waterAmount() {
        return waterTank.getFluidAmount();
    }

    public int progress() {
        return progress;
    }

    public int completedBatches() {
        return completedBatches;
    }

    public Component status() {
        if (canBrew(resolveProcessingPlan())) {
            return Component.literal("Brewing " + progress + "/" + BREW_TIME
                    + " | water " + waterAmount() + "/" + WATER_CAPACITY);
        }
        if (!getItem(OUTPUT).isEmpty()) {
            return Component.literal("Brew output ready");
        }
        return Component.literal("Needs Pyrion Crystal, Glowstone Dust and 250 water");
    }

    public boolean fillWaterBucket(Player player) {
        if (waterAmount() > WATER_CAPACITY - 1000) {
            return false;
        }
        int accepted = waterTank.fill(
                new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000),
                IFluidHandler.FluidAction.EXECUTE);
        if (accepted != 1000) {
            return false;
        }
        player.setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND,
                ItemUtils.createFilledResult(player.getMainHandItem(), player, new ItemStack(Items.BUCKET)));
        player.getInventory().setChanged();
        markChangedAndSync();
        return true;
    }

    public boolean insertFromPlayer(Player player) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return false;
        }
        int slot = held.is(PyrionForgeRegistries.PYRION_CRYSTAL.get())
                ? SOURCE
                : held.is(Items.GLOWSTONE_DUST) ? CATALYST : -1;
        if (slot < 0 || !isItemValid(slot, held)) {
            return false;
        }
        ItemStack remainder = inventory.insertItem(slot, held.copyWithCount(1), false);
        if (!remainder.isEmpty()) {
            return false;
        }
        held.shrink(1);
        player.getInventory().setChanged();
        markChangedAndSync();
        return true;
    }

    public boolean takeOutput(Player player) {
        ItemStack output = inventory.extractItem(OUTPUT, 1, false);
        if (output.isEmpty()) {
            return false;
        }
        if (!player.addItem(output)) {
            Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), output);
        }
        markChangedAndSync();
        return true;
    }

    public void dropContents() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(
                        level,
                        worldPosition.getX() + 0.5D,
                        worldPosition.getY() + 0.5D,
                        worldPosition.getZ() + 0.5D,
                        stack);
            }
        }
        inventory.setStackInSlot(SOURCE, ItemStack.EMPTY);
        inventory.setStackInSlot(CATALYST, ItemStack.EMPTY);
        inventory.setStackInSlot(OUTPUT, ItemStack.EMPTY);
        waterTank.setFluid(FluidStack.EMPTY);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BrewPotBlockEntity pot) {
        if (!level.isClientSide) {
            pot.tickServer();
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, net.minecraft.core.Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? itemHandler.cast() : itemPorts.get(side).cast();
        }
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return side == null ? fluidHandler.cast() : fluidPorts.get(side).cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(INVENTORY_TAG, inventory.serializeNBT());
        tag.put(FLUID_TAG, waterTank.writeToNBT(new CompoundTag()));
        tag.putInt(PROGRESS_TAG, progress);
        tag.putInt(COMPLETED_TAG, completedBatches);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(INVENTORY_TAG)) {
            inventory.deserializeNBT(tag.getCompound(INVENTORY_TAG));
        }
        if (tag.contains(FLUID_TAG)) {
            waterTank.readFromNBT(tag.getCompound(FLUID_TAG));
        }
        progress = Math.max(0, Math.min(BREW_TIME - 1, tag.getInt(PROGRESS_TAG)));
        completedBatches = Math.max(0, tag.getInt(COMPLETED_TAG));
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
        fluidHandler.invalidate();
        itemPorts.values().forEach(LazyOptional::invalidate);
        fluidPorts.values().forEach(LazyOptional::invalidate);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> inventory);
        fluidHandler = LazyOptional.of(() -> waterTank);
        for (Direction direction : Direction.values()) {
            itemPorts.put(direction, LazyOptional.of(
                    () -> MachinePorts.itemPort(inventory, direction, OUTPUT)));
            fluidPorts.put(direction, LazyOptional.of(
                    () -> MachinePorts.fluidPort(waterTank, direction)));
        }
    }

    private void tickServer() {
        WorkshopMachine.ProcessingPlan plan = resolveProcessingPlan();
        if (!canBrew(plan)) {
            if (progress != 0) {
                progress = 0;
                markChangedAndSync();
            }
            return;
        }
        progress++;
        if (progress < plan.duration()) {
            if (progress == 1 || progress % 10 == 0) {
                markChangedAndSync();
            } else {
                setChanged();
            }
            return;
        }

        inventory.extractItem(SOURCE, 1, false);
        inventory.extractItem(CATALYST, 1, false);
        waterTank.drain(plan.fluidCost(), IFluidHandler.FluidAction.EXECUTE);
        ItemStack output = inventory.getStackInSlot(OUTPUT);
        ItemStack product = plan.result();
        if (output.isEmpty()) {
            inventory.setStackInSlot(OUTPUT, product);
        } else {
            output.grow(product.getCount());
            inventory.setStackInSlot(OUTPUT, output);
        }
        progress = 0;
        completedBatches++;
        markChangedAndSync();
    }

    private WorkshopMachine.ProcessingPlan resolveProcessingPlan() {
        return new WorkshopMachine.ProcessingPlan(
                new ItemStack(PyrionForgeEquipmentRegistries.PYRION_INK),
                BREW_TIME,
                1,
                1,
                new FluidStack(net.minecraft.world.level.material.Fluids.WATER, WATER_PER_BATCH));
    }

    private boolean canBrew(WorkshopMachine.ProcessingPlan plan) {
        ItemStack output = getItem(OUTPUT);
        return getItem(SOURCE).is(PyrionForgeRegistries.PYRION_CRYSTAL.get())
                && getItem(CATALYST).is(Items.GLOWSTONE_DUST)
                && waterTank.getFluidAmount() >= plan.fluidCost().getAmount()
                && waterTank.getFluid().isFluidEqual(plan.fluidCost())
                && (output.isEmpty()
                || (ItemStack.isSameItemSameTags(output, plan.result())
                && output.getCount() + plan.result().getCount() <= output.getMaxStackSize()));
    }

    private boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case SOURCE -> stack.is(PyrionForgeRegistries.PYRION_CRYSTAL.get());
            case CATALYST -> stack.is(Items.GLOWSTONE_DUST);
            default -> false;
        };
    }

    private void markChangedAndSync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(
                    worldPosition,
                    getBlockState(),
                    getBlockState(),
                    Block.UPDATE_CLIENTS);
        }
    }
}
