package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;

final class PearlReefBlock extends Block {
    private static final MapCodec<PearlReefBlock> CODEC = simpleCodec(PearlReefBlock::new);
    private static final BooleanProperty PLACED = BooleanProperty.create("placed");

    PearlReefBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PLACED, false));
    }

    @Override protected MapCodec<PearlReefBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PLACED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        // RenewableSites matches the natural state exactly. A placed reef must neither
        // settle a pending passage timer nor start one when broken.
        var state = defaultBlockState();
        return context.getLevel().dimension() == GroveTravel.WOODS && RenewableSites.passage(context.getClickedPos())
                ? state.setValue(PLACED, true) : state;
    }

    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                                  boolean willHarvest, FluidState fluid) {
        boolean removed = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        // Wrong tools skip BlockDropsEvent. Record the removal before the water returns.
        if (removed && !willHarvest && level instanceof ServerLevel server && player instanceof ServerPlayer
                && !player.isCreative() && !player.isSpectator() && !state.getValue(PLACED)
                && RenewableSites.passage(pos)) {
            ResourceRenewal.recordHarvest(server, pos, state);
        }
        return removed;
    }
}
