package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.alchemy.WorkshopMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
            if (slot == SOURCE || slot == CATALYST) progress = 0;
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
    // Keep the existing three menu/automation slots. The rim and crystal are handled in-world.
    private ItemStack tool = ItemStack.EMPTY;
    private ItemStack crystals = ItemStack.EMPTY;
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
        if (canBrew(product())) {
            return Component.literal("Brewing " + progress + "/" + BREW_TIME
                    + " | water " + waterAmount() + "/" + WATER_CAPACITY);
        }
        if (!getItem(OUTPUT).isEmpty()) {
            return Component.literal("Brew output ready");
        }
        if (getItem(SOURCE).is(PyrionForgeRegistries.PYRION_CRYSTAL.get())) {
            return Component.literal("Needs Glowstone Dust and 250 water");
        }
        return Component.literal("Heat + 250 water | crystals " + crystals.getCount())
                .append(tool.isEmpty() ? Component.empty() : Component.literal(" | ").append(tool.getHoverName()));
    }

    public boolean fillWaterBucket(Player player) {
        if (!player.getMainHandItem().is(Items.WATER_BUCKET)) return false;
        return addWater(player, 1000, Items.BUCKET);
    }

    private boolean addWater(Player player, int amount, Item container) {
        if (waterAmount() > WATER_CAPACITY - amount) return false;
        int accepted = waterTank.fill(
                new FluidStack(net.minecraft.world.level.material.Fluids.WATER, amount),
                IFluidHandler.FluidAction.EXECUTE);
        if (accepted != amount) return false;
        player.setItemInHand(InteractionHand.MAIN_HAND,
                ItemUtils.createFilledResult(player.getMainHandItem(), player, new ItemStack(container)));
        player.getInventory().setChanged();
        markChangedAndSync();
        return true;
    }

    public boolean insertFromPlayer(Player player) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return false;
        }
        if (held.is(Items.POTION) && PotionUtils.getPotion(held) == Potions.WATER) {
            return addWater(player, WATER_PER_BATCH, Items.GLASS_BOTTLE);
        }
        if (held.is(PyrionForgeContentCoverageRegistries.ALEMBIC.get())) {
            if (!tool.isEmpty() || progress != 0) return false;
            tool = held.split(1);
            player.getInventory().setChanged();
            markChangedAndSync();
            return true;
        }
        ItemStack source = getItem(SOURCE);
        Item crystal = PyrionForgeRegistries.PYRION_CRYSTAL.get();
        ItemStack receiver = getItem(CATALYST);
        // Keep consecutive crystals together when a material receiver was offered between them.
        if (held.is(crystal) && !(source.is(crystal) && WorkshopMaterials.receiver(receiver))
                && ((!source.isEmpty() && !source.is(crystal)) || !tool.isEmpty()
                || !receiver.isEmpty() && !receiver.is(Items.GLOWSTONE_DUST))) {
            if (progress != 0 || crystals.getCount() >= 3 || !crystals.isEmpty() && !ItemStack.isSameItemSameTags(crystals, held)) {
                return false;
            }
            if (crystals.isEmpty()) crystals = held.split(1);
            else {
                crystals.grow(1);
                held.shrink(1);
            }
            player.getInventory().setChanged();
            markChangedAndSync();
            return true;
        }
        int slot = isItemValid(SOURCE, held) ? SOURCE : CATALYST;
        if (isSample(held) && isSample(source) && !source.is(held.getItem())) slot = CATALYST;
        if (!isItemValid(slot, held)) return false;
        // Reject mismatched material pairs before moving a staged crystal or taking the held item.
        ItemStack first = slot == SOURCE ? held : source;
        ItemStack second = slot == CATALYST ? held : receiver;
        if (!first.isEmpty() && !first.is(crystal) && !second.isEmpty()
                && (WorkshopMaterials.source(first) || WorkshopMaterials.receiver(second))
                && WorkshopMaterials.product(first, second) == null) return false;
        // A crystal offered first may also be the legacy ink input.
        if (slot == SOURCE && source.is(crystal) && !held.is(crystal)) {
            if (!crystals.isEmpty() || source.getCount() > 3 || getItem(CATALYST).is(Items.GLOWSTONE_DUST)) {
                return false;
            }
            crystals = inventory.extractItem(SOURCE, 3, false);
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

    public boolean liftAccessory(Player player) {
        if (!player.getMainHandItem().isEmpty() || crystals.isEmpty() && tool.isEmpty()) return false;
        if (!crystals.isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, crystals);
            crystals = ItemStack.EMPTY;
        } else {
            player.setItemInHand(InteractionHand.MAIN_HAND, tool);
            tool = ItemStack.EMPTY;
        }
        progress = 0;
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
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), tool);
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), crystals);
        tool = crystals = ItemStack.EMPTY;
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
        tag.put("RimTool", tool.save(new CompoundTag()));
        tag.put("BrewCrystals", crystals.save(new CompoundTag()));
        tag.put(INVENTORY_TAG, inventory.serializeNBT());
        tag.put(FLUID_TAG, waterTank.writeToNBT(new CompoundTag()));
        tag.putInt(PROGRESS_TAG, progress);
        tag.putInt(COMPLETED_TAG, completedBatches);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        tool = ItemStack.of(tag.getCompound("RimTool"));
        crystals = ItemStack.of(tag.getCompound("BrewCrystals"));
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
        Item result = product();
        if (!canBrew(result)) {
            if (progress != 0) {
                progress = 0;
                markChangedAndSync();
            }
            return;
        }
        progress++;
        if (progress < BREW_TIME) {
            if (progress == 1 || progress % 10 == 0) {
                markChangedAndSync();
            } else {
                setChanged();
            }
            return;
        }

        int count = portions(result);
        int produced = count * WorkshopMaterials.yieldCount(result);
        int bottles = result == PyrionForgeContentCoverageRegistries.ESSENCE_BUBBLE.get()
                ? 1 : WorkshopMaterials.returnedVials(getItem(SOURCE), getItem(CATALYST));
        if (result != PyrionForgeEquipmentRegistries.PYRION_INK) crystals.shrink(count);
        inventory.extractItem(SOURCE, count, false);
        inventory.extractItem(CATALYST, count, false);
        waterTank.drain(WATER_PER_BATCH * count, IFluidHandler.FluidAction.EXECUTE);
        if (bottles > 0) {
            ItemStack returns = new ItemStack(PyrionForgeRegistries.SEALED_VIAL.get(), bottles * count);
            if (getItem(SOURCE).isEmpty()) inventory.setStackInSlot(SOURCE, returns);
            else Containers.dropItemStack(level, worldPosition.getX() + .5, worldPosition.getY() + 1,
                    worldPosition.getZ() + .5, returns);
        }
        ItemStack output = getItem(OUTPUT);
        inventory.setStackInSlot(OUTPUT, output.isEmpty() ? new ItemStack(result, produced)
                : output.copyWithCount(output.getCount() + produced));
        progress = 0;
        completedBatches++;
        markChangedAndSync();
    }

    private static boolean isSample(ItemStack stack) {
        return stack.is(PyrionForgeContentCoverageRegistries.ESSENCE_TIDE.get())
                || stack.is(PyrionForgeContentCoverageRegistries.ESSENCE_FLOAT.get());
    }

    private Item product() {
        ItemStack source = getItem(SOURCE);
        ItemStack receiver = getItem(CATALYST);
        if (source.isEmpty() || receiver.isEmpty()) return null;
        if (source.is(PyrionForgeRegistries.PYRION_CRYSTAL.get()) && receiver.is(Items.GLOWSTONE_DUST)) {
            return PyrionForgeEquipmentRegistries.PYRION_INK;
        }
        if (isSample(source) && isSample(receiver) && !source.is(receiver.getItem())) {
            return PyrionForgeContentCoverageRegistries.ESSENCE_BUBBLE.get();
        }
        if (!receiver.is(PyrionForgeRegistries.SEALED_VIAL.get())) {
            return WorkshopMaterials.product(source, receiver);
        }
        if (tool.is(PyrionForgeContentCoverageRegistries.ALEMBIC.get())) {
            if (source.is(PyrionForgeRegistries.TIDE_PEARL.get())) return PyrionForgeContentCoverageRegistries.ESSENCE_TIDE.get();
            if (source.is(PyrionForgeExtendedRegistries.FRUIT_HUSK.get().asItem())) return PyrionForgeContentCoverageRegistries.ESSENCE_FLOAT.get();
        } else if (tool.isEmpty()) {
            if (source.is(PyrionForgeRegistries.TIDE_PEARL.get())) return PyrionForgeEquipmentRegistries.TIDE_VIAL;
            if (source.is(Items.GLOW_BERRIES)) return PyrionForgeEquipmentRegistries.GLOW_VIAL;
        }
        return null;
    }

    private boolean heated() {
        if (level == null) return false;
        var below = worldPosition.below();
        var state = level.getBlockState(below);
        return state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK)
                || level.getFluidState(below).is(FluidTags.LAVA)
                || (state.is(BlockTags.CAMPFIRES) || state.getBlock() instanceof AbstractFurnaceBlock)
                && state.getOptionalValue(BlockStateProperties.LIT).orElse(false);
    }

    private int portions(Item result) {
        if (result == PyrionForgeEquipmentRegistries.PYRION_INK) return 1;
        int inputs = Math.min(getItem(SOURCE).getCount(), getItem(CATALYST).getCount());
        return Math.min(Math.min(3, inputs), Math.min(crystals.getCount(), waterAmount() / WATER_PER_BATCH));
    }

    private boolean canBrew(Item result) {
        if (result == null || waterAmount() < WATER_PER_BATCH) return false;
        if (result != PyrionForgeEquipmentRegistries.PYRION_INK
                && (!crystals.is(PyrionForgeRegistries.PYRION_CRYSTAL.get()) || !heated())) return false;
        ItemStack output = getItem(OUTPUT);
        ItemStack products = new ItemStack(result, portions(result) * WorkshopMaterials.yieldCount(result));
        return !products.isEmpty() && (output.isEmpty() || ItemStack.isSameItemSameTags(output, products))
                && output.getCount() + products.getCount() <= Math.min(inventory.getSlotLimit(OUTPUT), products.getMaxStackSize());
    }

    private boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case SOURCE -> stack.is(PyrionForgeRegistries.PYRION_CRYSTAL.get())
                    || stack.is(PyrionForgeRegistries.TIDE_PEARL.get()) || stack.is(Items.GLOW_BERRIES)
                    || stack.is(PyrionForgeExtendedRegistries.FRUIT_HUSK.get().asItem()) || isSample(stack)
                    || WorkshopMaterials.source(stack);
            case CATALYST -> stack.is(Items.GLOWSTONE_DUST)
                    || stack.is(PyrionForgeRegistries.SEALED_VIAL.get()) || isSample(stack)
                    || WorkshopMaterials.receiver(stack);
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
