package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;

public final class SteelFurnaceBlock extends WorkshopFrame {
    public SteelFurnaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected net.minecraft.world.level.block.entity.BlockEntityType<? extends WorkshopMachine> machineType() {
        return PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY;
    }

    @Override
    protected net.minecraft.world.level.block.entity.BlockEntityType<? extends WorkshopMachine> machineType(
            net.minecraft.world.level.block.state.BlockState state) {
        return state.is(PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE)
                ? PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE_BLOCK_ENTITY
                : PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY;
    }

    @Override
    protected WorkshopMachine createMachine(
            net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        return new SteelFurnaceBlockEntity(pos, state);
    }
}
