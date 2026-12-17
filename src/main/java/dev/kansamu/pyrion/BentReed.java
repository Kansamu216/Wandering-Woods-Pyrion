package dev.kansamu.pyrion;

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

    BentReed() {
        super(Properties.ofFullCopy(Blocks.FERN).offsetType(OffsetType.NONE).randomTicks());
    }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.dimension() != GroveTravel.WOODS || pos.getZ() < HighwoodPlan.INLET_Z
                || !level.isRaining() || random.nextInt(6) != 0) return;
        catchDrift(level, pos, level.getSeaLevel(), WoodlandAtlas.inletX(pos.getZ()));
    }

    // The reeds bend upstream. Drift lodges against the bank, one block toward the channel.
    void catchDrift(ServerLevel level, BlockPos pos, int surface, double channelX) {
        int rise = pos.getY() - surface;
        double bank = pos.getX() - channelX;
        if (rise < 0 || rise > 2 || Math.abs(bank) < 3.5 || Math.abs(bank) > 16
                || !level.getBlockState(pos).is(this)) return;
        var inward = bank > 0 ? Direction.WEST : Direction.EAST;
        var fruit = pos.atY(surface).relative(inward);
        var creek = fruit.relative(inward);
        if (!level.getWorldBorder().isWithinBounds(fruit) || !level.isLoaded(fruit)
                || !level.isLoaded(creek) || !level.isEmptyBlock(fruit)
                || !ShoreFruit.openWater(level.getBlockState(fruit.below()))
                || !ShoreFruit.openWater(level.getBlockState(creek.below()))) return;
        for (var near : BlockPos.betweenClosed(fruit.offset(-2, 0, -2), fruit.offset(2, 0, 2))) {
            if (!level.isLoaded(near) || level.getBlockState(near).getBlock() instanceof ShoreFruit) return;
        }
        level.setBlockAndUpdate(fruit, Pyrion.STRANDED_FRUIT.get().defaultBlockState());
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACE, context.getHorizontalDirection());
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var soil = level.getBlockState(pos.below());
        return soil.is(BlockTags.DIRT) || soil.is(BlockTags.SAND) || soil.is(Blocks.GRAVEL) || soil.is(Blocks.CLAY);
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                                BlockPos pos, BlockPos changed) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }
}
