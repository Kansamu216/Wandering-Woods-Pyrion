package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
        return shell ? properties.sound(PyrionSounds.LEAF) : properties.noLootTable();
    }

    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        var face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) return null;
        var state = defaultBlockState().setValue(FACE, face);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACE, rotation.rotate(state.getValue(FACE)));
    }

    @Override protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.setValue(FACE, mirror.mirror(state.getValue(FACE)));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACE)) {
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        var face = state.getValue(FACE);
        var support = pos.relative(face.getOpposite());
        var backing = world.getBlockState(support);
        return shell ? backing.isFaceSturdy(world, support, face) : backing.is(WorkshopTrees.BANNERFIG.log.get());
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor world, BlockPos pos, BlockPos update) {
        return side == state.getValue(FACE).getOpposite() && !canSurvive(state, world, pos)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    static void decorate(WorldGenLevel world, BlockPos foot, boolean ancient) {
        long pattern = Mth.getSeed(foot) ^ world.getSeed() ^ 0x51A48C13L;
        if (ancient ? Math.floorMod(pattern, 3) == 0 : Math.floorMod(pattern, 5) != 0) return;
        var center = foot.above((ancient ? 5 : 2) + (int) ((pattern >>> 4) & 1));
        var face = Direction.from2DDataValue((int) (pattern >>> 7) & 3);
        for (int turn = 0; turn < 4; turn++, face = face.getClockWise()) {
            var pos = center.relative(face, ancient ? 3 : 1);
            if ((pos.getX() >> 4) != (foot.getX() >> 4) || (pos.getZ() >> 4) != (foot.getZ() >> 4)) continue;
            if (!world.ensureCanWrite(pos) || !world.isEmptyBlock(pos)) continue;
            var state = Pyrion.FIG_CICADA.get().defaultBlockState().setValue(FACE, face);
            if (!state.canSurvive(world, pos) || !world.setBlock(pos, state, 2)) continue;
            if ((pattern & 2L) == 0) placeShell(world, foot, face.getOpposite(), ancient);
            return;
        }
    }

    // Keep the shell on the same tree and within its generating chunk.
    private static void placeShell(WorldGenLevel world, BlockPos foot, Direction face, boolean ancient) {
        int radius = ancient ? 3 : 1;
        for (int height = 1; height <= (ancient ? 4 : 2); height++) {
            var pos = foot.above(height).relative(face, radius);
            if ((pos.getX() >> 4) != (foot.getX() >> 4) || (pos.getZ() >> 4) != (foot.getZ() >> 4)) return;
            if (!world.ensureCanWrite(pos) || !world.isEmptyBlock(pos)) continue;
            if (!world.getBlockState(pos.relative(face.getOpposite())).is(WorkshopTrees.BANNERFIG.log.get())) continue;
            var shell = Pyrion.CICADA_SHELL.get().defaultBlockState().setValue(FACE, face);
            if (shell.canSurvive(world, pos) && world.setBlock(pos, shell, 2)) return;
        }
    }

    static boolean callingHours(long dayTime, boolean raining) {
        long time = Math.floorMod(dayTime, 24000L);
        return !raining && time >= 800 && time < 11700;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (shell || level.dimension() != GroveTravel.WOODS || !callingHours(level.getDayTime(), level.isRaining())) return;
        long now = level.getGameTime();
        // Spread neighbouring calls out and cap the whole local chorus, even in dense groves.
        if (now >= lastCall && now - lastCall < 80) return;
        if (Math.floorMod(now + Mth.getSeed(pos), 320) >= 22 || !level.isEmptyBlock(pos.relative(state.getValue(FACE)))) return;
        lastCall = now;
        level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                PyrionSounds.CICADA.get(), SoundSource.AMBIENT, 0.47F, 0.94F + random.nextFloat() * 0.12F, false);
    }
}
