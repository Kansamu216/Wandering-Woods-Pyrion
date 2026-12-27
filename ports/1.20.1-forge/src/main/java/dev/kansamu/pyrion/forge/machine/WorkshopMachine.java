package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Small Forge-side machine core used by the 1.20.1 vertical slice.
 *
 * The four machines intentionally share only the stable parts of the
 * workshop contract: three persisted slots, a deterministic recipe, a
 * server-authoritative progress counter and Forge item automation.
 */
public abstract class WorkshopMachine extends BlockEntity {
    public static final int INPUT = 0;
    public static final int AUXILIARY = 1;
    public static final int OUTPUT = 2;

    public enum Kind {
        KILN("kiln", PyrionForgeRegistries.UNFIRED_BRICK, PyrionForgeRegistries.FIREBRICK,
                Items.COAL, 40),
        STEEL_FURNACE("steel_furnace", PyrionForgeRegistries.RAW_RING_IRON,
                PyrionForgeRegistries.RING_IRON_INGOT, Items.COAL, 80),
        FORGING_TABLE("forging_table", PyrionForgeRegistries.IRON_PLATE,
                PyrionForgeRegistries.PYRION_FOCUS, PyrionForgeRegistries.PYRION_STEEL_PLATE.get(), 60),
        ASSEMBLY_TABLE("assembly_table", PyrionForgeRegistries.PYRION_FOCUS,
                PyrionForgeRegistries.PYRION_DRIVE_CORE, PyrionForgeRegistries.WOODEN_FRAME.get(), 100);

        private final String id;
        private final Item input;
        private final Item output;
        private final Item auxiliary;
        private final int duration;

        Kind(
                String id,
                net.minecraftforge.registries.RegistryObject<Item> input,
                net.minecraftforge.registries.RegistryObject<Item> output,
                Item auxiliary,
                int duration) {
            this.id = id;
            this.input = input.get();
            this.output = output.get();
            this.auxiliary = auxiliary;
            this.duration = duration;
        }

        public String id() {
            return id;
        }

        public Item input() {
            return input;
        }

        public Item output() {
            return output;
        }

        public Item auxiliary() {
            return auxiliary;
        }

        public int duration() {
            return duration;
        }
    }

    private static final String INVENTORY_TAG = "Inventory";
    private static final String PROGRESS_TAG = "Progress";
    private static final String COMPLETED_TAG = "CompletedBatches";

    private final Kind kind;
    private final ItemStackHandler inventory = new ItemStackHandler(3) {
        @Override
        protected void onContentsChanged(int slot) {
            markChangedAndSync();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return WorkshopMachine.this.isItemValid(slot, stack);
        }
    };
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> inventory);
    private int progress;
    private int completedBatches;

    protected WorkshopMachine(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState state,
            Kind kind) {
        super(type, pos, state);
        this.kind = kind;
    }

    public final Kind kind() {
        return kind;
    }

    public final ItemStack getItem(int slot) {
        return inventory.getStackInSlot(slot);
    }

    public final int progress() {
        return progress;
    }

    public final int duration() {
        ProcessingPlan plan = resolveProcessingPlan();
        return plan == null ? kind.duration() : plan.duration();
    }

    public final int completedBatches() {
        return completedBatches;
    }

    public final ItemStackHandler inventory() {
        return inventory;
    }

    public final Component status() {
        if (canProcess()) {
            return Component.translatable(
                    "message.pyrion.machine.working",
                    progress,
                    kind.duration());
        }
        if (!inventory.getStackInSlot(OUTPUT).isEmpty()) {
            return Component.translatable("message.pyrion.machine.output_ready");
        }
        return Component.translatable("message.pyrion.machine.recipe", kind.input().getDescription());
    }

    public final boolean insertFromPlayer(Player player) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return false;
        }

        int slot = preferredInputSlot(held);
        if (slot < 0 || !canAcceptInto(slot, held)) {
            return false;
        }

        ItemStack one = held.copyWithCount(1);
        ItemStack remainder = inventory.insertItem(slot, one, false);
        if (remainder.isEmpty()) {
            held.shrink(1);
            player.getInventory().setChanged();
            markChangedAndSync();
            return true;
        }
        return false;
    }

    public final boolean takeOutput(Player player) {
        ItemStack output = inventory.extractItem(OUTPUT, 1, false);
        if (output.isEmpty()) {
            return false;
        }
        if (!player.addItem(output)) {
            Containers.dropItemStack(
                    player.level(),
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    output);
        }
        markChangedAndSync();
        return true;
    }

    public final void dropContents() {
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
        inventory.setStackInSlot(INPUT, ItemStack.EMPTY);
        inventory.setStackInSlot(AUXILIARY, ItemStack.EMPTY);
        inventory.setStackInSlot(OUTPUT, ItemStack.EMPTY);
    }

    public static void serverTick(
            Level level,
            BlockPos pos,
            BlockState state,
            WorkshopMachine machine) {
        if (!level.isClientSide) {
            machine.tickServer();
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, net.minecraft.core.Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return itemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(INVENTORY_TAG, inventory.serializeNBT());
        tag.putInt(PROGRESS_TAG, progress);
        tag.putInt(COMPLETED_TAG, completedBatches);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(INVENTORY_TAG)) {
            inventory.deserializeNBT(tag.getCompound(INVENTORY_TAG));
        }
        progress = Math.max(0, Math.min(kind.duration() - 1, tag.getInt(PROGRESS_TAG)));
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
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> inventory);
    }

    private void tickServer() {
        ProcessingPlan plan = resolveProcessingPlan();
        if (!canProcess(plan)) {
            updateLitState(false);
            if (progress != 0) {
                progress = 0;
                markChangedAndSync();
            }
            return;
        }

        updateLitState(true);
        progress++;
        if (progress < plan.duration()) {
            if (progress == 1 || progress % 10 == 0) {
                markChangedAndSync();
            } else {
                setChanged();
            }
            return;
        }

        inventory.extractItem(INPUT, plan.inputCount(), false);
        inventory.extractItem(AUXILIARY, plan.auxiliaryCount(), false);
        ItemStack output = inventory.getStackInSlot(OUTPUT).copy();
        if (output.isEmpty()) {
            output = plan.result().copy();
        } else {
            output.grow(plan.result().getCount());
        }
        inventory.setStackInSlot(OUTPUT, output);
        progress = 0;
        completedBatches++;
        updateLitState(canProcess());
        markChangedAndSync();
    }

    private void updateLitState(boolean lit) {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (!state.hasProperty(WorkshopFrame.LIT) || state.getValue(WorkshopFrame.LIT) == lit) {
            return;
        }
        level.setBlock(worldPosition, state.setValue(WorkshopFrame.LIT, lit), Block.UPDATE_CLIENTS);
    }

    protected ProcessingPlan resolveProcessingPlan() {
        if (!legacyRecipeMatches()) {
            return null;
        }
        return ProcessingPlan.legacy(kind.output(), kind.duration());
    }

    private boolean canProcess() {
        return canProcess(resolveProcessingPlan());
    }

    private boolean canProcess(ProcessingPlan plan) {
        if (plan == null) {
            return false;
        }
        ItemStack input = inventory.getStackInSlot(INPUT);
        ItemStack auxiliary = inventory.getStackInSlot(AUXILIARY);
        ItemStack output = inventory.getStackInSlot(OUTPUT);
        return input.getCount() >= plan.inputCount()
                && auxiliary.getCount() >= plan.auxiliaryCount()
                && (output.isEmpty()
                ? plan.result().getCount() <= plan.result().getMaxStackSize()
                : ItemStack.isSameItemSameTags(output, plan.result())
                && output.getCount() + plan.result().getCount() <= output.getMaxStackSize());
    }

    protected boolean acceptsInput(ItemStack stack) {
        return stack.is(kind.input());
    }

    private boolean legacyRecipeMatches() {
        ItemStack input = inventory.getStackInSlot(INPUT);
        ItemStack auxiliary = inventory.getStackInSlot(AUXILIARY);
        return input.is(kind.input()) && auxiliary.is(kind.auxiliary());
    }

    private int preferredInputSlot(ItemStack stack) {
        if (acceptsInput(stack)) {
            return INPUT;
        }
        if (stack.is(kind.auxiliary())) {
            return AUXILIARY;
        }
        return -1;
    }

    private boolean canAcceptInto(int slot, ItemStack stack) {
        if (!isItemValid(slot, stack)) {
            return false;
        }
        ItemStack current = inventory.getStackInSlot(slot);
        return current.isEmpty() || (ItemStack.isSameItemSameTags(current, stack)
                && current.getCount() < current.getMaxStackSize());
    }

    private boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> acceptsInput(stack);
            case AUXILIARY -> stack.is(kind.auxiliary());
            case OUTPUT -> false;
            default -> false;
        };
    }

    public static final class ProcessingPlan {
        private final ItemStack result;
        private final int duration;
        private final int inputCount;
        private final int auxiliaryCount;

        public ProcessingPlan(ItemStack result, int duration, int inputCount, int auxiliaryCount) {
            if (result == null || result.isEmpty()) {
                throw new IllegalArgumentException("machine processing result must not be empty");
            }
            if (duration < 1 || inputCount < 1 || auxiliaryCount < 0) {
                throw new IllegalArgumentException("machine processing plan has invalid costs");
            }
            this.result = result.copy();
            this.duration = duration;
            this.inputCount = inputCount;
            this.auxiliaryCount = auxiliaryCount;
        }

        public static ProcessingPlan legacy(Item output, int duration) {
            return new ProcessingPlan(new ItemStack(output), duration, 1, 1);
        }

        public ItemStack result() {
            return result.copy();
        }

        public int duration() {
            return duration;
        }

        public int inputCount() {
            return inputCount;
        }

        public int auxiliaryCount() {
            return auxiliaryCount;
        }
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
