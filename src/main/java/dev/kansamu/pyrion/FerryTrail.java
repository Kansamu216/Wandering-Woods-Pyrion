package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A chunk-local final surface pass over the reserved woodland trail. */
final class FerryTrail extends Feature<NoneFeatureConfiguration> {
    // Keep the quarry fork legible and tighten the spacing as the road approaches the creek.
    private static final int[] BEACON_ROWS = {98, 126, 159, 188, 222, 251, 277, 298};

    FerryTrail() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        if (!level.getLevel().dimension().equals(GroveTravel.WOODS)) return false;
        var chunk = new ChunkPos(context.origin());
        int start = Math.max(chunk.getMinBlockZ(), HighwoodPlan.ARRIVAL.getZ() - 2);
        int end = Math.min(chunk.getMaxBlockZ(), HighwoodPlan.TRAIL_END - 1);
        boolean placed = false;
        for (int z = start; z <= end; z++) {
            int centre = HighwoodPlan.roadX(z);
            int next = HighwoodPlan.roadX(z + 1);
            int left = Math.max(chunk.getMinBlockX(), Math.min(centre, next) - 1);
            int right = Math.min(chunk.getMaxBlockX(), Math.max(centre, next) + 1);
            if (left > right) continue;
            int y = HighwoodPlan.pathY(z);
            for (int x = left; x <= right; x++) {
                placed |= pave(level, new BlockPos(x, y, z), x - centre);
            }
        }
        // A lamp can be in the adjacent chunk even when the road itself misses this chunk.
        for (int row : BEACON_ROWS) {
            if (row < start || row > end) continue;
            placed |= placeBeacon(level, chunk, beacon(row));
        }
        placed |= GroveArch.place(level, chunk);
        placed |= QuarryTrail.place(level, chunk);
        return ResinBend.place(level, chunk) || placed;
    }

    static BlockPos beacon(int z) {
        int side = z < 150 || (z / 32 & 1) == 0 ? -1 : 1;
        return new BlockPos(HighwoodPlan.roadX(z) + side * 4, HighwoodPlan.pathY(z), z);
    }

    static boolean placeBeacon(WorldGenLevel level, ChunkPos chunk, BlockPos foot) {
        if (!chunk.equals(new ChunkPos(foot)) || !canPave(level, foot)) return false;
        // Preflight the footing too. A cavern or deep water should not leave a floating post.
        var support = foot.below(2);
        while (!level.getBlockState(support).isCollisionShapeFullBlock(level, support)) {
            if (foot.getY() - support.getY() > 5 || !level.ensureCanWrite(support)
                    || !canClear(level, support) || !level.getFluidState(support).isEmpty()) return false;
            support = support.below();
        }
        for (var pos = support.above(); pos.getY() < foot.getY(); pos = pos.above()) {
            level.setBlock(pos, Blocks.TUFF.defaultBlockState(), 2);
        }
        level.setBlock(foot, WorkshopTrees.BANNERFIG.log.get().defaultBlockState(), 2);
        level.setBlock(foot.above(), Pyrion.TRAIL_POST.get().defaultBlockState(), 2);
        level.setBlock(foot.above(2), Blocks.LANTERN.defaultBlockState(), 2);
        return true;
    }

    static boolean canClear(WorldGenLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return !state.hasBlockEntity() && (state.isAir() || state.canBeReplaced() || state.is(BlockTags.DIRT)
                || state.is(BlockTags.LEAVES) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.SAND));
    }

    static boolean canPave(WorldGenLevel level, BlockPos feet) {
        var floor = feet.below();
        if (!level.ensureCanWrite(floor) || !level.ensureCanWrite(feet.above(2))) return false;
        for (int i = -1; i <= 2; i++) {
            if (!canClear(level, feet.above(i))) return false;
        }
        return true;
    }

    static boolean pave(WorldGenLevel level, BlockPos feet, int offset) {
        if (!canPave(level, feet)) return false;
        var floor = feet.below();
        var below = floor.below();
        boolean bridge = !level.getBlockState(below).isCollisionShapeFullBlock(level, below);
        long variation = net.minecraft.util.Mth.getSeed(feet) ^ level.getSeed();
        var material = bridge ? WorkshopTrees.BANNERFIG.planks.get()
                : (variation & 3) == 0 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT;
        level.setBlock(floor, material.defaultBlockState(), 2);
        for (int i = 0; i <= 2; i++) {
            var pos = feet.above(i);
            if (!level.isEmptyBlock(pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        if (bridge && Math.abs(offset) == 1 && Math.floorMod(feet.getZ(), 5) == 0) {
            for (int depth = 1; depth <= 24; depth++) {
                var support = floor.below(depth);
                if (!level.ensureCanWrite(support) || !level.getBlockState(support).canBeReplaced()) break;
                level.setBlock(support, WorkshopTrees.BANNERFIG.log.get().defaultBlockState(), 2);
            }
        }
        return true;
    }
}
