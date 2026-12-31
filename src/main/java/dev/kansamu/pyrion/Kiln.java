package dev.kansamu.pyrion;

import net.minecraft.core.*;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.joml.Vector3f;

final class Kiln extends WorkshopMachine implements net.minecraft.world.WorldlyContainer {
    final WorkshopItems automation = new WorkshopItems(this, this, 1);

    @Override public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? new int[]{1} : new int[]{0, 1};
    }

    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side != Direction.DOWN && canPlaceItem(slot, stack);
    }

    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == 1 && !stack.isEmpty() && burnTime(stack) <= 0;
    }
    static final int BATCH = 250;
    static final int DURATION = 100;
    private ItemStack crystals = ItemStack.EMPTY;
    private ItemStack fuel = ItemStack.EMPTY;
    private int heat;
    private String status = "inactive";
    private int visibleBuffer;
    private boolean crystalPresent;

    boolean hasCrystal() { return crystalPresent; }

    float retainedFraction() {
        return visibleBuffer / (float) BATCH;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.putInt("Retained", buffer.getFluidAmount());
        tag.putBoolean("CrystalPresent", crystals.is(Pyrion.CRYSTAL.get()));
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        crystalPresent = tag.getBoolean("CrystalPresent");
        visibleBuffer = Math.clamp(tag.getInt("Retained"), 0, BATCH);
    }

    private final FluidTank buffer = new FluidTank(BATCH) {
        @Override protected void onContentsChanged() {
            setChanged();
            // Pumps can drain the last part of a batch while the work clock is stopped.
            if (level == null || level.isClientSide || isRemoved()) return;
            var state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    };
    final IFluidHandler output = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return tank == 0 && !isRemoved() ? buffer.getFluid().copy() : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? BATCH : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
        @Override public int fill(FluidStack stack, FluidAction action) { return 0; }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) {
            return isRemoved() || directSide() != null ? FluidStack.EMPTY : buffer.drain(stack, action);
        }
        @Override public FluidStack drain(int amount, FluidAction action) {
            return isRemoved() || directSide() != null ? FluidStack.EMPTY : buffer.drain(amount, action);
        }
    };

    Kiln(BlockPos pos, BlockState state) { super(Pyrion.KILN_BE.get(), pos, state); }
    static int burnTime(ItemStack stack) { return stack.getBurnTime(RecipeType.SMELTING); }
    private Direction front() { return getBlockState().getValue(KilnBlock.FACING); }

    private java.util.List<Direction> outputSides() {
        var front = front();
        return java.util.List.of(front.getClockWise(), front.getOpposite(), front.getCounterClockWise());
    }

    boolean hasOutputFace(BlockPos part, Direction side) {
        if (isRemoved() || level == null || !ready()) return false;
        for (var direction : outputSides()) {
            if (part.equals(worldPosition.relative(direction))) return side == null || side == direction;
        }
        return false;
    }

    private record Receiver(BlockPos from, Direction side, IFluidHandler handler) {}

    private record Outlets(java.util.List<Receiver> receivers, boolean extracting) {}

    // The furnace has one inlet. Choose one matching face in the kiln's local order, even when full.
    private Receiver directReceiver() {
        for (var side : outputSides()) {
            var part = worldPosition.relative(side);
            var adjacent = part.relative(side);
            if (!level.isLoaded(adjacent)) continue;
            var state = level.getBlockState(adjacent);
            if (!state.is(Pyrion.STEEL_FURNACE.get()) || state.getValue(SteelFurnaceBlock.CELL) != SteelFurnaceBlock.PORT
                    || WorkshopFace.at(state, side.getOpposite()) != WorkshopFace.FLUID_IN) continue;
            var root = SteelFurnaceBlock.controller(adjacent, state);
            if (level.isLoaded(root) && level.getBlockEntity(root) instanceof SteelFurnace furnace
                    && furnace.getBlockState().getValue(SteelFurnaceBlock.FACING) == state.getValue(SteelFurnaceBlock.FACING)
                    && furnace.inletReady()) return new Receiver(part, side, furnace.inlet());
        }
        return null;
    }

    Direction directSide() {
        if (level == null || isRemoved() || !ready()) return null;
        var direct = directReceiver();
        return direct == null ? null : direct.side();
    }

    private Outlets outlets() {
        var direct = directReceiver();
        if (direct != null) return new Outlets(java.util.List.of(direct), false);
        boolean extracting = false;
        boolean withCreate = Pyrion.withCreate();
        var result = new java.util.ArrayList<Receiver>();
        for (var side : outputSides()) {
            var part = worldPosition.relative(side);
            var receiver = part.relative(side);
            if (!level.isLoaded(receiver) || level.getBlockState(receiver).is(Pyrion.STEEL_FURNACE.get())) continue;
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, receiver, side.getOpposite());
            if (handler != null && handler != output) result.add(new Receiver(part, side, handler));
            if (withCreate && !extracting) extracting = CreateDrive.pulling(level, receiver, side.getOpposite());
        }
        return new Outlets(result, extracting);
    }

    private boolean ready() {
        var core = getBlockState();
        if (!SteelFurnaceBlock.joined(level, worldPosition, core, 3)
                || !SteelFurnaceBlock.joined(level, worldPosition, core, 5)) return false;
        for (var side : outputSides()) {
            var part = worldPosition.relative(side);
            if (!level.isLoaded(part)) return false;
            var state = level.getBlockState(part);
            if (!state.is(Pyrion.CORE.get()) || KilnBlock.machine(level, part, state) != this) return false;
        }
        return true;
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == 0 ? stack.is(Pyrion.CRYSTAL.get()) : slot == 1 && burnTime(stack) > 0;
    }

    @Override public ItemStack getItem(int slot) { return slot == 0 ? crystals : fuel; }
    @Override public void setItem(int slot, ItemStack stack) {
        if (slot == 0) crystals = stack;
        else fuel = stack;
        setChanged();
    }

    @Override public int getContainerSize() { return 2; }
    @Override public boolean isEmpty() { return crystals.isEmpty() && fuel.isEmpty(); }
    @Override public ItemStack removeItem(int slot, int count) {
        ItemStack stack = getItem(slot).split(count);
        if (!stack.isEmpty()) setChanged();
        return stack;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = getItem(slot);
        setItem(slot, ItemStack.EMPTY);
        return stack;
    }
    @Override public void clearContent() {
        setItem(0, ItemStack.EMPTY);
        setItem(1, ItemStack.EMPTY);
    }
    @Override public boolean stillValid(Player player) {
        return !isRemoved() && net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    int menuValue(int index) {
        return switch (index) {
            case 0 -> progress;
            case 1 -> switch (status) {
                case "running" -> 1;
                case "crystal" -> 2;
                case "fuel" -> 3;
                case "blocked" -> 4;
                default -> 0;
            };
            default -> buffer.getFluidAmount();
        };
    }

    void removeContents() {
        if (level instanceof ServerLevel) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), crystals);
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), fuel);
            for (var side : outputSides()) level.invalidateCapabilities(worldPosition.relative(side));
        }
    }

    static void tick(Level level, BlockPos pos, BlockState state, Kiln kiln) {
        boolean lit = kiln.process();
        kiln.publish(DURATION, lit ? 1 : 0);
        boolean loaded = kiln.crystals.is(Pyrion.CRYSTAL.get());
        if (loaded != kiln.crystalPresent) {
            kiln.crystalPresent = loaded;
            level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        if (state.getValue(KilnBlock.LIT) != lit) {
            for (int i = 0; i < SteelFurnaceBlock.CELLS; i++) {
                var part = SteelFurnaceBlock.location(pos, kiln.front(), i);
                if (!level.isLoaded(part)) continue;
                var other = level.getBlockState(part);
                if (other.is(state.getBlock()) && other.getValue(KilnBlock.CELL) == i && other.getValue(KilnBlock.FACING) == kiln.front()) {
                    level.setBlock(part, other.setValue(KilnBlock.LIT, lit), 2);
                }
            }
        }
    }

    private boolean process() {
        if (!ready()) { status = "inactive"; return false; }
        var outlets = outlets();
        var receivers = outlets.receivers();
        boolean extracting = outlets.extracting();
        if (receivers.isEmpty() && !extracting) { status = "disconnected"; return false; }

        for (Receiver target : receivers) {
            if (buffer.isEmpty()) break;
            int accepted = target.handler().fill(buffer.getFluid().copy(), IFluidHandler.FluidAction.EXECUTE);
            if (accepted <= 0) continue;
            buffer.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
            setChanged();
            if (level instanceof ServerLevel server) {
                var direction = target.side();
                var center = net.minecraft.world.phys.Vec3.atCenterOf(target.from())
                        .add(direction.getStepX() * 0.52, 0, direction.getStepZ() * 0.52);
                server.sendParticles(new DustParticleOptions(new Vector3f(1.0f, 0.52f, 0.23f), 0.9f),
                        center.x, center.y, center.z, 6, 0.06, 0.11, 0.06, 0);
            }
        }
        if (!buffer.isEmpty()) { status = "blocked"; return false; }
        if (!crystals.is(Pyrion.CRYSTAL.get())) { status = "crystal"; return false; }
        FluidStack batch = new FluidStack(Pyrion.SOURCE.get(), BATCH);
        if (!extracting && receivers.stream().noneMatch(receiver -> receiver.handler().fill(batch.copy(), IFluidHandler.FluidAction.SIMULATE) > 0)) {
            status = "blocked";
            return false;
        }
        if (heat <= 0) {
            heat = burnTime(fuel);
            if (heat <= 0) { status = "fuel"; return false; }
            ItemStack remainder = fuel.getCraftingRemainingItem();
            fuel.shrink(1);
            if (!remainder.isEmpty()) {
                if (fuel.isEmpty()) fuel = remainder;
                else Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), remainder);
            }
        }
        heat--;
        if (advance(1, DURATION)) {
            buffer.fill(batch, IFluidHandler.FluidAction.EXECUTE);
            crystals.shrink(1);
        }
        status = "running";
        return true;
    }

    void packFluid(ItemStack item) {
        var tag = new CompoundTag();
        if (!buffer.isEmpty()) tag.put("Buffer", buffer.writeToNBT(level.registryAccess(), new CompoundTag()));
        // The fuel item was consumed at ignition. Carry only its unspent burn time.
        if (heat > 0) tag.putInt("Heat", heat);
        BlockItem.setBlockEntityData(item, getType(), tag);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Crystals", crystals.saveOptional(registries));
        tag.put("Fuel", fuel.saveOptional(registries));
        tag.put("Buffer", buffer.writeToNBT(registries, new CompoundTag()));
        tag.putInt("Progress", progress);
        tag.putInt("Heat", heat);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        crystals = ItemStack.parseOptional(registries, tag.getCompound("Crystals"));
        fuel = ItemStack.parseOptional(registries, tag.getCompound("Fuel"));
        buffer.readFromNBT(registries, tag.getCompound("Buffer"));
        progress = Math.clamp(tag.getInt("Progress"), 0, DURATION - 1);
        heat = tag.getInt("Heat");
    }
}
