package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Old windplums on the high lee slopes. The lower wing trails a spray of blossom. */
final class ElanWindplum {
    private static final HorizonTrees.Species PLUM = HorizonTrees.Species.WINDPLUM;
    private final LinkedHashMap<BlockPos, BlockState> parts = new LinkedHashMap<>();
    private final LinkedHashSet<BlockPos> leaves = new LinkedHashSet<>();
    private final BlockPos foot;

    private ElanWindplum(BlockPos foot) {
        this.foot = foot;
    }

    static boolean stand(WorldGenLevel world, SkyIslands.Island island, int west, int north, long key) {
        // Try the eight possible feet in a seeded permutation. Even the long
        // primaries and the hanging spray must fit inside the finished columns.
        for (int i = 0; i < 8; i++) {
            int site = ((int)(key >>> 10) + 5 * i) & 7;
            int x = west + 4 + (site & 3), z = north + 7 + (site >> 2);
            double noise = ForestFloor.noise(world.getSeed() ^ 0x7f4eL, x, z, 8);
            int y = island.top(x, z, noise);
            if (y == 0) continue;
            var foot = new BlockPos(x, y, z);
            var soil = world.getBlockState(foot);
            if (!soil.is(Blocks.MOSS_BLOCK) && !soil.is(Blocks.GRASS_BLOCK)) continue;
            if (!world.isEmptyBlock(foot.above()) || !world.getBlockState(foot.below()).is(Blocks.DIRT)) continue;
            var tree = new ElanWindplum(foot);
            tree.shape(key);
            tree.roots(world);
            if (tree.place(world)) return true;
        }
        return false;
    }

    private void log(int x, int y, int z, Direction.Axis axis) {
        parts.put(foot.offset(x, y, z), PLUM.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
    }

    private void roots(WorldGenLevel world) {
        for (var side : new Direction[]{Direction.WEST, Direction.NORTH, Direction.SOUTH}) {
            var base = foot.relative(side);
            var soil = world.getBlockState(base);
            if (!soil.is(Blocks.GRASS_BLOCK) && !soil.is(Blocks.MOSS_BLOCK) && !soil.is(Pyrion.GOLDEN_SOD.get())) continue;
            if (!free(world, base.above())) continue;
            parts.put(base.above(), PLUM.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getAxis()));
            if (side == Direction.WEST && free(world, base.above(2))) log(-1, 2, 0, Direction.Axis.Y);
        }
    }

    private void shape(long key) {
        int fork = 7 + (int)(key >>> 17 & 1);
        int low = (key & 256) == 0 ? 1 : -1;
        for (int y = 1; y <= fork - 3; y++) log(0, y, 0, Direction.Axis.Y);
        log(1, fork - 3, 0, Direction.Axis.X);
        for (int y = fork - 2; y <= fork; y++) log(1, y, 0, Direction.Axis.Y);
        log(2, fork, 0, Direction.Axis.X);
        // A shorter windward fork breaks the bare interval below the high sail.
        log(1, fork - 2, -low, Direction.Axis.Z);
        log(1, fork - 1, -low, Direction.Axis.Y);
        log(1, fork - 1, -2 * low, Direction.Axis.Z);
        log(0, fork - 1, -2 * low, Direction.Axis.X);
        for (int x = -1; x <= 2; x++) {
            leaves.add(foot.offset(x, fork - 1, -3 * low));
            leaves.add(foot.offset(x, fork, -2 * low));
            if (x <= 1) leaves.add(foot.offset(x, fork, -3 * low));
        }
        leaves.add(foot.offset(0, fork - 1, -4 * low));
        leaves.add(foot.offset(1, fork - 2, -3 * low));
        wing(fork, low, 1);
        wing(fork, -low, 2 + (int)(key >>> 19 & 1));
        // Three unequal strands share the low bough. All leaves decay normally.
        for (int drop = 1; drop <= 3; drop++) {
            leaves.add(foot.offset(3, fork + 1 - drop, 5 * low));
            leaves.add(foot.offset(4, fork + 1 - drop, 4 * low));
            if (drop <= 2) leaves.add(foot.offset(2, fork + 1 - drop, 3 * low));
        }
        for (int y = fork - 2; y >= fork - 3; y--) leaves.add(foot.offset(3, y, 6 * low));
    }

    private void wing(int fork, int side, int lift) {
        log(2, fork, side, Direction.Axis.Z);
        log(2, fork, 2 * side, Direction.Axis.Z);
        log(2, fork + 1, 2 * side, Direction.Axis.Y);
        log(3, fork + 1, 2 * side, Direction.Axis.X);
        log(3, fork + 1, 3 * side, Direction.Axis.Z);
        int high = fork + lift;
        for (int dy = 2; dy <= lift; dy++) log(3, fork + dy, 3 * side, Direction.Axis.Y);
        log(3, high, 4 * side, Direction.Axis.Z);
        int tip = lift > 1 ? high - 1 : high;
        if (lift > 1) log(3, tip, 4 * side, Direction.Axis.Y);
        log(3, tip, 5 * side, Direction.Axis.Z);
        // Lift the centre and taper the east-swept feathers to staggered tips.
        for (int i = 0; i <= 6; i++) {
            int y = i < 2 ? fork + 2 : i == 2 ? fork + 1 : i < 5 ? high : tip;
            int start = i < 2 ? 1 : i < 5 ? 0 : i == 5 ? 2 : 4;
            int end = i < 2 ? 4 : i == 6 ? 5 : (i & 1) == 0 ? 7 : 6;
            for (int x = start; x <= end; x++) {
                int h = y - (x == end && i > 2 ? 1 : 0);
                leaves.add(foot.offset(x, h, i * side));
                if (i < 6 && x > start && x < end) leaves.add(foot.offset(x, h + 1, i * side));
                if (i <= 4 && x >= 2 && x <= 4) leaves.add(foot.offset(x, h - 1, i * side));
                if (x == end && i > 2) leaves.add(foot.offset(x - 1, h, i * side));
            }
        }
    }

    private boolean place(WorldGenLevel world) {
        leaves.removeAll(parts.keySet());
        for (var p : parts.keySet()) if (!free(world, p)) return false;
        for (var p : leaves) if (!free(world, p)) return false;
        int size = parts.size() + leaves.size();
        HorizonTrees.attachLeaves(world, parts, leaves, PLUM.leaves.get().defaultBlockState(), BlockState::isAir);
        if (parts.size() != size) return false;
        parts.forEach((p, state) -> world.setBlock(p, state, Block.UPDATE_CLIENTS));
        return true;
    }

    private boolean free(WorldGenLevel world, BlockPos p) {
        return (p.getX() >> 4) == (foot.getX() >> 4) && (p.getZ() >> 4) == (foot.getZ() >> 4)
                && !world.isOutsideBuildHeight(p) && world.ensureCanWrite(p) && world.isEmptyBlock(p);
    }
}
