package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

final class PyrionPipeBlock extends Block {
    private static final BooleanProperty[] CONNECTIONS = {BlockStateProperties.DOWN, BlockStateProperties.UP,
            BlockStateProperties.NORTH, BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.EAST};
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

    PyrionPipeBlock() {
        super(Properties.of().strength(1.5F).sound(SoundType.DECORATED_POT).noOcclusion());
        BlockState state = stateDefinition.any();
        for (BooleanProperty property : CONNECTIONS) state = state.setValue(property, false);
        registerDefaultState(state);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONNECTIONS);
    }

    private BlockState updateConnections(Level level, BlockPos pos, BlockState state) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            boolean connected = level.isLoaded(next) && (level.getBlockState(next).is(this)
                    || level.getCapability(Capabilities.FluidHandler.BLOCK, next, side.getOpposite()) != null);
            state = state.setValue(CONNECTIONS[side.ordinal()], connected);
        }
        return state;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return updateConnections(context.getLevel(), context.getClickedPos(), defaultBlockState());
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this)) neighborChanged(state, level, pos, this, pos, moving);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos changed, boolean moving) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 1);
    }

    @Override protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        BlockState next = updateConnections(level, pos, state);
        if (next != state) level.setBlock(pos, next, Block.UPDATE_CLIENTS);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction side : Direction.values()) {
            if (state.getValue(CONNECTIONS[side.ordinal()])) mask |= 1 << side.ordinal();
        }
        return SHAPES[mask];
    }
}
