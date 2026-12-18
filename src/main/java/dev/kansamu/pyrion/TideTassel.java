package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The luminous ends of the fronds are themselves the propagules. */
final class TideTassel extends BushBlock implements BonemealableBlock {
    private static final MapCodec<TideTassel> CODEC = simpleCodec(TideTassel::new);
    static final BooleanProperty HANGING = BooleanProperty.create("hanging");
    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 16, 13);

    TideTassel(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HANGING, false));
    }

    @Override public MapCodec<TideTassel> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HANGING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level = context.getLevel();
        var p = context.getClickedPos();
        if (!Tidewillow.water(level.getBlockState(p))) return null;
        boolean hanging = context.getClickedFace() == Direction.DOWN && level.getBlockState(p.above()).is(Tidewillow.LEAVES.get());
        return defaultBlockState().setValue(HANGING, hanging);
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HANGING)) return level.getBlockState(pos.above()).is(Tidewillow.LEAVES.get());
        return Tidewillow.bed(level.getBlockState(pos.below()));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override protected FluidState getFluidState(BlockState state) {
        return Fluids.WATER.getSource(false);
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
                                               LevelAccessor level, BlockPos pos, BlockPos other) {
        level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, direction, neighbour, level, pos, other);
    }

    @Override protected boolean isRandomlyTicking(BlockState state) { return !state.getValue(HANGING); }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(7) == 0 && level.isAreaLoaded(pos, 5)) performBonemeal(level, random, pos, state);
    }

    @Override public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        if (state.getValue(HANGING)) return false;
        for (int i = 1; i <= Tidewillow.MIN_HEIGHT + Tidewillow.CROWN_RISE; i++) {
            if (!Tidewillow.water(level.getBlockState(pos.above(i)))) return false;
        }
        return true;
    }

    @Override public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (!isValidBonemealTarget(level, pos, state)) return;
        int height = Tidewillow.MIN_HEIGHT;
        int target = 9 + random.nextInt(7);
        while (height < target && Tidewillow.water(level.getBlockState(pos.above(height + 1 + Tidewillow.CROWN_RISE)))) height++;
        Tidewillow.grow(level, pos, height, random);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(HANGING) && random.nextInt(13) == 0) {
            level.addParticle(ParticleTypes.BUBBLE, pos.getX() + .5, pos.getY() + .35, pos.getZ() + .5, 0, .025, 0);
        }
    }
}
