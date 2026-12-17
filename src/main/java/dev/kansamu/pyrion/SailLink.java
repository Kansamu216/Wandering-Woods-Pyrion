package dev.kansamu.pyrion;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class SailLink extends Block {
    // Bits in Direction order. Legacy blocks need one neighbor scan.
    static final int UNFITTED = 64;
    static final IntegerProperty LINKS = IntegerProperty.create("links", 0, UNFITTED);

    SailLink(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(defaultBlockState().setValue(LINKS, UNFITTED));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LINKS);
    }

    static BlockState fit(BlockState state, BlockPos pos, Function<BlockPos,BlockState> lookup, boolean rotating) {
        int mask = 0;
        boolean spar = state.is(Pyrion.SPAR.get());
        for (var side : Direction.values()) {
            var next = pos.relative(side);
            var other = lookup.apply(next);
            boolean connects = rotating && next.equals(BlockPos.ZERO);
            if (other != null) {
                connects = other.is(state.getBlock()) || other.is(spar ? Pyrion.CANVAS.get() : Pyrion.STILL.get());
                if (!spar && other.is(Pyrion.STILL.get())) connects = CondenserBlock.inlet(other);
                if (SailHub.bearing(other)) {
                    var front = other.getValue(SailHub.FRONT);
                    connects = spar ? front == side.getOpposite() : front.getAxis() != side.getAxis();
                }
            }
            if (connects) mask |= 1 << side.ordinal();
        }
        return state.setValue(LINKS, mask);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return fit(defaultBlockState(), context.getClickedPos(), context.getLevel()::getBlockState, false);
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos adjacent) {
        return fit(state, pos, level::getBlockState, false);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        if (!level.isClientSide && state.getValue(LINKS) == UNFITTED) level.scheduleTick(pos, this, 1);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        var fitted = fit(state, pos, level::getBlockState, false);
        if (fitted != state) level.setBlock(pos, fitted, Block.UPDATE_CLIENTS);
    }

    static VoxelShape shape(BlockState state) {
        return PyrionPipeBlock.connectedShape(state.getValue(LINKS) & 63);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }
}
