package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Sample only the surface around a landmark. Never tunnel, fill water or cut a hillside. */
final class TrailGrade {
    private final WorldGenLevel world;
    private final BlockPos center;
    private final Map<BlockPos, Block> blocks = new LinkedHashMap<>();
    private final Map<BlockPos, Integer> heights = new LinkedHashMap<>();

    TrailGrade(WorldGenLevel world, BlockPos center) {
        this.world = world;
        this.center = center;
    }

    static boolean soil(WorldGenLevel world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.PODZOL);
    }

    static boolean clear(WorldGenLevel world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN) || state.is(Blocks.TALL_GRASS);
    }

    BlockPos foot(int x, int z) {
        BlockPos pos = center.offset(x, 0, z);
        if (!world.ensureCanWrite(pos)) return null;
        if (clear(world, pos)) {
            for (int y = 0; y >= -3; y--) {
                BlockPos below = pos.above(y - 1);
                if (soil(world, below)) return below.above();
                if (!clear(world, below)) return null;
            }
        } else {
            for (int y = 0; y < 3; y++) {
                if (!soil(world, pos.above(y))) return null;
                if (clear(world, pos.above(y + 1))) return pos.above(y + 1);
            }
        }
        return null;
    }

    boolean path(int x, int z, Block material) {
        var key = new BlockPos(x, 0, z);
        if (heights.containsKey(key)) return true;
        var pos = foot(x, z);
        if (pos == null) return false;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            Integer neighbor = heights.get(key.relative(dir));
            if (neighbor != null && Math.abs(pos.getY() - neighbor) > 1) return false;
        }
        // Preserve the opening under the fig and the eye line down the glade.
        int delta = pos.getY() - center.getY();
        boolean main = x == 0 || x == 1;
        if (main && (Math.abs(z) <= 2 && delta != 0 || delta > 1)) return false;
        int clearance = main ? Math.max(3, 3 - delta) : 3;
        for (int h = 0; h < clearance; h++) {
            var space = pos.above(h);
            if (!clear(world, space)) return false;
            blocks.put(space, Blocks.AIR);
        }
        heights.put(key, pos.getY());
        blocks.put(pos.below(), material);
        return true;
    }

    boolean add(BlockPos pos, Block block) {
        if (world.isOutsideBuildHeight(pos) || !world.ensureCanWrite(pos) || !clear(world, pos)) return false;
        return blocks.putIfAbsent(pos, block) == null;
    }

    boolean post(int x, int z, Block marker) {
        var pos = foot(x, z);
        return pos != null && add(pos, marker);
    }

    /**
     * Plan a two-block ore seam in one surface column. The upper ore sits in the surface air;
     * the lower one replaces plain topsoil only when dry, solid native ground carries it.
     * Thin soil instead keeps both ores stacked above the surface.
     */
    boolean outcrop(int x, int z, Block ore) {
        var upper = foot(x, z);
        if (upper == null || !add(upper, ore)) return false;
        var lower = upper.below();
        if (plainSoil(world.getBlockState(lower)) && dryGround(world, lower.below())) {
            return replace(lower, ore);
        }
        return add(upper.above(), ore);
    }

    private static boolean plainSoil(BlockState state) {
        return state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK);
    }

    /** Only dry, solid native ground may carry a buried ore block. */
    private static boolean dryGround(WorldGenLevel world, BlockPos pos) {
        if (world.isOutsideBuildHeight(pos)) return false;
        var state = world.getBlockState(pos);
        if (!state.getFluidState().isEmpty() || state.hasBlockEntity()) return false;
        if (!state.isCollisionShapeFullBlock(world, pos)) return false;
        return plainSoil(state) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.PODZOL) || state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.GRANITE) || state.is(Blocks.DIORITE) || state.is(Blocks.ANDESITE)
                || state.is(Blocks.TUFF);
    }

    /** Replace plain topsoil, refusing fluids, containers and unnatural or out-of-bounds targets. */
    private boolean replace(BlockPos pos, Block block) {
        if (world.isOutsideBuildHeight(pos) || !world.ensureCanWrite(pos)) return false;
        var state = world.getBlockState(pos);
        if (!plainSoil(state) || !state.getFluidState().isEmpty() || state.hasBlockEntity()
                || !state.isCollisionShapeFullBlock(world, pos)) return false;
        return blocks.putIfAbsent(pos, block) == null;
    }

    /**
     * The far arch is the loudest piece of the landmark, so only the sparse sites chosen by
     * {@link RootWalk#completeArch} keep it. Every other fork stops at its banded posts and
     * lets the hollow fig frame the glade instead.
     */
    boolean arch(boolean complete) {
        return !complete || arch();
    }

    private boolean arch() {
        var west = foot(-2, 10);
        var east = foot(3, 10);
        if (west == null || east == null || Math.abs(west.getY() - east.getY()) > 2) return false;
        int top = Math.max(west.getY(), east.getY()) + 5;
        if (top < center.getY() + 4) top = center.getY() + 4;
        for (var base : new BlockPos[]{west, east}) {
            for (int y = base.getY(); y < top; y++) {
                if (!add(base.atY(y), y == base.getY() ? Blocks.MOSSY_STONE_BRICKS : Blocks.CALCITE)) return false;
            }
            int inset = base == west ? -1 : 2;
            if (!add(center.offset(inset, 0, 10).atY(top - 1), Blocks.CALCITE)) return false;
        }
        for (int x = -1; x <= 2; x++) {
            var cap = center.offset(x, 0, 10).atY(top);
            if (!add(cap, x == 1 ? Blocks.TERRACOTTA : Blocks.CALCITE)) return false;
            if (x != -1 && !add(cap.above(), Blocks.RED_TERRACOTTA)) return false;
        }
        return true;
    }

    boolean conflicts(GroveFeature.Plan tree) {
        return blocks.keySet().stream().anyMatch(tree::occupies);
    }

    void apply() {
        blocks.forEach((pos, block) -> {
            if (block != Blocks.AIR || !world.isEmptyBlock(pos)) world.setBlock(pos, block.defaultBlockState(), 2);
        });
    }
}
