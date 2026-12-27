package dev.kansamu.pyrion.forge;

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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class SailLink extends Block {
    // Bits in Direction order. Legacy blocks need one neighbor scan.
    static final int UNFITTED = 64;
    static final IntegerProperty LINKS = IntegerProperty.create("links", 0, UNFITTED);

    private static final VoxelShape[] SHAPES = new VoxelShape[64];
    static {
        VoxelShape center = box(5, 5, 5, 11, 11, 11);
        VoxelShape[] arms = new VoxelShape[6];
        for (Direction side : Direction.values()) {
            double[] min = {6, 6, 6};
            double[] max = {10, 10, 10};
            int axis = side.getAxis().choose(0, 1, 2);
            boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            min[axis] = positive ? 11 : 0;
            max[axis] = positive ? 16 : 5;
            VoxelShape arm = box(min[0], min[1], min[2], max[0], max[1], max[2]);
            for (int i = 0; i < 3; i++) {
                min[i] = i == axis ? (positive ? 11 : 2.75) : 5.625;
                max[i] = i == axis ? (positive ? 13.25 : 5) : 10.375;
            }
            arms[side.ordinal()] = Shapes.or(arm, box(min[0], min[1], min[2], max[0], max[1], max[2]));
        }
        for (int mask = 0; mask < SHAPES.length; mask++) {
            VoxelShape shape = center;
            for (Direction side : Direction.values()) {
                if ((mask & (1 << side.ordinal())) != 0) shape = Shapes.or(shape, arms[side.ordinal()]);
            }
            SHAPES[mask] = shape;
        }
    }

    SailLink(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(defaultBlockState().setValue(LINKS, UNFITTED));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LINKS);
    }

    static BlockState fit(BlockState state, BlockPos pos, Function<BlockPos,BlockState> lookup) {
        int mask = 0;
        boolean spar = state.is(PyrionForgeExtendedRegistries.SAIL_SPAR.get());
        for (var side : Direction.values()) {
            var next = pos.relative(side);
            var other = lookup.apply(next);
            boolean connects = false;
            if (other != null) {
                connects = other.is(state.getBlock()) || other.is(spar ? PyrionForgeExtendedRegistries.SAIL_CANVAS.get()
                        : PyrionForgeExtendedRegistries.MIST_STILL.get());
                if (!spar && other.is(PyrionForgeExtendedRegistries.MIST_STILL.get())) {
                    // The single-cell Forge still represents the mainline inlet at cell zero.
                    var cell = other.getBlock().getStateDefinition().getProperty("cell");
                    if (cell instanceof IntegerProperty index) {
                        int i = other.getValue(index);
                        connects = i == 0 || i > 4;
                    }
                }
                if (other.getBlock() instanceof SailHub) {
                    var front = other.getValue(SailHub.FRONT);
                    connects = spar ? front == side.getOpposite() : front.getAxis() != side.getAxis();
                }
            }
            if (connects) mask |= 1 << side.ordinal();
        }
        return state.setValue(LINKS, mask);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return fit(defaultBlockState(), context.getClickedPos(), context.getLevel()::getBlockState);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos adjacent) {
        return fit(state, pos, level::getBlockState);
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        if (!level.isClientSide && state.getValue(LINKS) == UNFITTED) level.scheduleTick(pos, this, 1);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        var fitted = fit(state, pos, level::getBlockState);
        if (fitted != state) level.setBlock(pos, fitted, Block.UPDATE_CLIENTS);
    }

    static VoxelShape shape(BlockState state) {
        return SHAPES[state.getValue(LINKS) & 63];
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }
}
