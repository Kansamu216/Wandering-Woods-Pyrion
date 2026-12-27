package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class SteelFurnaceBlockEntity extends WorkshopMachine {
    public SteelFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(state.is(PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE)
                        ? PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE_BLOCK_ENTITY
                        : PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY,
                pos,
                state,
                Kind.STEEL_FURNACE);
    }

    @Override
    protected ProcessingPlan resolveProcessingPlan() {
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
}
