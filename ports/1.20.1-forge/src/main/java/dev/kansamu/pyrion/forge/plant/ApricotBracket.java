package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A fan of fruiting bodies growing out from a single rainforest trunk. */
final class ApricotBracket extends ClippablePlant {
    private static final VoxelShape NORTH = box(1, 2, 7, 15, 14, 16);
    private static final VoxelShape SOUTH = box(1, 2, 0, 15, 14, 9);
    private static final VoxelShape EAST = box(0, 2, 1, 9, 14, 15);
    private static final VoxelShape WEST = box(7, 2, 1, 16, 14, 15);

    ApricotBracket() {
        super(Properties.copy(Blocks.BROWN_MUSHROOM).lightLevel(state -> 0));
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var face = context.getClickedFace();
        return face.getAxis().isHorizontal() ? defaultBlockState().setValue(FACE, face) : null;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACE)) {
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        var support = pos.relative(state.getValue(FACE).getOpposite());
        var trunk = world.getBlockState(support);
        return trunk.is(PyrionForgeContentCoverageRegistries.BANNERFIG_LOG.get()) || trunk.is(PyrionForgeContentCoverageRegistries.CLOUDCROWN_LOG.get())
                || trunk.is(PyrionForgeContentCoverageRegistries.CLOUDCROWN_WOOD.get());
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor world, BlockPos pos, BlockPos update) {
        if (side == state.getValue(FACE).getOpposite() && !canSurvive(state, world, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }
}
