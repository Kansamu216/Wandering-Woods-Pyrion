package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

final class AssemblyTable extends WorkshopMachine {
    private static final int OUTPUT = EquipmentAssembly.OUTPUT;
    private static final int PREVIEW = EquipmentAssembly.PREVIEW;
    private int cost;
    private float rpm;
    private ItemStack display = ItemStack.EMPTY;
    private ItemStack fitting = ItemStack.EMPTY;
    private int gauge;
    private boolean refresh = true;
    final SimpleContainer inventory = new SimpleContainer(EquipmentAssembly.RETURN + 1) {
        @Override public boolean stillValid(Player player) {
            return !isRemoved() && Container.stillValidBlockEntity(AssemblyTable.this, player);
        }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot < OUTPUT && !job.active();
        }
    };
    // No copied input stacks between the menu and the job. The preview never enters the save data.
    private final EquipmentAssembly job = new EquipmentAssembly(inventory.getItems());
    final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> job.stored();
                case 1 -> cost;
                case 2 -> job.progress();
                case 3 -> status();
                case 4 -> Math.round(rpm);
                default -> 0;
            };
        }
        @Override public void set(int index, int value) {}
        @Override public int getCount() { return 5; }
    };
    final IFluidHandler inlet = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? EquipmentAssembly.CAPACITY : 0; }
        @Override public FluidStack getFluidInTank(int tank) {
            return tank == 0 && job.stored() > 0 ? new FluidStack(Pyrion.SOURCE.get(), job.stored()) : FluidStack.EMPTY;
        }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank == 0 && Tank.isPyrion(stack); }
        @Override public int fill(FluidStack stack, FluidAction action) {
            if (!isFluidValid(0, stack) || isRemoved()) return 0;
            int amount = job.fill(stack.getAmount(), action.simulate());
            if (amount > 0 && action.execute()) {
                setChanged();
                updateGauge();
            }
            return amount;
        }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
    };

    AssemblyTable(BlockPos pos, BlockState state) {
        super(Pyrion.ASSEMBLY_BE.get(), pos, state);
        inventory.addListener(items -> {
            setChanged();
            if (level != null && !level.isClientSide) refreshPreview();
        });
    }

    private int status() {
        if (!inventory.getItem(OUTPUT).isEmpty()) return 5;
        if (!inventory.getItem(EquipmentAssembly.RETURN).isEmpty()) return 6;
        if (job.active()) return rpm == 0 ? 3 : 4;
        if (inventory.getItem(PREVIEW).isEmpty()) return 0;
        return job.stored() < cost ? 1 : 2;
    }

    private void refreshPreview() {
        refresh = false;
        var preview = job.preview(level);
        cost = preview.cost();
        inventory.getItems().set(PREVIEW, preview.result());
        updateGauge();
        var piece = inventory.getItem(inventory.getItem(OUTPUT).isEmpty() ? 0 : OUTPUT);
        var result = job.active() ? preview.result() : ItemStack.EMPTY;
        if (ItemStack.matches(display, piece) && ItemStack.matches(fitting, result)) return;
        display = piece.copy();
        fitting = result.copy();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void start(EquipmentAssembly.Operation operation) {
        if (level == null || isRemoved() || !job.start(level, operation)) return;
        refreshPreview();
        setChanged();
        cue(START, 0);
    }

    static void tick(Level level, BlockPos pos, BlockState state, AssemblyTable table) {
        if (table.refresh || !table.job.active() && !table.inventory.getItem(0).isEmpty() && level.getGameTime() % 20 == 0) {
            table.refreshPreview();
        }
        if (!table.job.active()) {
            if (table.status() == 1 && level.getGameTime() % 10 == 0) AssemblyBlock.pull(table, table.cost);
            if (state.getValue(WorkshopFrame.LIT)) WorkshopFrame.light(level, pos, state, false);
            return;
        }
        var line = MechanicalDrive.input(table, MechanicalDrive.loadFor(state));
        table.rpm = line.running() ? line.rpm() : 0;
        int before = table.job.progress();
        if (table.job.tick(level, table.rpm, line.overloaded())) table.setChanged();
        if (table.job.progress() > before) table.contactSound(before, table.job.progress());
        if (!table.job.active()) {
            table.rpm = 0;
            table.refreshPreview();
            if (table.status() == 5) {
                table.cue(FINISH, 0);
            }
        }
        boolean moving = table.rpm != 0;
        if (state.getValue(WorkshopFrame.LIT) != moving) WorkshopFrame.light(level, pos, state, moving);
        table.publish(EquipmentAssembly.WORK, table.job.workRate(table.rpm), table.job.progress());
    }

    ItemStack display() { return display; }
    ItemStack fitting() { return fitting; }

    private void contactSound(int before, int after) {
        var passes = AssemblyMotion.of(display).passes(EquipmentAssembly.operation(display, fitting));
        for (int i = 0; i < passes.length; i++) {
            var pass = passes[i];
            int contact = Math.round(pass.start() * EquipmentAssembly.WORK);
            if (before >= contact || after < contact) continue;
            cue(pass.tracing() ? TRACE : FIT, i);
        }
    }

    private static final int START = 41, FIT = 42, TRACE = 43, FINISH = 44;

    private void cue(int event, int pass) {
        level.blockEvent(worldPosition, getBlockState().getBlock(), event, pass);
    }

    @Override public boolean triggerEvent(int event, int pass) {
        if (event < START || event > FINISH) return super.triggerEvent(event, pass);
        if (level != null && level.isClientSide) {
            var sound = switch (event) {
                case FINISH -> AudioBank.get("forge.precision");
                case TRACE -> PyrionSounds.WORKSHOP_INLAY.get();
                default -> PyrionSounds.WORKSHOP_FIT.get();
            };
            float pitch = event == START ? .8f : event == FINISH ? 1f : .9f + .12f * pass;
            WorkshopAudio.play(level, worldPosition.getCenter(), sound, event == FIT || event == TRACE ? .38f : .55f,
                    pitch, event == FINISH ? 32 : 8);
        }
        return true;
    }

    float liquidFraction() { return gauge / 32f; }

    static int gaugeLevel(int stored) {
        // Quantize to a quarter texel so trickle feeds do not send a packet for every mB.
        return (stored * 32 + EquipmentAssembly.CAPACITY - 1) / EquipmentAssembly.CAPACITY;
    }

    private void updateGauge() {
        int next = gaugeLevel(job.stored());
        if (gauge == next) return;
        gauge = next;
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    void packFluid(ItemStack item) {
        if (job.stored() == 0) return;
        var tag = new CompoundTag();
        tag.putInt("Stored", job.stored());
        BlockItem.setBlockEntityData(item, getType(), tag);
    }

    void restoreFluid(ItemStack item) {
        var data = item.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data != null && job.stored() == 0) job.fill(data.copyTag().getInt("Stored"), false);
    }

    void dropContents() {
        inventory.getItems().set(PREVIEW, ItemStack.EMPTY);
        Containers.dropContents(level, worldPosition, inventory);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registry) {
        super.saveAdditional(tag, registry);
        tag.merge(job.save(registry));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registry) {
        super.loadAdditional(tag, registry);
        job.load(tag, registry);
        rpm = 0;
        refresh = true;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.put("Display", display.saveOptional(registry));
        if (!fitting.isEmpty()) tag.put("Fitting", fitting.save(registry));
        tag.putInt("Gauge", gauge);
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registry) {
        super.handleUpdateTag(tag, registry);
        display = ItemStack.parseOptional(registry, tag.getCompound("Display"));
        fitting = ItemStack.parseOptional(registry, tag.getCompound("Fitting"));
        gauge = tag.getInt("Gauge");
    }
}
