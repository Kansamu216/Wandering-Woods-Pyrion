package dev.kansamu.pyrion.forge.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class HighwoodFeature extends Feature<NoneFeatureConfiguration> {
    private final TreeSpecies tree;

    HighwoodFeature(TreeSpecies tree) {
        super(NoneFeatureConfiguration.CODEC);
        this.tree = tree;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        var origin = context.origin();
        if (!world.getBlockState(origin.below()).is(BlockTags.DIRT)) return false;
        var random = context.random();
        var across = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        var plan = new GroveFeature.Plan(tree, origin, across);
        if (tree == TreeSpecies.CLOUDCROWN) return cloudcrown(plan, world, random, across);
        if (tree == TreeSpecies.COPPERPINE) pine(plan, random, across);
        else if (tree == TreeSpecies.SILVERWILLOW) willow(plan, random, across);
        else if (tree == TreeSpecies.INKPLUME) inkplume(plan, random, across);
        else if (tree == TreeSpecies.HONEYPLUM) plum(plan, random, across);
        else fig(plan, random, across);
        return plan.place(world);
    }

    private static boolean cloudcrown(GroveFeature.Plan plan, WorldGenLevel world, RandomSource random, Direction across) {
        int top = 27 + random.nextInt(19);
        int prevailing = random.nextInt(4);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (!world.getBlockState(plan.at(x, -1, z)).is(BlockTags.DIRT)) return false;
                int taper = x == 0 && z == 0 ? 0 : (x == 0 || z == 0 ? 4 : 10) + random.nextInt(4);
                upright(plan, x, z, 0, top - taper);
            }
        }
        var anchors = new java.util.ArrayList<BlockPos>();
        for (int side = 0; side < 4; side++) {
            int dx = side == 0 ? 1 : side == 2 ? -1 : 0;
            int dz = side == 1 ? 1 : side == 3 ? -1 : 0;
            int reach = 3 + random.nextInt(2);
            for (int i = 2; i <= reach; i++) {
                if (!world.getBlockState(plan.at(dx * i, -1, dz * i)).is(BlockTags.DIRT)) break;
                upright(plan, dx * i, dz * i, 0, (reach - i) * (reach - i) + random.nextInt(2));
            }
            int tiers = side == prevailing || random.nextBoolean() ? 2 : 1;
            for (int tier = 0; tier < tiers; tier++) {
                int y = top - 4 - tier * 8 - random.nextInt(6);
                int reachOut = side == prevailing ? 6 : 3 + random.nextInt(3);
                var axis = dx == 0 ? across.getClockWise().getAxis() : across.getAxis();
                int x = 0, z = 0;
                for (int step = 1; step <= reachOut; step++) {
                    x += dx;
                    z += dz;
                    plan.log(x, y, z, axis);
                    if (step % 2 == 0) plan.log(x, ++y, z, Direction.Axis.Y);
                    if (step == 3) {
                        int bend = random.nextBoolean() ? 1 : -1;
                        x -= dz * bend;
                        z += dx * bend;
                        plan.log(x, y, z, dx == 0 ? across.getAxis() : across.getClockWise().getAxis());
                    }
                }
                int width = side == prevailing ? 4 : 3;
                plan.spray(x, y, z, 2, 2);
                plan.spray(x, y + 1, z, dx == 0 ? width : 3, dz == 0 ? width : 3);
                plan.spray(x + dx, y + 2, z + dz, 2, 2);
                plan.spray(x + dx, y + 3, z + dz, 1, 1);
                if (side == prevailing) plan.spray(x - dx, y + 2, z - dz, 2, 2);
                anchors.add(plan.at(x + dx, y, z + dz));
                anchors.add(plan.at(x + 2 * dz, y, z - 2 * dx));
            }
        }
        fan(plan, 0, top, 0, 4);
        if (!plan.place(world)) return false;
        for (var anchor : anchors) {
            if (world.ensureCanWrite(anchor) && world.getBlockState(anchor).is(TreeSpecies.CLOUDCROWN.leaves.get())) {
                LeafdropVine.hang(world, anchor, 4 + random.nextInt(10), random.nextInt(4) == 0);
            }
        }
        return true;
    }

    private static void upright(GroveFeature.Plan plan, int x, int z, int low, int high) {
        for (int y = low; y <= high; y++) plan.log(x, y, z, Direction.Axis.Y);
    }

    private static void fan(GroveFeature.Plan plan, int x, int y, int z, int radius) {
        plan.spray(x, y, z, radius, radius - 1);
        plan.spray(x, y + 1, z, radius - 1, radius - 1);
        plan.spray(x, y + 2, z, 1, 1);
    }

    private static void willow(GroveFeature.Plan plan, RandomSource random, Direction across) {
        int top = 5 + random.nextInt(5);
        upright(plan, 0, 0, 0, top);
        plan.spray(0, top + 1, 0, 2, 2);
        for (int side = 0; side < 4; side++) {
            int x = side == 0 ? 1 : side == 2 ? -1 : 0;
            int z = side == 1 ? 1 : side == 3 ? -1 : 0;
            int y = top - random.nextInt(2);
            var axis = x == 0 ? across.getClockWise().getAxis() : across.getAxis();
            plan.log(x, y, z, axis);
            plan.log(x * 2, y, z * 2, axis);
            plan.spray(x * 2, y, z * 2, 2, 2);
            plan.spray(x * 2, y + 1, z * 2, 1, 1);
            for (int offset = -1; offset <= 1; offset++) {
                int drop = 1 + random.nextInt(3);
                for (int j = 1; j <= drop; j++) {
                    plan.leaf(4 * x + offset * z, y - j, 4 * z + offset * x);
                }
            }
        }
    }

    private static void inkplume(GroveFeature.Plan plan, RandomSource random, Direction across) {
        int top = 8 + random.nextInt(2);
        upright(plan, 0, 0, 0, top);
        for (int tier = 0; tier < 5; tier++) {
            int y = top - 5 + tier;
            int sign = tier % 2 == 0 ? 1 : -1;
            int x = tier % 3 == 1 ? 0 : sign;
            int z = x == 0 ? sign : 0;
            int length = tier < 3 ? 2 : 1;
            for (int i = 1; i <= length; i++) {
                plan.log(x * i, y, z * i, x == 0 ? across.getClockWise().getAxis() : across.getAxis());
            }
            plan.spray(x * length, y, z * length, x == 0 ? 1 : 2, z == 0 ? 1 : 2);
            plan.spray(x * (length + 1), y + 1, z * (length + 1), 1, 1);
        }
        plan.spray(0, top, 0, 1, 1);
        plan.spray(0, top + 1, 0, 1, 1);
        plan.leaf(0, top + 2, 0);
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
        int top = 6 + random.nextInt(7);
        upright(plan, 0, 0, 0, top);
        int lowSide = random.nextBoolean() ? 1 : -1;
        for (int side : new int[]{-1, 1}) {
            int y = top - (side == lowSide ? 2 : 0);
            int reach = 2 + random.nextInt(3);
            int elbow = 1 + random.nextInt(reach - 1);
            for (int i = 1; i <= reach; i++) {
                plan.log(i * side, y, 0, across.getAxis());
                if (i == elbow) plan.log(i * side, ++y, 0, Direction.Axis.Y);
            }
            int fork = random.nextInt(3) - 1;
            if (fork != 0) plan.log(side * reach, y, fork, across.getClockWise().getAxis());
            fan(plan, side * reach, y, fork, reach == 2 ? 2 : 3);
        }
        fan(plan, 0, top + 1, 0, 3);
    }

}
