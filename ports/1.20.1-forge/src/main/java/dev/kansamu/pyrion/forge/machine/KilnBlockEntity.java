package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class KilnBlockEntity extends WorkshopMachine {
    public KilnBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeMachineRegistries.KILN_BLOCK_ENTITY, pos, state, Kind.KILN);
    }
}
