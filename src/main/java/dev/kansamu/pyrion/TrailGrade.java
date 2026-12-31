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
        blocks.put(pos.below(), TrailVerge.tread(world.getSeed(), pos, material == Blocks.ROOTED_DIRT));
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

    // A shallow mossy bank follows the outside of the fork. No lintel or paired piers.
    // Keep the stones optional so a sapling or a wet hollow cannot veto the entire landmark.
    void bank(int side) {
        for (int[] rib : new int[][]{{3,10,1},{4,10,2},{4,11,1},{5,11,2},{6,11,1},{5,12,1},{6,13,0},{3,9,0}}) {
            int x = side < 0 ? -rib[0] : 1 + rib[0];
            var p = foot(x, rib[1]);
            if (p == null || !world.isEmptyBlock(p) || blocks.containsKey(p)) continue;
            if (rib[2] == 0) {
                if (Blocks.FERN.defaultBlockState().canSurvive(world, p)) add(p, Blocks.FERN);
                continue;
            }
            if (!add(p, rib[2] == 2 ? Blocks.TUFF : Blocks.MOSSY_COBBLESTONE)) continue;
            if (!world.isEmptyBlock(p.above())) continue;
            if (rib[2] == 2) add(p.above(), rib[0] == 4 ? Blocks.MOSS_BLOCK : Blocks.MOSSY_COBBLESTONE);
            else if (rib[1] != 11) add(p.above(), Blocks.MOSS_CARPET);
        }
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
