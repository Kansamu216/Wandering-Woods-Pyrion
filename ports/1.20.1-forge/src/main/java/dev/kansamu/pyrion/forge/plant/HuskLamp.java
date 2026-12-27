package dev.kansamu.pyrion.forge.plant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class HuskLamp extends Block {
    static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape SHAPE = box(2, 1, 2, 14, 16, 14);

    HuskLamp() {
        super(Properties.of().noCollission().noOcclusion().strength(.25f).sound(SoundType.WOOD)
                .lightLevel(state -> state.getValue(OPEN) ? 14 : 8));
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return Driftfruit.host(level.getBlockState(pos.above())) || Block.canSupportCenter(level, pos.above(), Direction.DOWN);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor world,
                                                BlockPos pos, BlockPos changed) {
        return side == Direction.UP && !canSurvive(state, world, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    private static boolean open(Level level, BlockPos pos) {
        return level.isNight() || level.isRaining() || level.getBrightness(LightLayer.SKY, pos) < 8;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(OPEN, open(context.getLevel(), context.getClickedPos()));
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 20 + level.random.nextInt(20));
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean next = open(level, pos);
        if (state.getValue(OPEN) != next) level.setBlockAndUpdate(pos, state.setValue(OPEN, next));
        level.scheduleTick(pos, this, 60 + random.nextInt(40));
    }
}
