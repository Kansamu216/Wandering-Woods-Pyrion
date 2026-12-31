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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

final class ForgingTable extends WorkshopMachine {
    static final int OUTPUT = 4, CAPACITY = 2000;
    private static final int EMPTY = 0, MATERIALS = 1, BLOCKED = 2, LIQUID = 3, WORKING = 4, PARTIAL = 7, FINISHED = 8;
    static final int LIMIT = 5, COMPLETED = 6, DATA_COUNT = 7;
    static final java.util.List<Integer> LIMITS = java.util.List.of(1, 4, 16, 0);
    private int limit, completed;

    private int stored, status;
    private int liftFraction, nextStep;
    private final net.minecraft.core.NonNullList<ItemStack> samples = net.minecraft.core.NonNullList.withSize(OUTPUT + 1, ItemStack.EMPTY);
    private ForgingPlan.Operation operation = ForgingPlan.Operation.GENERIC;
    private boolean loading;
    private ForgingPlan current;
    private String recipeId = "";
    private CompoundTag savedPlan;

    private boolean finished() { return limit > 0 && completed == limit; }

    boolean canRearrange() {
        return !isRemoved() && level != null && !finished() && progress == 0 && liftFraction == 0;
    }

    // Older worlds stored only an enum name. Resume only a matching built-in plan.
    private boolean legacyRecipeMatches(String selected, ForgingPlan plan) {
        return switch (recipeId) {
            case "PLATE" -> selected.equals("pyrion:forging/plate") && plan.cost == 0 && plan.ticks == 80;
            case "FOCUS" -> selected.equals("pyrion:forging/focus") && plan.cost == 250 && plan.ticks == 100;
            case "CORE" -> selected.equals("pyrion:forging/core") && plan.cost == 1000 && plan.ticks == 240;
            case "UPGRADE" -> selected.equals("pyrion:forging/upgrade") && plan.cost == 500 && plan.ticks == 160 && plan.upgrade;
            default -> false;
        };
    }
    final SimpleContainer inventory = new SimpleContainer(OUTPUT + 1) {
        @Override public boolean stillValid(Player player) {
            return !isRemoved() && Container.stillValidBlockEntity(ForgingTable.this, player);
        }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return !finished() && ForgingPlan.accepts(level, slot, stack);
        }
    };
    final ForgingFeed automation = new ForgingFeed(this);
    final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> stored;
                case 1 -> progress;
                case 2 -> current == null ? 0 : current.ticks;
                case 3 -> current == null ? 0 : current.cost;
                case 4 -> status;
                case LIMIT -> limit;
                case COMPLETED -> completed;
                default -> 0;
            };
        }
        @Override public void set(int index, int value) {
            if (index != LIMIT || !LIMITS.contains(value) || isRemoved()) return;
            limit = value;
            completed = 0;
            if (status == FINISHED) status = EMPTY;
            ForgingTable.this.setChanged();
        }
        @Override public int getCount() { return DATA_COUNT; }
    };
    final IFluidHandler inlet = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? CAPACITY : 0; }
        @Override public FluidStack getFluidInTank(int tank) {
            return tank == 0 && !isRemoved() && stored > 0 ? new FluidStack(Pyrion.SOURCE.get(), stored) : FluidStack.EMPTY;
        }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank == 0 && Tank.isPyrion(stack); }
        @Override public int fill(FluidStack stack, FluidAction action) {
            if (isRemoved() || stack.isEmpty() || !Tank.isPyrion(stack)) return 0;
            int accepted = Math.min(CAPACITY - stored, stack.getAmount());
            if (action.execute() && accepted > 0) {
                stored += accepted;
                setChanged();
            }
            return accepted;
        }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
    };

    ForgingTable(BlockPos pos, BlockState state) {
        super(Pyrion.FORGING_BE.get(), pos, state);
        inventory.addListener(container -> {
            if (loading) return;
            setChanged();
            refreshDisplay();
        });
    }

    // A block event may be delivered before the corresponding work-clock packet.
    // Remember it only on this client, never as recipe progress or saved inventory.
    private long impactTick = Long.MIN_VALUE;
    private int lastStrike;
    private ForgingPlan.Operation impactOperation = ForgingPlan.Operation.GENERIC;

    void seatHammer(int data) {
        impactTick = level.getGameTime();
        lastStrike = ForgingPlan.Operation.strikeNumber(data);
        impactOperation = ForgingPlan.Operation.fromEvent(data);
    }

    float sinceImpact(float partialTick) {
        if (impactTick == Long.MIN_VALUE) return 100;
        return Math.max(0, level.getGameTime() - impactTick + partialTick);
    }

    ForgingPlan.Operation operation(float elapsed) {
        return elapsed < 1 ? impactOperation : operation;
    }

    int stage(float phase, float elapsed) {
        return elapsed < 1 ? lastStrike : WorkshopMotion.strikes(phase, animationDuration());
    }

    float hammerAngle(float phase, float elapsed, float height) {
        if (elapsed < 1) return WorkshopMotion.contactAngle(height);
        if (phase <= 0) return WorkshopMotion.recovery(elapsed, height);
        return WorkshopMotion.forgingAngle(phase, animationDuration(), height);
    }

    boolean afterFinalBlow() { return lastStrike == 4; }

    ItemStack displayInput() { return samples.get(0); }
    ItemStack displayOutput() { return samples.get(OUTPUT); }
    ItemStack sample(int slot) { return samples.get(slot); }

    private void refreshDisplay() {
        boolean changed = false;
        for (int i = 0; i <= OUTPUT; i++) {
            var stack = inventory.getItem(i);
            if (samples.get(i).getItem() == stack.getItem()) continue;
            samples.set(i, stack.isEmpty() ? ItemStack.EMPTY : new ItemStack(stack.getItem()));
            changed = true;
        }
        if (!changed || level == null || level.isClientSide || isRemoved()) return;
        var state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.putInt("Operation", operation.ordinal());
        for (int i = 0; i <= OUTPUT; i++) {
            var sample = samples.get(i);
            if (!sample.isEmpty()) tag.put("Sample" + i, sample.saveOptional(registries));
        }
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        operation = ForgingPlan.Operation.fromId(tag.getInt("Operation"));
        for (int i = 0; i <= OUTPUT; i++) {
            samples.set(i, ItemStack.parseOptional(registries, tag.getCompound("Sample" + i)));
        }
    }

    Direction back() { return getBlockState().getValue(ForgingTableBlock.FACING).getOpposite(); }

    private void pull(int missing) {
        BlockPos next = WorkshopFrame.rearNeighbor(this);
        if (next == null) return;
        var state = level.getBlockState(next);
        if (!state.is(Pyrion.TANK.get()) && !state.is(Pyrion.PIPE.get())) return;
        var source = level.getCapability(Capabilities.FluidHandler.BLOCK, next, back().getOpposite());
        if (source != null) FluidUtil.tryFluidTransfer(inlet, source, new FluidStack(Pyrion.SOURCE.get(), missing), true);
    }

    private boolean canResume(String selected, ForgingPlan plan) {
        if (savedPlan != null && savedPlan.isEmpty() && legacyRecipeMatches(selected, plan)) return true;
        if (!recipeId.equals(selected)) return false;
        // Reload rebuilds recipe objects. Compare the same definition used on disk only on rebind.
        if (current == plan) return true;
        var registries = level.registryAccess();
        var previous = current == null ? savedPlan : current.definition(registries);
        return previous != null && previous.equals(plan.definition(registries));
    }

    // Emptying a slot can make several partial recipes possible. Keep the active one
    // until an incompatible ingredient, a different full recipe or a reload replaces it.
    private RecipeHolder<ForgingPlan> selectPlan() {
        var holder = ForgingPlan.find(level, inventory);
        if ((progress == 0 && liftFraction == 0) || holder != null && holder.value().ready(inventory)) return holder;
        for (var previous : ForgingPlan.plans(level)) {
            if (previous.id().toString().equals(recipeId) && compatible(previous.value())) return previous;
        }
        return holder;
    }

    private boolean compatible(ForgingPlan plan) {
        for (int slot = 0; slot < OUTPUT; slot++) {
            var stack = inventory.getItem(slot);
            if (!stack.isEmpty() && !plan.allows(slot, stack)) return false;
        }
        return true;
    }

    int process(RecipeHolder<ForgingPlan> holder) {
        if (finished()) return FINISHED;
        var plan = holder == null ? null : holder.value();
        String selected = holder == null ? "" : holder.id().toString();
        boolean ready = plan != null && plan.ready(inventory);
        if (progress != 0 || liftFraction != 0) {
            if (plan == null || !canResume(selected, plan) || !ready && !compatible(plan)) {
                liftFraction = 0;
                progress = 0;
                setChanged();
            } else if (savedPlan != null) {
                progress = Math.clamp(progress, 0, plan.ticks - 1);
            }
        }
        savedPlan = null;
        current = plan;
        recipeId = selected;
        operation = ready ? plan.operation : ForgingPlan.Operation.GENERIC;
        if (plan == null) return ForgingPlan.hasInputs(inventory) ? PARTIAL : EMPTY;
        if (!ready) return MATERIALS;
        var out = inventory.getItem(OUTPUT);
        // Upgraded machines can carry unique data. Always require a free slot for them.
        if (!out.isEmpty()) {
            var result = plan.result();
            if (plan.upgrade || !ItemStack.isSameItemSameComponents(result, out)
                    || out.getCount() + result.getCount() > out.getMaxStackSize()) return BLOCKED;
        }
        if (stored < plan.cost && level.getGameTime() % 10 == 0) pull(plan.cost - stored);
        if (stored < plan.cost) return LIQUID;
        var drive = MechanicalDrive.input(this, 4);
        // A released hammer completes this blow even if the shaft disconnects.
        float rpm = drive.running() ? drive.rpm() : 0;
        int step = WorkshopMotion.step(progress, liftFraction, plan.ticks, rpm);
        if (step == 0) return drive.overloaded() ? 6 : 5;
        int work = liftFraction + step;
        liftFraction = work % WorkshopMotion.UNIT;
        if (WorkshopMotion.strikesAfter(progress, plan.ticks)) {
            int strike = WorkshopMotion.strikes((progress + 1f) / plan.ticks, plan.ticks);
            level.blockEvent(worldPosition, getBlockState().getBlock(), ForgingTableBlock.STRIKE,
                    operation.strikeEvent(strike));
        }
        if (advance(work / WorkshopMotion.UNIT, plan.ticks)) {
            var result = plan.assemble(inventory.getItem(0));
            result.grow(out.getCount());
            plan.consume(inventory);
            stored -= plan.cost;
            inventory.setItem(OUTPUT, result);
            nextStep = 0;
            // Count settlements, including multi-item results, independently of extraction.
            if (limit > 0 && ++completed == limit) {
                progress = liftFraction = 0;
                return FINISHED;
            }
        } else {
            nextStep = WorkshopMotion.step(progress, liftFraction, plan.ticks, rpm);
        }
        return WORKING;
    }

    static void tick(Level level, BlockPos pos, BlockState state, ForgingTable table) {
        table.status = table.finished() ? FINISHED : table.process(table.selectPlan());
        boolean active = table.status == WORKING;
        table.publish(table.current == null ? 1 : table.current.ticks,
                active ? table.nextStep / (double) WorkshopMotion.UNIT : 0,
                table.progress + table.liftFraction / (double) WorkshopMotion.UNIT);
        if (active != state.getValue(ForgingTableBlock.LIT)) {
            WorkshopFrame.light(level, pos, state, active);
        }
    }

    void packFluid(ItemStack item) {
        if (stored == 0) return;
        var tag = new CompoundTag();
        tag.putInt("Stored", stored);
        BlockItem.setBlockEntityData(item, getType(), tag);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int i = 0; i <= OUTPUT; i++) tag.put("Slot" + i, inventory.getItem(i).saveOptional(registries));
        tag.putInt("Stored", stored);
        tag.putInt("Progress", progress);
        if (limit > 0) {
            tag.putInt("OrderLimit", limit);
            tag.putInt("OrderCompleted", completed);
        }
        if (liftFraction != 0) tag.putInt("LiftFraction", liftFraction);
        if ((progress > 0 || liftFraction != 0) && (current != null || savedPlan != null)) {
            tag.putString("Plan", recipeId);
            tag.put("Definition", current == null ? savedPlan.copy() : current.definition(registries));
        }
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loading = true;
        try {
            for (int i = 0; i <= OUTPUT; i++) {
                inventory.setItem(i, ItemStack.parseOptional(registries, tag.getCompound("Slot" + i)));
            }
        } finally {
            loading = false;
        }
        refreshDisplay();
        stored = Math.clamp(tag.getInt("Stored"), 0, CAPACITY);
        limit = tag.getInt("OrderLimit");
        if (!LIMITS.contains(limit)) limit = 0;
        completed = Math.clamp(tag.getInt("OrderCompleted"), 0, limit);
        status = finished() ? FINISHED : EMPTY;
        nextStep = 0;
        current = null;
        recipeId = finished() ? "" : tag.getString("Plan");
        savedPlan = recipeId.isEmpty() ? null : tag.getCompound("Definition").copy();
        progress = savedPlan == null ? 0 : Math.max(0, tag.getInt("Progress"));
        liftFraction = savedPlan == null ? 0 : Math.clamp(tag.getInt("LiftFraction"), 0, WorkshopMotion.UNIT - 1);
    }
}
