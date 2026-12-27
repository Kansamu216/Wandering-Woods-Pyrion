package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class BentReed extends ClippablePlant {
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 13, 14);


    // Mainline HighwoodPlan.CREEK is chunk (2, 21).
    private static final int INLET_Z = 344;
    private static final int FIRST_BEND = 389;

    private static double inletX(int z) {
        if (z < FIRST_BEND) {
            double t = (z - INLET_Z) / (double) (FIRST_BEND - INLET_Z);
            return 40 - 9 * Math.sin(Math.PI * t * t * (3 - 2 * t));
        }
        double t = z - FIRST_BEND;
        return 40 + 37 * Math.sin(t / 49) - 18 * Math.sin(t / 26);
    }

    private static boolean openWater(BlockState state) {
        return (state.is(Blocks.WATER) || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS))
                && state.getFluidState().isSource();
    }

    BentReed() {
        super(Properties.copy(Blocks.FERN).offsetType(OffsetType.NONE).randomTicks());
    }

    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.dimension() != PlantBlocks.WOODS || pos.getZ() < INLET_Z
                || !level.isRaining() || random.nextInt(6) != 0) return;
        catchDrift(level, pos, level.getSeaLevel(), inletX(pos.getZ()));
    }

    // The reeds bend upstream. Drift lodges against the bank, one block toward the channel.
    void catchDrift(ServerLevel level, BlockPos pos, int surface, double channelX) {
        int rise = pos.getY() - surface;
        double bank = pos.getX() - channelX;
        if (rise < 0 || rise > 2 || Math.abs(bank) < 3.5 || Math.abs(bank) > 16
                || !level.getBlockState(pos).is(this)) return;
        var inward = bank > 0 ? Direction.WEST : Direction.EAST;
        var fruit = new BlockPos(pos.getX(), surface, pos.getZ()).relative(inward);
        var creek = fruit.relative(inward);
        if (!level.getWorldBorder().isWithinBounds(fruit) || !level.isLoaded(fruit)
                || !level.isLoaded(creek) || !level.isEmptyBlock(fruit)
                || !openWater(level.getBlockState(fruit.below()))
                || !openWater(level.getBlockState(creek.below()))) return;
        for (var near : BlockPos.betweenClosed(fruit.offset(-2, 0, -2), fruit.offset(2, 0, 2))) {
            if (!level.isLoaded(near) || level.getBlockState(near).is(PyrionForgeExtendedRegistries.STRANDED_FRUIT.get())) return;
        }
        level.setBlockAndUpdate(fruit, PyrionForgeExtendedRegistries.STRANDED_FRUIT.get().defaultBlockState());
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACE, context.getHorizontalDirection());
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var soil = level.getBlockState(pos.below());
        return soil.is(BlockTags.DIRT) || soil.is(BlockTags.SAND) || soil.is(Blocks.GRAVEL) || soil.is(Blocks.CLAY);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                                BlockPos pos, BlockPos changed) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }
}
