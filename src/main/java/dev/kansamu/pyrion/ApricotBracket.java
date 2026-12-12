package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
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

/** A fan of fruiting bodies growing out from a single bannerfig log. */
final class ApricotBracket extends Block {
    static final DirectionProperty FACE = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape NORTH = box(1, 2, 7, 15, 14, 16);
    private static final VoxelShape SOUTH = box(1, 2, 0, 15, 14, 9);
    private static final VoxelShape EAST = box(0, 2, 1, 9, 14, 15);
    private static final VoxelShape WEST = box(7, 2, 1, 16, 14, 15);

    ApricotBracket() {
        super(Properties.ofFullCopy(Blocks.BROWN_MUSHROOM).noCollission().noOcclusion()
                .lightLevel(state -> 0).noLootTable());
        registerDefaultState(defaultBlockState().setValue(FACE, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACE)) {
            case EAST -> EAST;
            case SOUTH -> SOUTH;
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
        if (side == state.getValue(FACE).getOpposite() && !canSurvive(state, world, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    static void attach(WorldGenLevel world, BlockPos log, Direction face) {
        var pos = log.relative(face);
        if (!world.ensureCanWrite(pos) || !world.isEmptyBlock(pos)) return;
        var state = Pyrion.APRICOT_BRACKET.get().defaultBlockState().setValue(FACE, face);
        if (state.canSurvive(world, pos)) world.setBlock(pos, state, 2);
    }

    /** Use a separate position hash so decoration never changes subsequent tree rolls. */
    static void decorate(WorldGenLevel world, GroveFeature.Plan plan, boolean ancient, Direction across) {
        long pattern = Mth.getSeed(plan.at(0, 0, 0)) ^ world.getSeed();
        if (ancient) {
            // The x=0,1 columns form the passage. Keep their walls and floor clear.
            for (int side : new int[]{-1, 1}) {
                var log = plan.at(2 * side, 2 + (int) (pattern & 1), side);
                attach(world, log, side > 0 ? across : across.getOpposite());
                pattern >>>= 1;
            }
        } else if (Math.floorMod(pattern, 3) == 0) {
            var log = plan.at(0, 1 + (int) ((pattern >>> 5) & 1), 0);
            attach(world, log, (pattern & 4) == 0 ? Direction.NORTH : Direction.WEST);
        }
    }
}
