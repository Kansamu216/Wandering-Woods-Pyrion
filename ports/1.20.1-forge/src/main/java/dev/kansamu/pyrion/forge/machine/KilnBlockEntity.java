package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class KilnBlockEntity extends WorkshopMachine {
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
        return super.acceptsInput(stack) || KilnRecipeAccess.hasRecipe(level, stack);
    }
}
