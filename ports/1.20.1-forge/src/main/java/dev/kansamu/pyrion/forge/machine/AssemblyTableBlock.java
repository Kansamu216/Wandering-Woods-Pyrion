package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;

public final class AssemblyTableBlock extends WorkshopFrame {
    public AssemblyTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected net.minecraft.world.level.block.entity.BlockEntityType<? extends WorkshopMachine> machineType() {
        return PyrionForgeMachineRegistries.ASSEMBLY_TABLE_BLOCK_ENTITY;
    }

    @Override
    protected WorkshopMachine createMachine(
            net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        return new AssemblyTableBlockEntity(pos, state);
    }
}
