package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.RangedWrapper;

public final class AssemblyTableBlockEntity extends WorkshopMachine {
    public static final int MATERIAL_COUNT = 9;
    private static final String JOB = "DrivenAssembly";
    private CompoundTag active;
    private LazyOptional<IItemHandler> legacySlots = legacyView();

    public AssemblyTableBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeMachineRegistries.ASSEMBLY_TABLE_BLOCK_ENTITY, pos, state, Kind.ASSEMBLY_TABLE);
        inventory().setSize(MATERIAL_COUNT + 2);
    }

    // Keep the original input, first material and output at 0, 1 and 2.
    public static int materialSlot(int cell) {
        if (cell < 0 || cell >= MATERIAL_COUNT) throw new IndexOutOfBoundsException(cell);
        return cell == 0 ? AUXILIARY : OUTPUT + cell;
    }

    private boolean extraSlotsEmpty() {
        for (int slot = OUTPUT + 1; slot < inventory().getSlots(); slot++) {
            if (!getItem(slot).isEmpty()) return false;
        }
        return true;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        if (slot < INPUT || slot == OUTPUT || slot >= inventory().getSlots() || stack.isEmpty()) return false;
        if (super.isItemValid(slot, stack) && extraSlotsEmpty()) {
            int other = slot == INPUT ? AUXILIARY : INPUT;
            if (getItem(other).isEmpty() || super.isItemValid(other, getItem(other))) return true;
        }
        return DrivenEquipmentAssembly.accepts(this, slot, stack);
    }

    @Override
    protected ProcessingPlan resolveProcessingPlan() {
        var match = DrivenEquipmentAssembly.find(this);
        if (level != null && !level.isClientSide) {
            CompoundTag definition = match == null ? null : match.definition();
            if (!java.util.Objects.equals(active, definition)) resetProgress();
            active = definition;
        }
        if (match != null) return match.plan();
        return extraSlotsEmpty() ? super.resolveProcessingPlan() : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (active != null && progress() > 0) tag.put(JOB, active.copy());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        active = tag.contains(JOB) ? tag.getCompound(JOB).copy() : null;
    }

    // Existing unsided automation expects three slots. Sided ports expose the full grid.
    private LazyOptional<IItemHandler> legacyView() {
        return LazyOptional.of(() -> new RangedWrapper(inventory(), INPUT, OUTPUT + 1));
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (side == null && cap == ForgeCapabilities.ITEM_HANDLER) return legacySlots.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        legacySlots.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        legacySlots = legacyView();
    }
}
