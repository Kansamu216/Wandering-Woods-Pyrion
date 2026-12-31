package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredRegister;

final class GroveFeature extends Feature<NoneFeatureConfiguration> {
    static final DeferredRegister<Feature<?>> TYPES = DeferredRegister.create(Registries.FEATURE, Pyrion.ID);
    static {
        TYPES.register("undergrove", UndergroveFeature::new);
        TYPES.register("forest_pockets", ForestPockets::new);
        TYPES.register("horizons", Horizons::new);
        TYPES.register("crown_glade", CrownGlade::new);
        TYPES.register("ferry_trail", FerryTrail::new);
        TYPES.register("root_walk", RootWalk::new);
        TYPES.register("old_fig", () -> new HighwoodFeature(WorkshopTrees.BANNERFIG, true));
        TYPES.register("bannerfig", () -> new HighwoodFeature(WorkshopTrees.BANNERFIG, false));
        TYPES.register("cloudcrown", () -> new HighwoodFeature(WorkshopTrees.CLOUDCROWN, false));
        TYPES.register("copperpine", () -> new HighwoodFeature(WorkshopTrees.COPPERPINE, false));
        TYPES.register("silverwillow", () -> new HighwoodFeature(WorkshopTrees.SILVERWILLOW, false));
        TYPES.register("inkplume", () -> new HighwoodFeature(WorkshopTrees.INKPLUME, false));
        TYPES.register("honeyplum", () -> new HighwoodFeature(WorkshopTrees.HONEYPLUM, false));
        TYPES.register("windeye", () -> new GroveFeature(true));
        TYPES.register("lamplimb", () -> new GroveFeature(false));
        TYPES.register("wind_lantern_grove", WindLanternGrove::new);
        TYPES.register("rain_understory", RainUnderstory::new);
        TYPES.register("creek_bank", CreekBank::new);
    }

    private final boolean windeye;

    private GroveFeature(boolean windeye) {
        super(NoneFeatureConfiguration.CODEC);
        this.windeye = windeye;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        var base = context.origin();
        var random = context.random();
        var tree = windeye ? WorkshopTrees.REDHEART : WorkshopTrees.JADEVEIN;
        if (world instanceof net.minecraft.server.level.WorldGenRegion && world.getLevel().dimension() == GroveTravel.WOODS
                && !ForestFloor.grows(world.getSeed(), base.getX(), base.getZ(), tree)) return false;
        if (!tree.sapling.get().defaultBlockState().canSurvive(world, base)) return false;
        var plan = new Plan(tree, base, Direction.Plane.HORIZONTAL.getRandomDirection(random));
        if (windeye) plan.arch(random);
        else plan.lanterns(4 + random.nextInt(2));
        return plan.place(world);
    }

    /** Keep all mutable layout data local to one generation attempt. */
    static final class Plan {
        private final WorkshopTrees tree;
        private final BlockPos base;
        private final Direction across;
        private final Map<BlockPos, BlockState> parts = new LinkedHashMap<>();

        Plan(WorkshopTrees tree, BlockPos base, Direction across) {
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
                parts.put(at(3 * side, y - 1, 0), WorkshopTrees.TASSEL.get().defaultBlockState());
                spray(2 * side, y, 0, 1, 2);
                spray(2 * side, y + 1, 0, 1, 2);
                spray(2 * side, y + 2, 0, 1, 1);
            }
            for (int z = 1; z <= 2; z++) log(0, height + 2, z, across.getClockWise().getAxis());
            parts.put(at(0, height + 1, 2), WorkshopTrees.TASSEL.get().defaultBlockState());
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

        boolean occupies(BlockPos pos) { return parts.containsKey(pos); }

        boolean canPlant(java.util.function.Predicate<BlockPos> allowed) {
            return parts.keySet().stream().allMatch(allowed);
        }

        boolean intersects(Plan other) {
            return other.parts.keySet().stream().anyMatch(p -> parts.containsKey(p) || windPassage.contains(p))
                    || other.windPassage.stream().anyMatch(parts::containsKey);
        }

        boolean place(WorldGenLevel world) {
            if (world instanceof net.minecraft.server.level.WorldGenRegion) {
                // Protect the structural wood while allowing crowns to merge across borders.
                for (var entry : parts.entrySet()) {
                    if (!entry.getValue().is(tree.leaves.get()) && !sameChunk(entry.getKey())) return false;
                }
                for (var pos : parts.keySet()) {
                    if (FigSite.overlaps(world, pos, pos.getY() - base.getY())) return false;
                }
            }
            if (world instanceof net.minecraft.server.level.WorldGenRegion) {
                // External foliage is optional. A neighbour's trunk can trim a few tips
                // without rejecting a tree whose entire skeleton belongs to this chunk.
                parts.entrySet().removeIf(e -> !sameChunk(e.getKey()) && e.getValue().is(tree.leaves.get())
                        && (!world.ensureCanWrite(e.getKey()) || !world.isEmptyBlock(e.getKey())));
            }
            if (!fits(world)) return false;
            apply(world);
            return true;
        }

        boolean sameChunk(BlockPos p) {
            return (p.getX() >> 4) == (base.getX() >> 4) && (p.getZ() >> 4) == (base.getZ() >> 4);
        }

        boolean fits(WorldGenLevel world) {
            return fits(world, true);
        }

        boolean fits(WorldGenLevel world, boolean checkForestLandmarks) {
            if (checkForestLandmarks && WoodlandClearance.reserved(world, base)) return false;
            for (var pos : parts.keySet()) {
                if (world.isOutsideBuildHeight(pos) || !world.ensureCanWrite(pos)) return false;
                if (checkForestLandmarks && world instanceof net.minecraft.server.level.WorldGenRegion) {
                    int x = pos.getX(), z = pos.getZ();
                    if (pos.getY() < 91 && WoodlandBrook.corridor(x, z)) return false;
                    if (ForestSanctuary.blocksTree(pos)) return false;
                    if (CrownStone.within(x, z, 26)) return false;
                    // Only optional leaf tips extend beyond an ordinary cloudcrown's owned skeleton.
                    if (tree == WorkshopTrees.CLOUDCROWN && !sameChunk(pos)) continue;
                    if (Math.abs(z - GroveArch.Z) <= 3 && x >= GroveArch.X - 4 && x <= GroveArch.X + 7
                            && pos.getY() <= GroveArch.Y + 9) return false;
                    if (QuarryTrail.near(x, z, 4) && pos.getY() < QuarryTrail.HEIGHT + 8) return false;
                    if (ResinBend.near(x, z, 5) && pos.getY() < HighwoodPlan.pathY(z) + 5) return false;
                    if (HighwoodPlan.onRoad(x, z, 2) && pos.getY() < HighwoodPlan.pathY(z) + 3) return false;
                }
                // Later decoration passes may otherwise grow trunks or low canopies on a trail.
                for (int offset = 1; offset <= 3; offset++) {
                    var ground = world.getBlockState(pos.below(offset));
                    if (ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.ROOTED_DIRT)) {
                        if (world instanceof net.minecraft.server.level.WorldGenRegion) return false;
                    }
                    // A crown can reach the hollow hill entrance from a trunk beyond its footprint.
                    if (checkForestLandmarks && (ground.is(Blocks.MOSS_BLOCK) || ground.is(Pyrion.CREEKSTONE.get())
                            || ground.is(Pyrion.DUSK_SLATE.get())) && WoodlandClearance.structure(world, pos)) return false;
                    if (!ground.isAir() && !ground.canBeReplaced()) break;
                }
                var old = world.getBlockState(pos);
                if (!old.isAir() && !old.is(BlockTags.REPLACEABLE_BY_TREES)) return false;
            }
            for (var air : windPassage) {
                if (!world.isEmptyBlock(air)) return false;
            }
            return true;
        }

        // Select only limbs in this tree, never a neighbouring canopy or an artificial beam.
        void hangRoots(WorldGenLevel world, boolean ancient) {
            int budget = ancient ? 8 : 2;
            for (var part : parts.entrySet()) {
                var state = part.getValue();
                if (!state.is(tree.log.get()) || state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y) continue;
                var log = part.getKey();
                if (log.getY() < base.getY() + 6 || parts.containsKey(log.below())) continue;
                var occupied = world.getBlockState(log.below());
                if (!occupied.isAir() && !occupied.is(BlockTags.LEAVES)) continue;
                long pattern = net.minecraft.util.Mth.getSeed(log) ^ world.getSeed();
                if (Math.floorMod(pattern, 3) != 0) continue;
                var root = Blocks.HANGING_ROOTS.defaultBlockState();
                var pos = log.below();
                if (world.ensureCanWrite(pos) && root.canSurvive(world, pos) && world.setBlock(pos, root, 2)) {
                    if (--budget == 0) break;
                }
            }
        }

        void apply(WorldGenLevel world) {
            leafDistances();
            long crownKey = RootWalk.siteKey(world.getSeed(), base.getX(), base.getZ());
            if (world.getBlockState(base.below()).is(Blocks.GRASS_BLOCK)) world.setBlock(base.below(), Blocks.DIRT.defaultBlockState(), 19);
            parts.forEach((pos, state) -> {
                if (!state.is(tree.leaves.get()) || state.getValue(LeavesBlock.DISTANCE) < 7) {
                    world.setBlock(pos, CrownLeaves.tint(state, base, pos, crownKey), 19);
                }
            });
        }
    }
}
