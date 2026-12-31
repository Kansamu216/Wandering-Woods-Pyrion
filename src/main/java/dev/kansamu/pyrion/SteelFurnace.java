package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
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

final class SteelFurnace extends WorkshopMachine {
    static final int FLUID_COST = 125;
    static final int CAPACITY = 4000;
    static final int TICKS = 120;
    static final int IRON = 0, COAL = 1, OUTPUT = 2;

    record Recipe(Item metal, Item additive, Item product) {
        static final Recipe STEEL = new Recipe(Items.IRON_INGOT, Items.COAL, SteelGear.INGOT.get());
        static final Recipe RED = new Recipe(SteelGear.INGOT.get(), RegionalCraft.FLUX.get(), RegionalCraft.STEEL.get());

        boolean matches(ItemStack input, ItemStack reagent) {
            return input.is(metal) && reagent.is(additive);
        }

        boolean accepts(Container inventory, int slot, ItemStack stack) {
            if (slot == IRON && stack.is(metal)) {
                var reagent = inventory.getItem(COAL);
                return reagent.isEmpty() || reagent.is(additive);
            }
            if (slot == COAL && stack.is(additive)) {
                var input = inventory.getItem(IRON);
                return input.isEmpty() || input.is(metal);
            }
            return false;
        }
    }

    static boolean canFeed(Container inventory, int slot, ItemStack stack) {
        return Recipe.STEEL.accepts(inventory, slot, stack) || Recipe.RED.accepts(inventory, slot, stack);
    }

    private Recipe recipe() {
        var input = inventory.getItem(IRON);
        var reagent = inventory.getItem(COAL);
        if (Recipe.STEEL.matches(input, reagent)) return Recipe.STEEL;
        if (Recipe.RED.matches(input, reagent)) return Recipe.RED;
        return null;
    }

    final SimpleContainer inventory = new SimpleContainer(3) {
        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return canFeed(this, slot, stack);
        }
        @Override public boolean stillValid(Player player) {
            return !isRemoved() && net.minecraft.world.Container.stillValidBlockEntity(SteelFurnace.this, player);
        }
    };
    final WorkshopItems automation = new WorkshopItems(this, inventory, OUTPUT);
    private long lastBatchReceived = Long.MIN_VALUE;
    private final FluidTank fuel = new FluidTank(CAPACITY, Tank::isPyrion) {
        @Override protected void onContentsChanged() { setChanged(); }
    };
    boolean inletReady() {
        return level != null && !isRemoved() && level.isLoaded(worldPosition)
                && frameReady(level, worldPosition, getBlockState());
    }

    private final IFluidHandler inlet = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return tank == 0 && inletReady() ? fuel.getFluid().copy() : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? CAPACITY : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank == 0 && Tank.isPyrion(stack) && inletReady(); }
        @Override public int fill(FluidStack stack, FluidAction action) {
            if (!inletReady()) return 0;
            int before = fuel.getFluidAmount() / FLUID_COST;
            int accepted = fuel.fill(stack, action);
            if (action.execute() && fuel.getFluidAmount() / FLUID_COST > before) {
                lastBatchReceived = level.getGameTime();
            }
            return accepted;
        }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
    };
    private int status;
    private int trayLayers;
    private boolean ironPresent;
    private boolean redOutput;
    private boolean refining;

    boolean hasIron() { return ironPresent; }
    boolean redOutput() { return redOutput; }

    boolean hasFinishedIngot() { return trayLayers > 0; }
    int trayLayers() { return trayLayers; }

    private int visibleLayers() {
        var stack = inventory.getItem(OUTPUT);
        return stack.is(Recipe.STEEL.product()) || stack.is(Recipe.RED.product()) ? Math.min(2, stack.getCount()) : 0;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.putBoolean("IronPresent", !inventory.getItem(IRON).isEmpty());
        tag.putBoolean("RedOutput", inventory.getItem(OUTPUT).is(Recipe.RED.product()));
        tag.putInt("TrayLayers", visibleLayers());
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        ironPresent = tag.getBoolean("IronPresent");
        redOutput = tag.getBoolean("RedOutput");
        trayLayers = Math.clamp(tag.getInt("TrayLayers"), 0, 2);
    }

    SteelFurnace(BlockPos position, BlockState state) {
        super(Pyrion.STEEL_FURNACE_BE.get(), position, state);
        inventory.addListener(container -> {
            setChanged();
            if (level == null || level.isClientSide || isRemoved()) return;
            int ready = visibleLayers();
            boolean loaded = !inventory.getItem(IRON).isEmpty();
            boolean red = inventory.getItem(OUTPUT).is(Recipe.RED.product());
            if (ready == trayLayers && loaded == ironPresent && red == redOutput) return;
            redOutput = red;
            ironPresent = loaded;
            trayLayers = ready;
            var current = getBlockState();
            level.sendBlockUpdated(worldPosition, current, current, Block.UPDATE_CLIENTS);
        });
    }

    IFluidHandler inlet() { return inlet; }

    // Called after the port accepted a simulated push. Reserve priority only for
    // batches backed by both ingredients and free output space, even before power starts.
    boolean hasUnfundedBatch() {
        var recipe = recipe();
        if (recipe == null || outputBlocked(recipe)) return false;
        int funded = fuel.getFluidAmount() / FLUID_COST;
        var output = inventory.getItem(OUTPUT);
        return inventory.getItem(IRON).getCount() > funded && inventory.getItem(COAL).getCount() > funded
                && (output.isEmpty() || output.getMaxStackSize() - output.getCount() > funded);
    }

    // A push can leave the same remainder after every smelt. If both waiting
    // furnaces can start (or neither can), that remainder must not buy every turn.
    boolean needsPushBefore(SteelFurnace other, int offered) {
        int here = fuel.getFluidAmount();
        int there = other.fuel.getFluidAmount();
        if (here < FLUID_COST && there < FLUID_COST && lastBatchReceived != other.lastBatchReceived
                && (here + offered >= FLUID_COST) == (there + offered >= FLUID_COST)) {
            return lastBatchReceived < other.lastBatchReceived;
        }
        return needsSupplyBefore(other);
    }

    // Pulls stop at the next full dose, so finishing a partial batch leaves no remainder.
    boolean needsSupplyBefore(SteelFurnace other) {
        int here = fuel.getFluidAmount();
        int there = other.fuel.getFluidAmount();
        if (here / FLUID_COST != there / FLUID_COST) return here / FLUID_COST < there / FLUID_COST;
        if (here != there) return here > there;
        return lastBatchReceived < other.lastBatchReceived;
    }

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

    static final int WAITING_FOR_FRAME = 6;
    private boolean refreshShell = true;

    // The four footprint corners cover all chunks touched by a 3 x 2 furnace.
    // The inlet must still belong to this controller after a rotation or chunk reload.
    private static boolean frameReady(Level level, BlockPos root, BlockState state) {
        return SteelFurnaceBlock.joined(level, root, state, SteelFurnaceBlock.PORT)
                && SteelFurnaceBlock.joined(level, root, state, 0)
                && SteelFurnaceBlock.joined(level, root, state, 2)
                && SteelFurnaceBlock.joined(level, root, state, 3);
    }

    static void tick(Level level, BlockPos pos, BlockState state, SteelFurnace furnace) {
        boolean ready = frameReady(level, pos, state);
        if (!ready) furnace.status = WAITING_FOR_FRAME;
        if (ready && level.getGameTime() % 10 == 0) {
            furnace.pullFromTank(level, pos, state.getValue(SteelFurnaceBlock.FACING));
        }
        boolean firing = ready && furnace.process();
        furnace.publish(TICKS, firing ? 1 : 0);
        boolean changed = state.getValue(SteelFurnaceBlock.LIT) != firing;
        if (changed || (ready && furnace.refreshShell)) {
            if (changed) level.setBlock(pos, state.setValue(SteelFurnaceBlock.LIT, firing), Block.UPDATE_CLIENTS);
            if (state.getValue(SteelFurnaceBlock.CELL) == SteelFurnaceBlock.CORE) {
                Direction front = state.getValue(SteelFurnaceBlock.FACING);
                for (int i = 0; i < SteelFurnaceBlock.CELLS; i++) {
                    if (i == SteelFurnaceBlock.CORE) continue;
                    var part = SteelFurnaceBlock.location(pos, front, i);
                    if (!level.isLoaded(part)) continue;
                    var shell = level.getBlockState(part);
                    if (shell.is(state.getBlock()) && shell.getValue(SteelFurnaceBlock.CELL) == i
                            && shell.getValue(SteelFurnaceBlock.FACING) == front && shell.getValue(SteelFurnaceBlock.LIT) != firing) {
                        level.setBlock(part, shell.setValue(SteelFurnaceBlock.LIT, firing), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        furnace.refreshShell = !ready;
    }

    int requestedDose() {
        var recipe = recipe();
        if (fuel.getFluidAmount() >= FLUID_COST || recipe == null || outputBlocked(recipe) || !inletReady()) return 0;
        return FLUID_COST - fuel.getFluidAmount();
    }

    boolean pullDose(IFluidHandler source) {
        int missing = requestedDose();
        if (missing <= 0) return false;
        return !FluidUtil.tryFluidTransfer(inlet, source, new FluidStack(Pyrion.SOURCE.get(), missing), true).isEmpty();
    }

    private void pullFromTank(Level level, BlockPos pos, Direction front) {
        if (requestedDose() == 0) return;
        boolean large = getBlockState().getValue(SteelFurnaceBlock.CELL) == SteelFurnaceBlock.CORE;
        if (large) pos = SteelFurnaceBlock.location(pos, front, SteelFurnaceBlock.PORT);
        for (Direction side : Direction.values()) {
            if (large && side != front.getClockWise() || side == front) continue;
            if (fuel.getFluidAmount() >= FLUID_COST) break;
            BlockPos neighbor = pos.relative(side);
            if (!level.isLoaded(neighbor)) continue;
            var state = level.getBlockState(neighbor);
            if (state.is(Pyrion.PIPE.get())) {
                var source = level.getCapability(Capabilities.FluidHandler.BLOCK, neighbor, side.getOpposite());
                if (source instanceof PyrionPipe pipe) pipe.supplyFurnace(this);
                else if (source != null) pullDose(source);
            } else if (state.is(Pyrion.TANK.get()) && level.getBlockEntity(neighbor) instanceof Tank tank) {
                PyrionPipe.supplyFromTank(level, tank, this);
            }
        }
    }

    private boolean outputBlocked(Recipe recipe) {
        ItemStack result = inventory.getItem(OUTPUT);
        return !result.isEmpty() && (result.getCount() >= result.getMaxStackSize()
                || !ItemStack.isSameItemSameComponents(result, new ItemStack(recipe.product())));
    }

    private boolean process() {
        var recipe = recipe();
        if (recipe == null) {
            status = 0;
            return false;
        }
        // A paused batch survives missing items and lost power, but never transfers to another recipe.
        if (refining != (recipe == Recipe.RED)) {
            refining = recipe == Recipe.RED;
            progress = 0;
            setChanged();
        }
        if (outputBlocked(recipe)) {
            status = 2;
            return false;
        }
        if (fuel.getFluidAmount() < FLUID_COST) {
            status = 1;
            return false;
        }
        var drive = MechanicalDrive.input(this, 4);
        if (!drive.running()) {
            status = drive.overloaded() ? 5 : 4;
            return false;
        }
        status = 3;
        if (advance(1, TICKS)) {
            var result = inventory.getItem(OUTPUT);
            inventory.removeItem(IRON, 1);
            inventory.removeItem(COAL, 1);
            fuel.drain(FLUID_COST, IFluidHandler.FluidAction.EXECUTE);
            inventory.setItem(OUTPUT, new ItemStack(recipe.product(), result.getCount() + 1));
        }
        return true;
    }

    void packFluid(ItemStack item) {
        if (fuel.isEmpty()) return;
        var tag = new CompoundTag();
        tag.put("Pyrion", fuel.writeToNBT(level.registryAccess(), new CompoundTag()));
        BlockItem.setBlockEntityData(item, getType(), tag);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            tag.put("Slot" + slot, inventory.getItem(slot).saveOptional(registries));
        }
        tag.put("Pyrion", fuel.writeToNBT(registries, new CompoundTag()));
        if (lastBatchReceived != Long.MIN_VALUE) tag.putLong("LastSupplyTick", lastBatchReceived);
        tag.putInt("Progress", progress);
        tag.putBoolean("Refining", refining);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            inventory.setItem(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
        ironPresent = !inventory.getItem(IRON).isEmpty();
        redOutput = inventory.getItem(OUTPUT).is(Recipe.RED.product());
        refining = tag.getBoolean("Refining");
        trayLayers = visibleLayers();
        fuel.readFromNBT(registries, tag.getCompound("Pyrion"));
        lastBatchReceived = tag.contains("LastSupplyTick", net.minecraft.nbt.Tag.TAG_LONG)
                ? tag.getLong("LastSupplyTick") : Long.MIN_VALUE;
        progress = Math.clamp(tag.getInt("Progress"), 0, TICKS - 1);
    }
}
