package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

final class SteelFurnace extends BlockEntity {
    static final int FLUID_COST = 250;
    static final int CAPACITY = 4000;
    static final int TICKS = 120;
    static final int IRON = 0, COAL = 1, OUTPUT = 2;

    final SimpleContainer inventory = new SimpleContainer(3) {
        @Override public boolean stillValid(Player player) {
            return !isRemoved() && net.minecraft.world.Container.stillValidBlockEntity(SteelFurnace.this, player);
        }
    };
    private final FluidTank fuel = new FluidTank(CAPACITY, Tank::isPyrion) {
        @Override protected void onContentsChanged() { setChanged(); }
    };
    private final IFluidHandler inlet = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return tank == 0 ? fuel.getFluid().copy() : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? CAPACITY : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank == 0 && Tank.isPyrion(stack); }
        @Override public int fill(FluidStack stack, FluidAction action) { return isRemoved() ? 0 : fuel.fill(stack, action); }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
    };
    private int progress;
    private long animationStart;

    float animationPhase(float partialTick) {
        return Math.clamp((level.getGameTime() - animationStart + partialTick) / TICKS, 0f, 1f);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("CycleStart", level.getGameTime() - progress);
        return tag;
    }

    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    private int status;

    SteelFurnace(BlockPos position, BlockState state) {
        super(Pyrion.STEEL_FURNACE_BE.get(), position, state);
        inventory.addListener(container -> setChanged());
    }

    IFluidHandler inlet() { return inlet; }

    final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> fuel.getFluidAmount();
                case 2 -> status;
                default -> 0;
            };
        }
        @Override public void set(int index, int value) { }
        @Override public int getCount() { return 3; }
    };

    static void tick(Level level, BlockPos pos, BlockState state, SteelFurnace furnace) {
        if (level.getGameTime() % 10 == 0) furnace.pullFromTank(level, pos, state.getValue(SteelFurnaceBlock.FACING));
        boolean firing = furnace.process();
        if (state.getValue(SteelFurnaceBlock.LIT) != firing || (firing && furnace.progress == 0)) {
            level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        if (state.getValue(SteelFurnaceBlock.LIT) != firing) {
            level.setBlock(pos, state.setValue(SteelFurnaceBlock.LIT, firing), Block.UPDATE_CLIENTS);
            if (state.getValue(SteelFurnaceBlock.CELL) == SteelFurnaceBlock.CORE) {
                for (int i : new int[]{0, 2, 3, 4, 5, 8, 11, 14, 17}) {
                    var part = SteelFurnaceBlock.location(pos, state.getValue(SteelFurnaceBlock.FACING), i);
                    var shell = level.getBlockState(part);
                    if (shell.is(state.getBlock()) && shell.getValue(SteelFurnaceBlock.CELL) == i) level.setBlock(part, shell.setValue(SteelFurnaceBlock.LIT, firing), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private void pullFromTank(Level level, BlockPos pos, Direction front) {
        if (!inventory.getItem(IRON).is(Items.IRON_INGOT) || !inventory.getItem(COAL).is(Items.COAL)
                || outputBlocked()) return;
        boolean large = getBlockState().getValue(SteelFurnaceBlock.CELL) == SteelFurnaceBlock.CORE;
        if (large) pos = SteelFurnaceBlock.location(pos, front, SteelFurnaceBlock.PORT);
        for (Direction side : Direction.values()) {
            if (large && side != front.getClockWise()) continue;
            int missing = FLUID_COST - fuel.getFluidAmount();
            if (missing <= 0) break;
            if (side == front) continue;
            BlockPos neighbor = pos.relative(side);
            if (!level.isLoaded(neighbor)) continue;
            var state = level.getBlockState(neighbor);
            if (!state.is(Pyrion.TANK.get()) && !state.is(Pyrion.PIPE.get())) continue;
            var source = level.getCapability(Capabilities.FluidHandler.BLOCK, neighbor, side.getOpposite());
            if (source != null) {
                FluidUtil.tryFluidTransfer(inlet, source, new FluidStack(Pyrion.SOURCE.get(), missing), true);
            }
        }
    }

    private boolean outputBlocked() {
        ItemStack result = inventory.getItem(OUTPUT);
        return !result.isEmpty() && (!result.is(SteelGear.INGOT.get()) || result.getCount() >= result.getMaxStackSize());
    }

    private boolean process() {
        ItemStack iron = inventory.getItem(IRON);
        ItemStack coal = inventory.getItem(COAL);
        ItemStack result = inventory.getItem(OUTPUT);
        if (!iron.is(Items.IRON_INGOT) || !coal.is(Items.COAL)) {
            status = 0;
            if (progress != 0) {
                progress = 0;
                setChanged();
            }
            return false;
        }
        if (outputBlocked()) {
            status = 2;
            return false;
        }
        if (fuel.getFluidAmount() < FLUID_COST) {
            status = 1;
            return false;
        }
        status = 3;
        if (++progress >= TICKS) {
            inventory.removeItem(IRON, 1);
            inventory.removeItem(COAL, 1);
            fuel.drain(FLUID_COST, IFluidHandler.FluidAction.EXECUTE);
            inventory.setItem(OUTPUT, result.isEmpty() ? new ItemStack(SteelGear.INGOT.get()) : result.copyWithCount(result.getCount() + 1));
            progress = 0;
        }
        setChanged();
        return true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            tag.put("Slot" + slot, inventory.getItem(slot).saveOptional(registries));
        }
        tag.put("Pyrion", fuel.writeToNBT(registries, new CompoundTag()));
        tag.putInt("Progress", progress);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains("CycleStart")) {
            animationStart = tag.getLong("CycleStart");
            return;
        }
        super.loadAdditional(tag, registries);
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            inventory.setItem(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
        fuel.readFromNBT(registries, tag.getCompound("Pyrion"));
        progress = Math.clamp(tag.getInt("Progress"), 0, TICKS - 1);
    }
}
