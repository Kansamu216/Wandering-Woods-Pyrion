package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.*;
import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;

import static dev.kansamu.pyrion.forge.machine.SteelFurnaceBlock.*;
import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.STREAK_FLUX;
import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.STREAK_STEEL_INGOT;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class SteelFurnaceBlockEntity extends WorkshopMachine {
    static final int TICKS = 120;
    static final int FLUID_COST = 125;
    private final FurnacePorts ports = new FurnacePorts(this);
    private boolean refining;
    private boolean refreshShell = true;
    private long lastBatchReceived = Long.MIN_VALUE;
    private int supplyCooldown;

    public SteelFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(state.is(PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE)
                        ? PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE_BLOCK_ENTITY
                        : PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY,
                pos,
                state,
                Kind.STEEL_FURNACE);
        if (framed(state)) {
            ((FluidTank) fluidHandler()).setValidator(stack -> stack.isFluidEqual(dose(1)));
        }
    }

    @Override
    protected ProcessingPlan resolveProcessingPlan() {
        if (framed(getBlockState())) {
            if (getBlockState().getValue(CELL) != CORE || !hasRecipe() || !inletReady() || !powered()) return null;
            return new ProcessingPlan(product(), TICKS, 1, 1, dose(FLUID_COST));
        }
        ProcessingPlan dataPlan = KilnRecipeAccess.find(
                level,
                getItem(INPUT),
                getItem(AUXILIARY));
        return dataPlan == null ? super.resolveProcessingPlan() : dataPlan;
    }

    @Override
    protected boolean acceptsInput(ItemStack stack) {
        return super.acceptsInput(stack) || KilnRecipeAccess.hasRecipe(level, stack);
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        if (!framed(getBlockState())) return super.isItemValid(slot, stack);
        if (getBlockState().getValue(CELL) != CORE) return false;
        var metal = getItem(INPUT);
        var reagent = getItem(AUXILIARY);
        return switch (slot) {
            case INPUT -> stack.is(Items.IRON_INGOT) && (reagent.isEmpty() || reagent.is(Items.COAL))
                    || stack.is(PYRION_STEEL_INGOT) && (reagent.isEmpty() || reagent.is(STREAK_FLUX.get()));
            case AUXILIARY -> stack.is(Items.COAL) && (metal.isEmpty() || metal.is(Items.IRON_INGOT))
                    || stack.is(STREAK_FLUX.get()) && (metal.isEmpty() || metal.is(PYRION_STEEL_INGOT));
            default -> false;
        };
    }

    private boolean hasRecipe() {
        return !getItem(AUXILIARY).isEmpty() && isItemValid(INPUT, getItem(INPUT));
    }

    private ItemStack product() {
        return new ItemStack(getItem(INPUT).is(PYRION_STEEL_INGOT) ? STREAK_STEEL_INGOT.get() : PYRION_STEEL_INGOT);
    }

    private boolean blocked() {
        var stack = getItem(OUTPUT);
        return !stack.isEmpty() && (stack.getCount() >= stack.getMaxStackSize()
                || !ItemStack.isSameItemSameTags(stack, product()));
    }

    private static FluidStack dose(int amount) {
        return new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), amount);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (framed(getBlockState()) && (cap == ForgeCapabilities.ITEM_HANDLER || cap == ForgeCapabilities.FLUID_HANDLER)) {
            return ports.capability(cap, side);
        }
        return super.getCapability(cap, side);
    }

    @Override public void invalidateCaps() {
        super.invalidateCaps();
        ports.invalidate();
    }

    boolean inletReady() {
        if (level == null || isRemoved() || !framed(getBlockState()) || getBlockState().getValue(CELL) != CORE
                || !level.isLoaded(worldPosition) || level.getBlockEntity(worldPosition) != this) return false;
        var front = getBlockState().getValue(FACING);
        for (int i = 0; i < CELLS; i++) {
            var part = location(worldPosition, front, i);
            if (!level.isLoaded(part) || !matches(level.getBlockState(part), front, i)) return false;
        }
        return true;
    }

    IFluidHandler inlet() {
        var pos = location(worldPosition, getBlockState().getValue(FACING), PORT);
        if (level == null || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof SteelFurnaceBlockEntity port)
                || !inletReady()) return null;
        return port.getCapability(ForgeCapabilities.FLUID_HANDLER, null).orElse(null);
    }

    int fillFuel(FluidStack stack, IFluidHandler.FluidAction action) {
        int before = fluidAmount() / FLUID_COST;
        int filled = fluidHandler().fill(stack, action);
        if (action.execute() && fluidAmount() / FLUID_COST > before) {
            lastBatchReceived = level.getGameTime();
            setChanged();
        }
        return filled;
    }

    public boolean needsSupplyBefore(SteelFurnaceBlockEntity other) {
        int here = fluidAmount(), there = other.fluidAmount();
        if (here / FLUID_COST != there / FLUID_COST) return here / FLUID_COST < there / FLUID_COST;
        if (here != there) return here > there;
        return lastBatchReceived < other.lastBatchReceived;
    }

    public int requestedDose() {
        if (fluidAmount() >= FLUID_COST || !hasRecipe() || blocked() || !inletReady()) return 0;
        return FLUID_COST - fluidAmount();
    }

    public boolean pullDose(IFluidHandler source) {
        int missing = requestedDose();
        if (missing == 0) return false;
        var target = inlet();
        return target != null && !FluidUtil.tryFluidTransfer(target, source, dose(missing), true).isEmpty();
    }

    private void pullFromTank(Direction front) {
        if (requestedDose() == 0) return;
        var side = front.getClockWise();
        var neighbor = location(worldPosition, front, PORT).relative(side);
        if (!level.isLoaded(neighbor)) return;
        var state = level.getBlockState(neighbor);
        if (!state.is(PyrionForgeRegistries.TANK.get()) && !state.is(PyrionForgeExtendedRegistries.PYRION_PIPE.get())) return;
        var source = level.getBlockEntity(neighbor);
        if (source != null) source.getCapability(ForgeCapabilities.FLUID_HANDLER, side.getOpposite()).ifPresent(this::pullDose);
    }

    private boolean powered() {
        var socket = worldPosition.relative(getBlockState().getValue(FACING).getCounterClockWise(), 2);
        return level.isLoaded(socket) && level.getBlockEntity(socket) instanceof KineticBlockEntity drive
                && drive.powered() && drive.speed() != 0;
    }

    static void tick(Level level, BlockPos pos, BlockState state, SteelFurnaceBlockEntity furnace) {
        if (level.isClientSide || state.getValue(CELL) != CORE) return;
        var front = state.getValue(FACING);
        boolean ready = furnace.inletReady();
        boolean running = false;
        if (ready && furnace.hasRecipe()) {
            boolean red = furnace.getItem(INPUT).is(PYRION_STEEL_INGOT);
            if (furnace.refining != red) {
                furnace.refining = red;
                furnace.resetProgress();
                furnace.setChanged();
            }
            if (furnace.supplyCooldown-- <= 0) {
                furnace.supplyCooldown = 9;
                furnace.pullFromTank(front);
            }
            running = !furnace.blocked() && furnace.fluid().isFluidEqual(dose(FLUID_COST))
                    && furnace.fluidAmount() >= FLUID_COST && furnace.powered();
        }
        // The shared ticker clears progress when idle. Invoke it only for productive ticks.
        if (running) WorkshopMachine.serverTick(level, pos, state, furnace);
        if (furnace.refreshShell || state.getValue(LIT) != running || furnace.getBlockState().getValue(LIT) != running) {
            for (int i = 0; i < CELLS; i++) {
                var part = location(pos, front, i);
                if (!level.isLoaded(part)) continue;
                var shell = level.getBlockState(part);
                if (matches(shell, front, i) && shell.getValue(LIT) != running) {
                    level.setBlock(part, shell.setValue(LIT, running), Block.UPDATE_CLIENTS);
                }
            }
        }
        furnace.refreshShell = !ready;
    }

    void packFluid(ItemStack stack) {
        if (fluidAmount() == 0) return;
        var tag = new CompoundTag();
        tag.put("Fluid", fluid().writeToNBT(new CompoundTag()));
        BlockItem.setBlockEntityData(stack, getType(), tag);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!framed(getBlockState())) return;
        tag.putBoolean("Refining", refining);
        if (lastBatchReceived != Long.MIN_VALUE) tag.putLong("LastSupplyTick", lastBatchReceived);
    }

    @Override public void load(CompoundTag tag) {
        if (!framed(getBlockState())) {
            super.load(tag);
            return;
        }
        var saved = tag.copy();
        saved.putInt("Progress", Math.min(TICKS - 1, tag.getInt("Progress")));
        // Old single-cell saves could hold water. Do not let it jam a fill-only inlet.
        var stored = FluidStack.loadFluidStackFromNBT(saved.getCompound("Fluid"));
        if (!stored.isEmpty() && !stored.isFluidEqual(dose(1))) {
            saved.put("Fluid", new CompoundTag());
        } else if (stored.getAmount() > fluidCapacity()) {
            saved.put("Fluid", dose(fluidCapacity()).writeToNBT(new CompoundTag()));
        }
        super.load(saved);
        refining = tag.getBoolean("Refining");
        lastBatchReceived = tag.contains("LastSupplyTick") ? tag.getLong("LastSupplyTick") : Long.MIN_VALUE;
        refreshShell = true;
    }
}
