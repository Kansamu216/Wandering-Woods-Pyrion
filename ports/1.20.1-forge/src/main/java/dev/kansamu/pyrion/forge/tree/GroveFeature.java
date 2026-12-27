package dev.kansamu.pyrion.forge.tree;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class GroveFeature extends Feature<NoneFeatureConfiguration> {
    private final boolean windeye;

    GroveFeature(boolean windeye) {
        super(NoneFeatureConfiguration.CODEC);
        this.windeye = windeye;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        var base = context.origin();
        var random = context.random();
        var tree = windeye ? TreeSpecies.REDHEART : TreeSpecies.JADEVEIN;
        if (!tree.sapling.get().defaultBlockState().canSurvive(world, base)) return false;
        var plan = new Plan(tree, base, Direction.Plane.HORIZONTAL.getRandomDirection(random));
        if (windeye) plan.arch(random);
        else plan.lanterns(4 + random.nextInt(2));
        return plan.place(world);
    }

    /** Keep all mutable layout data local to one generation attempt. */
    static final class Plan {
        private final TreeSpecies tree;
        private final BlockPos base;
        private final Direction across;
        private final Map<BlockPos, BlockState> parts = new LinkedHashMap<>();

        Plan(TreeSpecies tree, BlockPos base, Direction across) {
            this.tree = tree;
            this.base = base;
            this.across = across;
        }

        BlockPos at(int x, int y, int z) {
            return base.relative(across, x).relative(across.getClockWise(), z).above(y);
        }

        void log(int x, int y, int z, Direction.Axis axis) {
            parts.put(at(x, y, z), tree.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
        }

        void leaf(int x, int y, int z) {
            parts.putIfAbsent(at(x, y, z), tree.leaves.get().defaultBlockState());
        }

        void spray(int x, int y, int z, int rx, int rz) {
            var leaves = tree.leaves.get().defaultBlockState();
            for (int dx = -rx; dx <= rx; dx++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    if (Math.abs(dx) == rx && Math.abs(dz) == rz) continue;
                    parts.putIfAbsent(at(x + dx, y, z + dz), leaves);
                }
            }
        }

        private final java.util.Set<BlockPos> windPassage = new java.util.LinkedHashSet<>();

        void arch(net.minecraft.util.RandomSource random) {
            var shape = new WindeyeShape(2 + random.nextInt(2), random.nextInt(3),
                    random.nextBoolean() ? 1 : -1, random.nextInt(2));
            for (var cell : shape.passage) windPassage.add(at(cell.x(), cell.y(), cell.z()));
            shape.blocks.forEach((cell, part) -> {
                int x = cell.x(), y = cell.y(), z = cell.z();
                switch (part) {
                    case UPRIGHT -> log(x, y, z, Direction.Axis.Y);
                    case ALONG_WIND -> log(x, y, z, across.getAxis());
                    case CROSSWIND -> log(x, y, z, across.getClockWise().getAxis());
                    case LEAF -> parts.put(at(x, y, z), tree.leaves.get().defaultBlockState());
                }
            });
        }

        void lanterns(int height) {
            for (int y = 0; y <= height + 3; y++) log(0, y, 0, Direction.Axis.Y);
            for (int side : new int[]{-1, 1}) {
                int y = side < 0 ? height : height + 1;
                for (int i = 1; i <= 3; i++) log(i * side, y, 0, across.getAxis());
                parts.put(at(3 * side, y - 1, 0), dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.AMBER_TASSEL.get().defaultBlockState());
                spray(2 * side, y, 0, 1, 2);
                spray(2 * side, y + 1, 0, 1, 2);
                spray(2 * side, y + 2, 0, 1, 1);
            }
            for (int z = 1; z <= 2; z++) log(0, height + 2, z, across.getClockWise().getAxis());
            parts.put(at(0, height + 1, 2), dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.AMBER_TASSEL.get().defaultBlockState());
            spray(0, height + 2, 1, 1, 2);
            spray(0, height + 3, 0, 1, 2);
            spray(0, height + 4, 0, 1, 1);
        }

        private void leafDistances() {
            var queue = new ArrayDeque<BlockPos>();
            parts.forEach((p, s) -> { if (s.is(tree.log.get())) queue.add(p); });
            while (!queue.isEmpty()) {
                var p = queue.removeFirst();
                var current = parts.get(p);
                int next = current.is(tree.log.get()) ? 1 : current.getValue(LeavesBlock.DISTANCE) + 1;
                for (var direction : Direction.values()) {
                    var pos = p.relative(direction);
                    var leaf = parts.get(pos);
                    if (leaf != null && leaf.is(tree.leaves.get()) && leaf.getValue(LeavesBlock.DISTANCE) > next) {
                        parts.put(pos, leaf.setValue(LeavesBlock.DISTANCE, next));
                        queue.addLast(pos);
                    }
                }
            }
        }

        boolean place(WorldGenLevel world) {
            if (!fits(world)) return false;
            apply(world);
            return true;
        }

        private boolean fits(WorldGenLevel world) {
            for (var pos : parts.keySet()) {
                if (world.isOutsideBuildHeight(pos) || !world.ensureCanWrite(pos)) return false;
                var old = world.getBlockState(pos);
                if (!old.isAir() && !old.is(BlockTags.REPLACEABLE_BY_TREES)) return false;
            }
            for (var air : windPassage) {
                if (!world.isEmptyBlock(air)) return false;
            }
            return true;
        }

        private void apply(WorldGenLevel world) {
            leafDistances();
            long crownKey = CrownLeaves.siteKey(world.getSeed(), base.getX(), base.getZ());
            if (world.getBlockState(base.below()).is(Blocks.GRASS_BLOCK)) world.setBlock(base.below(), Blocks.DIRT.defaultBlockState(), 19);
            parts.forEach((pos, state) -> {
                if (!state.is(tree.leaves.get()) || state.getValue(LeavesBlock.DISTANCE) < 7) {
                    world.setBlock(pos, CrownLeaves.tint(state, base, pos, crownKey), 19);
                }
            });
        }
    }
}
