package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class SteelFurnaceBlockEntity extends WorkshopMachine {
    public SteelFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY, pos, state, Kind.STEEL_FURNACE);
    }
}
