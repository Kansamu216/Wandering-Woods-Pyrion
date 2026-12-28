package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class KilnBlockEntity extends WorkshopMachine {
    private static final int BATCH = 250;
    private static final int TICKS = 100;
    private int heat;
    private boolean distilling;

    public KilnBlockEntity(BlockPos pos, BlockState state) {
        super(state.is(PyrionForgeMachineRegistries.KILN_CORE)
                        ? PyrionForgeMachineRegistries.KILN_CORE_BLOCK_ENTITY
                        : PyrionForgeMachineRegistries.KILN_BLOCK_ENTITY,
                pos,
                state,
                Kind.KILN);
    }

    @Override
    protected ProcessingPlan resolveProcessingPlan() {
        ProcessingPlan dataPlan = KilnRecipeAccess.find(
                level,
                getItem(WorkshopMachine.INPUT),
                getItem(WorkshopMachine.AUXILIARY));
        return dataPlan == null ? super.resolveProcessingPlan() : dataPlan;
    }

    @Override
    protected boolean acceptsInput(ItemStack stack) {
        return stack.is(PyrionForgeRegistries.PYRION_CRYSTAL.get())
                || super.acceptsInput(stack) || KilnRecipeAccess.hasRecipe(level, stack);
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        if (slot == AUXILIARY && (getItem(INPUT).isEmpty() || crystalLoaded())) {
            return ForgeHooks.getBurnTime(stack, RecipeType.SMELTING) > 0;
        }
        return super.isItemValid(slot, stack);
    }

    private boolean crystalLoaded() {
        return getItem(INPUT).is(PyrionForgeRegistries.PYRION_CRYSTAL.get());
    }

    @Override
    public int duration() {
        return crystalLoaded() ? TICKS : super.duration();
    }

    @Override
    public Component status() {
        if (crystalLoaded() && progress() > 0)
            return Component.translatable("message.pyrion.machine.working", progress(), TICKS);
        return super.status();
    }

    // Transfer only to loaded neighbours. A blocked outlet keeps the previous batch intact.
    private boolean discharge(FluidStack batch) {
        boolean connected = false;
        for (Direction side : Direction.values()) {
            var pos = worldPosition.relative(side);
            if (!level.hasChunkAt(pos)) continue;
            var target = level.getBlockEntity(pos);
            if (target == null || target instanceof KilnBlockEntity) continue;
            var handler = target.getCapability(ForgeCapabilities.FLUID_HANDLER, side.getOpposite()).orElse(null);
            if (handler == null || handler.fill(batch, IFluidHandler.FluidAction.SIMULATE) <= 0) continue;
            connected = true;
            if (fluidAmount() > 0 && fluid().isFluidEqual(batch)) {
                FluidUtil.tryFluidTransfer(handler, fluidHandler(), batch, true);
            }
            if (fluidAmount() == 0) break;
        }
        return connected;
    }

    @Override
    protected void tickServer() {
        boolean crystal = crystalLoaded();
        if (distilling != crystal) {
            distilling = crystal;
            resetProgress();
        }
        if (!crystal && fluidAmount() == 0) {
            super.tickServer();
            return;
        }
        var batch = new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), BATCH);
        boolean connected = discharge(batch);
        if (!crystal) {
            super.tickServer();
            return;
        }
        if (!connected || fluidAmount() != 0) {
            updateLitState(false);
            return;
        }
        if (heat <= 0) {
            ItemStack fuel = getItem(AUXILIARY);
            heat = ForgeHooks.getBurnTime(fuel, RecipeType.SMELTING);
            if (heat <= 0) {
                updateLitState(false);
                return;
            }
            var remainder = fuel.getCraftingRemainingItem();
            inventory().extractItem(AUXILIARY, 1, false);
            if (!remainder.isEmpty()) {
                if (getItem(AUXILIARY).isEmpty()) inventory().setStackInSlot(AUXILIARY, remainder);
                else net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX() + .5,
                        worldPosition.getY() + 1, worldPosition.getZ() + .5, remainder);
            }
        }
        heat--;
        advanceFluidBatch(TICKS, () -> {
            inventory().extractItem(INPUT, 1, false);
            fluidHandler().fill(batch, IFluidHandler.FluidAction.EXECUTE);
            discharge(batch);
        });
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Heat", heat);
        tag.putBoolean("Distilling", distilling);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        heat = Math.max(0, tag.getInt("Heat"));
        distilling = tag.getBoolean("Distilling");
    }
}
