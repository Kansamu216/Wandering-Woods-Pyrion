package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlock;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

final class SailHub extends KineticBlock {
    static final DirectionProperty FRONT = BlockStateProperties.FACING;
    static final BooleanProperty TOP = BooleanProperty.create("top");

    SailHub(Properties properties) {
        super(Kind.SAIL_HUB, properties);
        registerDefaultState(defaultBlockState().setValue(TOP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FRONT, TOP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FRONT, context.getClickedFace());
    }
}
