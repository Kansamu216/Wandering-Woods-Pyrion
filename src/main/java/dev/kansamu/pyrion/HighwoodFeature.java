package dev.kansamu.pyrion;

import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class HighwoodFeature extends Feature<NoneFeatureConfiguration> {
    private final WorkshopTrees tree;
    private final boolean ancient;

    HighwoodFeature(WorkshopTrees tree, boolean ancient) {
        super(NoneFeatureConfiguration.CODEC);
        this.tree = tree;
        this.ancient = ancient;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        var origin = context.origin();
        if (ancient && world instanceof net.minecraft.server.level.WorldGenRegion) {
            return FigSite.place(world, origin, false);
        }
        if (tree == WorkshopTrees.BANNERFIG && world instanceof net.minecraft.server.level.WorldGenRegion) {
            origin = FigSite.forestFloor(world, origin.getX(), origin.getZ());
            if (!world.getBlockState(origin.below()).is(BlockTags.DIRT) || !TrailGrade.clear(world, origin)) return false;
            // Prefer the axis with room for the two four-block limbs. Seeded offsets avoid
            // crowding every tree onto the same two lines near a chunk boundary.
            var shape = RandomSource.create(world.getSeed() ^ net.minecraft.util.Mth.getSeed(origin));
            var across = Direction.Plane.HORIZONTAL.getRandomDirection(shape);
            int x = origin.getX() & 15, z = origin.getZ() & 15;
            if (x < 1 || x > 14 || z < 1 || z > 14) return false;
            int along = across.getAxis() == Direction.Axis.X ? x : z;
            if (along < 4 || along > 11) across = across.getClockWise();
            var fig = new GroveFeature.Plan(tree, origin, across);
            fig(fig, shape, across);
            if (!fig.place(world)) return false;
            ApricotBracket.decorate(world, fig, false, across);
            fig.hangRoots(world, false);
            FigCicada.decorate(world, origin, false);
            return true;
        }
        if (!world.getBlockState(origin.below()).is(BlockTags.DIRT)) return false;
        var random = world instanceof net.minecraft.server.level.WorldGenRegion
                ? RandomSource.create(world.getSeed() ^ net.minecraft.util.Mth.getSeed(origin))
                : context.random();
        var across = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        var plan = new GroveFeature.Plan(tree, origin, across);
        if (tree == WorkshopTrees.COPPERPINE) pine(plan, random, across);
        else if (tree == WorkshopTrees.HONEYPLUM) plum(plan, random, across);
        else if (ancient) {
            if (!oldFig(plan, world, random, across)) return false;
        } else fig(plan, random, across);
        return plan.place(world);
    }

    private static void upright(GroveFeature.Plan plan, int x, int z, int low, int high) {
        for (int y = low; y <= high; y++) plan.log(x, y, z, Direction.Axis.Y);
    }

    private static void fan(GroveFeature.Plan plan, int x, int y, int z, int radius) {
        plan.spray(x, y, z, radius, radius - 1);
        plan.spray(x, y + 1, z, radius - 1, radius - 1);
        plan.spray(x, y + 2, z, 1, 1);
    }

    private static void pine(GroveFeature.Plan plan, RandomSource random, Direction across) {
        int top = 9 + random.nextInt(4);
        upright(plan, 0, 0, 0, top);
        for (int tier = 0; tier < 3; tier++) {
            int y = top - 5 + tier * 2;
            int offset = tier == 1 ? -1 : 1;
            plan.log(offset, y, 0, across.getAxis());
            plan.spray(offset, y, 0, tier == 2 ? 2 : 3, 2);
            plan.spray(offset, y + 1, 0, 2, 1);
        }
        plan.spray(0, top + 1, 0, 1, 1);
    }

    static void plum(GroveFeature.Plan plan, RandomSource random, Direction across) {
        int fork = 2 + random.nextInt(2);
        upright(plan, 0, 0, 0, fork);
        for (int sign : new int[]{-1, 1}) {
            plan.log(sign, fork, 0, across.getAxis());
            int y = fork + (sign > 0 ? 2 : 1);
            upright(plan, sign, 0, fork + 1, y);
            plan.log(2 * sign, y, 0, across.getAxis());
            fan(plan, 2 * sign, y, 0, 2);
        }
        plan.log(0, fork, 1, across.getClockWise().getAxis());
        plan.spray(0, fork + 1, 1, 2, 2);
    }

    private static void fig(GroveFeature.Plan plan, RandomSource random, Direction across) {
        int top = 7 + random.nextInt(3);
        upright(plan, 0, 0, 0, top);
        for (int side : new int[]{-1, 1}) {
            int y = top + side - 1;
            for (int i = 1; i <= 4; i++) plan.log(i * side, y, 0, across.getAxis());
            upright(plan, side * 3, 0, y - 2 - random.nextInt(2), y - 1);
            fan(plan, side * 3, y, 0, 3);
        }
        fan(plan, 0, top + 1, 0, 3);
    }

    static boolean oldFig(GroveFeature.Plan plan, WorldGenLevel level, RandomSource random, Direction across) {
        int top = 28 + random.nextInt(7);
        // Two root walls enclose a two-block-wide walk-through arch.
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x * z) == 4) continue;
                if (x == 0 || x == 1) {
                    for (int y = 0; y < 4; y++) if (!TrailGrade.clear(level, plan.at(x, y, z))) return false;
                } else {
                    int low = foot(plan, level, x, z);
                    if (low > 0) return false;
                    upright(plan, x, z, low, 4);
                }
                if (Math.abs(x) + Math.abs(z) <= 2) upright(plan, x, z, 4, top - 8);
            }
        }
        upright(plan, 0, 0, top - 7, top);
        for (int side : new int[]{-1, 1}) {
            for (int n = 3; n <= 6; n++) {
                int low = foot(plan, level, n * side, 0);
                if (low > 0) break;
                upright(plan, n * side, 0, low, 6 - n);
            }
        }
        for (int n = 0; n < 8; n++) {
            int y = top - 12 + n * 2;
            int length = 5 + random.nextInt(4);
            int sign = (n & 2) == 0 ? 1 : -1;
            boolean along = (n & 1) == 0;
            var axis = along ? across.getAxis() : across.getClockWise().getAxis();
            for (int i = 1; i <= length; i++) {
                int x = along ? i * sign : 0;
                int z = along ? 0 : i * sign;
                plan.log(x, y, z, axis);
                if (i == 3) plan.log(x, ++y, z, Direction.Axis.Y);
                if (i == length - 1) upright(plan, x, z, y - 3 - random.nextInt(4), y - 1);
                if (i == length || i == 3) fan(plan, x, y, z, 3);
            }
        }
        upright(plan, 0, 0, top, top + 2);
        fan(plan, 0, top + 3, 0, 3);
        return true;
    }

    private static int foot(GroveFeature.Plan plan, WorldGenLevel world, int x, int z) {
        for (int low = 0; low >= -3; low--) {
            var pos = plan.at(x, low - 1, z);
            if (world.getBlockState(pos).is(BlockTags.DIRT)) return low;
            if (!TrailGrade.clear(world, pos)) break;
        }
        return 1;
    }
}
