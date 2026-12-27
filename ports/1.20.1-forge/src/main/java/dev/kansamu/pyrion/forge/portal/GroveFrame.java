package dev.kansamu.pyrion.forge.portal;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.JADEVEIN_LOG;
import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.JADEVEIN_PLANKS;
import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.REDHEART_LOG;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.GROVE_SILL;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Both ends share the same gate. A gate is a single block-thick plane: a two-wide opening
 * (lateral index 0 and 1, height 1 to 3) framed by redheart posts (index -1 and 2, height 1 to 3), a jadevein
 * lintel (index -1 to 2, height 4) and a jadevein sill board (index 1, height 0). The block at the sill cell
 * itself is checked by the caller of matches.
 */
final class GroveFrame {
    private static final Direction[] FACINGS = {
            Direction.SOUTH, Direction.EAST, Direction.NORTH, Direction.WEST
    };

    private GroveFrame() {
    }

    static boolean tryBuild(Level level, BlockPos sill, Direction across) {
        for (int i = -1; i <= 2; i++) {
            var base = sill.relative(across, i);
            if (!level.getWorldBorder().isWithinBounds(base) || !level.isLoaded(base)) return false;
            var ground = peek(level, base.below());
            if (ground == null || !ground.isFaceSturdy(level, base.below(), Direction.UP)
                    || !ground.getFluidState().isEmpty()) return false;
            for (int y = 0; y <= 4; y++) {
                var state = peek(level, base.above(y));
                if (state == null || !(state.isAir() || state.is(Blocks.GRASS) || state.is(Blocks.FERN))) return false;
            }
        }
        var lintel = JADEVEIN_LOG.get().defaultBlockState();
        // The Forge coverage registry currently supplies a plain Block for this log.
        if (lintel.hasProperty(RotatedPillarBlock.AXIS)) {
            lintel = lintel.setValue(RotatedPillarBlock.AXIS, across.getAxis());
        }
        for (int i = -1; i <= 2; i++) {
            var base = sill.relative(across, i);
            boolean post = i == -1 || i == 2;
            if (post) {
                for (int y = 0; y <= 3; y++) {
                    level.setBlockAndUpdate(base.above(y), REDHEART_LOG.get().defaultBlockState());
                }
            } else {
                var floor = i == 0 ? GROVE_SILL.get() : JADEVEIN_PLANKS.get();
                level.setBlockAndUpdate(base, floor.defaultBlockState());
                for (int y = 1; y <= 3; y++) {
                    if (!level.isEmptyBlock(base.above(y))) level.setBlockAndUpdate(base.above(y), Blocks.AIR.defaultBlockState());
                }
            }
            level.setBlockAndUpdate(base.above(4), lintel);
        }
        return is(level, sill, GROVE_SILL.get()) && matches(level, sill, across);
    }

    /** True when any horizontal facing of the sill completes the frame. */
    static boolean matches(Level level, BlockPos sill) {
        return orientation(level, sill) != null;
    }

    static Direction orientation(Level level, BlockPos sill) {
        if (level == null || sill == null) return null;
        for (Direction facing : FACINGS) {
            if (matches(level, sill, facing)) return facing;
        }
        return null;
    }

    /** Either half of a finished threshold addresses the same physical sill. */
    static BlockPos threshold(Level level, BlockPos clicked) {
        var block = level.getBlockState(clicked);
        if (block.is(GROVE_SILL.get())) return clicked;
        if (!block.is(JADEVEIN_PLANKS.get())) return null;
        for (Direction across : FACINGS) {
            var sill = clicked.relative(across.getOpposite());
            if (is(level, sill, GROVE_SILL.get()) && matches(level, sill, across)) return sill;
        }
        return null;
    }

    /** The two feet below the posts can be any foundation. */
    static Block material(int column, int height) {
        if (height == 4) return JADEVEIN_LOG.get();
        if (column == -1 || column == 2) return height == 0 ? null : REDHEART_LOG.get();
        if (height > 0) return Blocks.AIR;
        return column == 0 ? GROVE_SILL.get() : JADEVEIN_PLANKS.get();
    }

    private static boolean matches(Level level, BlockPos sill, Direction facing) {
        if (!is(level, sill.relative(facing), material(1, 0))) return false;
        for (int i = -1; i <= 2; i++) {
            var base = sill.relative(facing, i);
            for (int y = 1; y <= 4; y++) {
                var required = material(i, y);
                var state = peek(level, base.above(y));
                if (state == null || !(required == Blocks.AIR ? state.isAir() : state.is(required))) return false;
            }
        }
        return true;
    }

    private static boolean is(Level level, BlockPos pos, Block block) {
        BlockState state = peek(level, pos);
        return state != null && state.is(block);
    }

    /**
     * Reads one state, but only when the position is inside the build height limit and its chunk is already loaded.
     * An unreadable cell fails the check instead of loading a chunk or writing anything.
     */
    private static BlockState peek(Level level, BlockPos pos) {
        if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight()) {
            return null;
        }
        return level.isLoaded(pos) ? level.getBlockState(pos) : null;
    }
}
