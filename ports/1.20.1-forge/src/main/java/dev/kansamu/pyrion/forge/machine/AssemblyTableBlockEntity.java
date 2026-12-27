package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class AssemblyTableBlockEntity extends WorkshopMachine {
    public AssemblyTableBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeMachineRegistries.ASSEMBLY_TABLE_BLOCK_ENTITY, pos, state, Kind.ASSEMBLY_TABLE);
    }
}
