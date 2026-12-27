package dev.kansamu.pyrion.forge.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

final class Stonewood extends RotatedPillarBlock {
    static final BooleanProperty PLACED = BooleanProperty.create("placed");

    Stonewood(Properties properties) {
        super(properties);
        // Canyon generation and older chunk palettes use the default. Every item placement spends the roll.
        registerDefaultState(defaultBlockState().setValue(PLACED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PLACED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(PLACED, true);
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        // Some placers write the default state directly. Canyon generation writes protochunks, which skip onPlace.
        if (!moving && !previous.is(this) && !state.getValue(PLACED)) {
            level.setBlockAndUpdate(pos, state.setValue(PLACED, true));
        }
    }
}
