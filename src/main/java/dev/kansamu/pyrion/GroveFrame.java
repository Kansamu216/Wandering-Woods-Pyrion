package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Read-only geometry check for the driftwood grove gate. A gate is a single block-thick plane: a two-wide opening
 * (lateral index 0 and 1, height 1 to 3) framed by redheart posts (index -1 and 2, height 1 to 3), a jadevein
 * lintel (index -1 to 2, height 4) and a jadevein sill board (index 1, height 0). The block at the sill cell
 * itself is never examined. Only the listed cells are read; all other positions are ignored.
 */
final class GroveFrame {
    private static final Direction[] FACINGS = {
            Direction.SOUTH, Direction.EAST, Direction.NORTH, Direction.WEST
    };

    private GroveFrame() {
    }

    /** True when any horizontal facing of the sill completes the frame. */
    static boolean matches(Level level, BlockPos sill) {
        if (level == null || sill == null) {
            return false;
        }
        for (Direction facing : FACINGS) {
            if (matches(level, sill, facing)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matches(Level level, BlockPos sill, Direction facing) {
        for (int i = 0; i < 2; i++) {
            for (int y = 1; y <= 3; y++) {
                if (!isAir(level, sill.relative(facing, i).above(y))) {
                    return false;
                }
            }
        }
        Block posts = WorkshopTrees.REDHEART.log.get();
        for (int side = -1; side <= 2; side += 3) {
            for (int y = 1; y <= 3; y++) {
                if (!is(level, sill.relative(facing, side).above(y), posts)) {
                    return false;
                }
            }
        }
        Block lintel = WorkshopTrees.JADEVEIN.log.get();
        for (int i = -1; i <= 2; i++) {
            if (!is(level, sill.relative(facing, i).above(4), lintel)) {
                return false;
            }
        }
        return is(level, sill.relative(facing, 1), WorkshopTrees.JADEVEIN.planks.get());
    }

    private static boolean isAir(Level level, BlockPos pos) {
        BlockState state = peek(level, pos);
        return state != null && state.isAir();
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
