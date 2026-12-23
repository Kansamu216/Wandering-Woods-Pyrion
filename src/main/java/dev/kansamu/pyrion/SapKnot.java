package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class SapKnot extends Block {
    static final DirectionProperty FACE = BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty RIPE = BlockStateProperties.BERRIES;
    private static final VoxelShape NORTH = box(3, 1, 11, 13, 15, 16);
    private static final VoxelShape SOUTH = box(3, 1, 0, 13, 15, 5);
    private static final VoxelShape EAST = box(0, 1, 3, 5, 15, 13);
    private static final VoxelShape WEST = box(11, 1, 3, 16, 15, 13);

    SapKnot() {
        super(Properties.ofFullCopy(Blocks.HANGING_ROOTS).noCollission().noOcclusion()
                .lightLevel(state -> state.getValue(RIPE) ? 6 : 0));
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.NORTH).setValue(RIPE, true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, RIPE);
    }

    static void attach(WorldGenLevel world, BlockPos pos, Direction face) {
        var state = Pyrion.SAP_KNOT.get().defaultBlockState().setValue(FACE, face);
        if (world.ensureCanWrite(pos) && world.isEmptyBlock(pos) && state.canSurvive(world, pos)) {
            world.setBlock(pos, state, 2);
        }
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
        var support = pos.relative(state.getValue(FACE).getOpposite());
        return world.getBlockState(support).is(WorkshopTrees.BANNERFIG.log.get());
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor world, BlockPos pos, BlockPos update) {
        return side == state.getValue(FACE).getOpposite() && !canSurvive(state, world, pos)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                        Player player, BlockHitResult hit) {
        if (!state.getValue(RIPE)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && harvest(server, pos)) {
            ItemStack drop = new ItemStack(Pyrion.RING_RESIN.get());
            if (!player.addItem(drop)) player.drop(drop, false);
            var sound = level.dimension() == GroveTravel.WOODS ? AudioBank.get("grow.resin") : PyrionSounds.GROVE_RESIN.get();
            level.playSound(null, pos, sound, SoundSource.BLOCKS, .8f, .85f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static boolean harvest(ServerLevel world, BlockPos pos) {
        var current = world.getBlockState(pos);
        if (!current.is(Pyrion.SAP_KNOT.get()) || !current.getValue(RIPE) || !current.canSurvive(world, pos)) return false;
        if (!world.setBlockAndUpdate(pos, current.setValue(RIPE, false))) return false;
        world.scheduleTick(pos, current.getBlock(), 4800);
        return true;
    }

    @Override protected void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (!state.getValue(RIPE) && state.canSurvive(world, pos)) world.setBlockAndUpdate(pos, state.setValue(RIPE, true));
    }

    @Override public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
        if (!state.getValue(RIPE) || world.dimension() != GroveTravel.WOODS || world.isRaining()) return;
        var face = state.getValue(FACE);
        var front = pos.relative(face);
        if (!world.isEmptyBlock(front)) return;
        if (world.isDay()) {
            // Start at the lower edge of the resin, including knots on rotated trunks.
            var shape = state.getShape(world, pos);
            if (shape.isEmpty()) return;
            var bounds = shape.bounds();
            var lip = bounds.getCenter().relative(face, (face.getAxis() == Direction.Axis.X ? bounds.getXsize() : bounds.getZsize()) * .5 + .025);
            world.addParticle(net.minecraft.core.particles.ParticleTypes.DRIPPING_HONEY,
                    pos.getX() + lip.x, pos.getY() + bounds.minY, pos.getZ() + lip.z, 0, 0, 0);
            return;
        }
        if (!world.isNight()) return;
        int count = 2 + random.nextInt(2);
        for (int i = 0; i < count; i++) {
            world.addParticle(Pyrion.GROVE_FIREFLY.get(),
                    front.getX() + 0.2 + random.nextDouble() * 0.6,
                    front.getY() + 0.15 + random.nextDouble() * 0.7,
                    front.getZ() + 0.2 + random.nextDouble() * 0.6,
                    0.0, 0.0, 0.0);
        }
    }
}
