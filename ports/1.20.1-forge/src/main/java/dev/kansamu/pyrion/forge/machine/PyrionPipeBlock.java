package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

public final class PyrionPipeBlock extends BaseEntityBlock {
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

    public PyrionPipeBlock(Properties properties) {
        super(properties.noOcclusion());
        BlockState state = stateDefinition.any();
        for (BooleanProperty property : CONNECTIONS) state = state.setValue(property, false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONNECTIONS);
    }

    private boolean connects(Level level, BlockPos next, Direction face) {
        if (!level.isLoaded(next)) return false;
        BlockState neighbor = level.getBlockState(next);
        if (neighbor.is(this)) return true;
        BlockEntity entity = level.getBlockEntity(next);
        if (entity == null || !entity.getCapability(ForgeCapabilities.FLUID_HANDLER, face).isPresent()) {
            return false;
        }
        if (!neighbor.is(PyrionForgeContentCoverageRegistries.MECHANICAL_BREW_POT.get())) return true;
        // MechanicalBrewPot's 3x2 base has FLUID_IN at the back center (cell 4), separate from WATER_IN.
        return neighbor.getBlock().getStateDefinition().getProperty("cell") instanceof IntegerProperty cell
                && neighbor.getValue(cell) == 4 && neighbor.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                && face == neighbor.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
    }

    private BlockState updateConnections(Level level, BlockPos pos, BlockState state) {
        for (Direction side : Direction.values()) {
            state = state.setValue(CONNECTIONS[side.ordinal()], connects(level, pos.relative(side), side.getOpposite()));
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return updateConnections(context.getLevel(), context.getClickedPos(), defaultBlockState());
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this)) neighborChanged(state, level, pos, this, pos, moving);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos changed, boolean moving) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 1);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState next = updateConnections(level, pos, state);
        if (next != state) level.setBlock(pos, next, Block.UPDATE_CLIENTS);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PyrionPipeBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return createTickerHelper(
                type,
                PyrionForgeMachineRegistries.PYRION_PIPE_BLOCK_ENTITY,
                PyrionPipeBlockEntity::serverTick);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction side : Direction.values()) {
            if (state.getValue(CONNECTIONS[side.ordinal()])) mask |= 1 << side.ordinal();
        }
        return SHAPES[mask];
    }
}
