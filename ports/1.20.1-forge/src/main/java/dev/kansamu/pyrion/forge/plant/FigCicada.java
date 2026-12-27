package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A small, stationary tree insect. Only nearby clients sample its short calls. */
final class FigCicada extends Block {
    static final DirectionProperty FACE = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape NORTH = box(4, 3, 12, 12, 13, 16);
    private static final VoxelShape SOUTH = box(4, 3, 0, 12, 13, 4);
    private static final VoxelShape EAST = box(0, 3, 4, 4, 13, 12);
    private static final VoxelShape WEST = box(12, 3, 4, 16, 13, 12);
    private long lastCall = -100;

    private final boolean shell;

    FigCicada(boolean shell) {
        super(propertiesFor(shell));
        this.shell = shell;
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.NORTH));
    }

    private static Properties propertiesFor(boolean shell) {
        var properties = Properties.of().noCollission().noOcclusion().instabreak();
        return shell ? properties.sound(SoundType.GRASS) : properties.noLootTable();
    }

    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        var face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) return null;
        var state = defaultBlockState().setValue(FACE, face);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override public BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACE, rotation.rotate(state.getValue(FACE)));
    }

    @Override public BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.setValue(FACE, mirror.mirror(state.getValue(FACE)));
    }

    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACE)) {
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        var face = state.getValue(FACE);
        var support = pos.relative(face.getOpposite());
        var backing = world.getBlockState(support);
        return shell ? backing.isFaceSturdy(world, support, face) : backing.is(PyrionForgeContentCoverageRegistries.BANNERFIG_LOG.get());
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor world, BlockPos pos, BlockPos update) {
        return side == state.getValue(FACE).getOpposite() && !canSurvive(state, world, pos)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    static boolean callingHours(long dayTime, boolean raining) {
        long time = Math.floorMod(dayTime, 24000L);
        return !raining && time >= 800 && time < 11700;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (shell || level.dimension() != PlantBlocks.WOODS || !callingHours(level.getDayTime(), level.isRaining())) return;
        long now = level.getGameTime();
        // Spread neighbouring calls out and cap the whole local chorus, even in dense groves.
        if (now >= lastCall && now - lastCall < 80) return;
        if (Math.floorMod(now + Mth.getSeed(pos), 320) >= 22 || !level.isEmptyBlock(pos.relative(state.getValue(FACE)))) return;
        lastCall = now;
        level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                PlantBlocks.sound("fig_cicada.call"), SoundSource.AMBIENT, 0.47F, 0.94F + random.nextFloat() * 0.12F, false);
    }
}
