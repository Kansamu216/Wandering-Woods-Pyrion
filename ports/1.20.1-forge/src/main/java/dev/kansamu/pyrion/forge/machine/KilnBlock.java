package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;

public final class KilnBlock extends WorkshopFrame {
    public KilnBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected net.minecraft.world.level.block.entity.BlockEntityType<? extends WorkshopMachine> machineType() {
        return PyrionForgeMachineRegistries.KILN_BLOCK_ENTITY;
    }

    @Override
    protected net.minecraft.world.level.block.entity.BlockEntityType<? extends WorkshopMachine> machineType(
            net.minecraft.world.level.block.state.BlockState state) {
        return state.is(PyrionForgeMachineRegistries.KILN_CORE)
                ? PyrionForgeMachineRegistries.KILN_CORE_BLOCK_ENTITY
                : PyrionForgeMachineRegistries.KILN_BLOCK_ENTITY;
    }

    @Override
    protected WorkshopMachine createMachine(
            net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        return new KilnBlockEntity(pos, state);
    }
}
