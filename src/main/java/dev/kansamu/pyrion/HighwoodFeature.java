package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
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
        if (tree == WorkshopTrees.CLOUDCROWN && world instanceof WorldGenRegion) {
            return wildCloudcrown(world, origin);
        }
        if (ancient && world instanceof net.minecraft.server.level.WorldGenRegion) {
            return FigSite.place(world, origin, false);
        }
        var stand = HighwoodStand.ORIGINAL;
        if (world instanceof WorldGenRegion && world.getLevel().dimension() == GroveTravel.WOODS) {
            stand = HighwoodStand.at(world.getSeed(), origin.getX(), origin.getZ());
            if (!stand.grows(world.getSeed(), origin.getX(), origin.getZ(), tree)) return false;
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
            fig(fig, shape, across, stand);
            if (!fig.place(world)) return false;
            ApricotBracket.decorate(world, fig, false, across);
            fig.hangRoots(world, false);
            FigCicada.decorate(world, origin, false);
            int xBank = origin.getX(), zBank = origin.getZ();
            if (WoodlandAtlas.gorgeWeight(xBank, zBank) > .5 && shape.nextInt(3) == 0) {
                var side = xBank < WoodlandAtlas.inletX(zBank) ? Direction.EAST : Direction.WEST;
                var knot = origin.above().relative(side);
                if (world.isEmptyBlock(knot.relative(side))) {
                    SapKnot.attach(world, knot, side);
                    if (world.getBlockState(knot).is(Pyrion.SAP_KNOT.get())) {
                        ApricotBracket.attach(world, origin.above(2), side.getOpposite());
                    }
                }
            }
            return true;
        }
        if (!world.getBlockState(origin.below()).is(BlockTags.DIRT)) return false;
        var random = world instanceof net.minecraft.server.level.WorldGenRegion
                ? RandomSource.create(world.getSeed() ^ net.minecraft.util.Mth.getSeed(origin))
                : context.random();
        var across = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        var plan = new GroveFeature.Plan(tree, origin, across);
        if (tree == WorkshopTrees.CLOUDCROWN) return cloudcrown(plan, world, random, across);
        if (tree == WorkshopTrees.COPPERPINE) pine(plan, random, across, stand);
        else if (tree == WorkshopTrees.SILVERWILLOW) willow(plan, random, across);
        else if (tree == WorkshopTrees.INKPLUME) inkplume(plan, random, across, stand);
        else if (tree == WorkshopTrees.HONEYPLUM) plum(plan, random, across);
        else if (ancient) {
            if (!oldFig(plan, world, random, across)) return false;
        } else fig(plan, random, across, stand);
        return plan.place(world);
    }

    // The longest wooden limb reaches six blocks. Keep the skeleton in the owner chunk.
    private static boolean wildCloudcrown(WorldGenLevel world, BlockPos origin) {
        int x = (origin.getX() & ~15) + 6;
        int z = (origin.getZ() & ~15) + 6;
        double valley = WoodlandAtlas.forestWeight(x, z);
        double ridge = ForestFloor.noise(world.getSeed() ^ 0xd351L, x, z, 53);
        double grove = .55 * WoodlandAtlas.fade(ridge, .09, .74);
        double weight = Math.max(valley, grove) * ForestFloor.canopy(world.getSeed(), x, z);
        double bank = bankCover(world.getSeed(), x, z);
        if (weight <= 0 && bank <= 0) return false;
        var random = RandomSource.create(world.getSeed() ^ Mth.getSeed(x, 0, z));
        boolean grown = random.nextFloat() < (.62 + .3 * ridge) * weight && canopy(world, x, z, random);
        // Keep the original emergents. Vary only the younger trees underneath them.
        var cohort = world.getLevel().dimension() == GroveTravel.WOODS
                ? HighwoodStand.at(world.getSeed(), x, z) : HighwoodStand.ORIGINAL;
        weight = Math.min(1, weight * cohort.cover());
        bank = Math.min(1, bank * cohort.cover());
        int remaining = grown ? 1 : 2;
        for (int i = 0; weight > 0 && i < 7 && remaining > 0; i++) {
            int bx = x - 3 + random.nextInt(10), bz = z - 3 + random.nextInt(10);
            double distance = streamDistance(bx, bz);
            if (distance < 9 || random.nextFloat() > weight * (distance < 16 ? .32 : .88)) continue;
            var foot = FigSite.forestFloor(world, bx, bz);
            if (!TrailGrade.soil(world, foot.below()) || !TrailGrade.clear(world, foot)) continue;
            if (youngTree(world, foot, random, false)) {
                remaining--;
                grown = true;
            }
        }
        // Separate wet stands fill gaps in the taller trees, especially where a
        // narrow ledge can support a single root but not the giant's broad base.
        if (bank <= 0) return grown;
        var stand = RandomSource.create(RootWalk.siteKey(world.getSeed() ^ 0x45bcL, x, z));
        int count = (int)(bank * 3.4 + stand.nextFloat());
        for (int i = 0; i < 8 && count > 0; i++) {
            int bx = x - 5 + stand.nextInt(14), bz = z - 5 + stand.nextInt(14);
            if (streamDistance(bx, bz) < 12) continue;
            var foot = FigSite.forestFloor(world, bx, bz);
            if (foot.getY() < world.getSeaLevel() + 3 || !TrailGrade.soil(world, foot.below())
                    || !TrailGrade.clear(world, foot) || WoodlandClearance.reserved(world, foot)) continue;
            if (youngTree(world, foot, stand, true)) {
                count--;
                grown = true;
            }
        }
        return grown;
    }

    private static double bankCover(long seed, int x, int z) {
        // Follow the actual bend, western outlet and lake rims, including diagonal reaches.
        double edge = WoodlandAtlas.sample(x, z, 0).toWater();
        double belt = WoodlandAtlas.fade(edge, 0, 17) * (1 - WoodlandAtlas.fade(edge, 56, 97));
        if (belt == 0) return 0;
        double margin = WoodlandAtlas.fade(RegionMap.interior(x, z), 6, 32) * VeyraRelief.openness(x, z);
        double stand = ForestFloor.noise(seed ^ 0x9356L, x, z, 27)
                + .46 * ForestFloor.noise(seed ^ 0x5bc3L, x, z, 12);
        return margin * belt * WoodlandAtlas.fade(stand, -.86, .24);
    }

    private static double streamDistance(int x, int z) {
        return z < 86 ? Double.POSITIVE_INFINITY
                : Math.abs(x - WoodlandAtlas.inletX(z)) + Math.max(0, z - WoodlandAtlas.channel(x));
    }

    private static boolean youngTree(WorldGenLevel world, BlockPos foot, RandomSource random, boolean bank) {
        var across = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        // The bank pass also uses the outer rows of the chunk. Turn the limbs
        // inward so only optional leaves can cross a chunk boundary.
        if (bank && !new ChunkPos(foot).equals(new ChunkPos(foot.relative(across, 3)))) {
            across = across.getOpposite();
        }
        int height = bank ? 8 + random.nextInt(10) : 10 + random.nextInt(13);
        var tree = bank && height < 12 ? WorkshopTrees.BANNERFIG : WorkshopTrees.CLOUDCROWN;
        if (world.getLevel().dimension() == GroveTravel.WOODS) {
            var stand = HighwoodStand.at(world.getSeed(), foot.getX(), foot.getZ());
            height = stand.height(height, 8, bank ? 2 : 4);
        }
        var plan = new GroveFeature.Plan(tree, foot, across);
        upright(plan, 0, 0, 0, height);
        int fork = Math.max(4, height - 3 - random.nextInt(4));
        for (int i = 1; i <= 3; i++) {
            plan.log(i, fork, 0, across.getAxis());
            if (i == 2) {
                fork++;
                plan.log(i, fork, 0, Direction.Axis.Y);
            }
        }
        int bend = random.nextBoolean() ? 1 : -1;
        if (bank && !plan.sameChunk(plan.at(0, 0, 2 * bend))) bend = -bend;
        plan.log(0, height - 2, bend, across.getClockWise().getAxis());
        plan.log(0, height - 2, 2 * bend, across.getClockWise().getAxis());
        fan(plan, 3, fork, 0, 3);
        fan(plan, 0, height - 2, 2 * bend, bank ? 3 : 2);
        if (bank) {
            // Offset the crown away from the lower fork so separate trees meet at their leaf tips.
            fan(plan, -1, height, 0, 3 + random.nextInt(2));
        } else {
            fan(plan, 0, height, 0, 3);
        }
        if (!plan.place(world)) return false;
        if (bank) {
            if (fork >= 8 && random.nextBoolean()) {
                LeafdropVine.hang(world, plan.at(3, fork, 0), 2 + random.nextInt(4), false);
            }
            return true;
        }
        LeafdropVine.hang(world, plan.at(3, fork, 0), 3 + random.nextInt(5), random.nextInt(5) == 0);
        var tip = plan.at(4, fork, 1);
        if (plan.sameChunk(tip) && world.getBlockState(tip).is(WorkshopTrees.CLOUDCROWN.leaves.get())) {
            LeafdropVine.hang(world, tip, 2 + random.nextInt(4), false);
        }
        // Sparse fruit on secondary tree crowns beyond the main creek crossing.
        long key = RootWalk.siteKey(world.getSeed(), foot.getX(), foot.getZ());
        if (Math.floorMod(key, 5) == 0) {
            for (int i = 2; i <= 4; i++) {
                var fruit = plan.at(i, fork - 1, -1);
                if (!plan.sameChunk(fruit) || !world.ensureCanWrite(fruit)) continue;
                for (int drop = 0; drop < 4; drop++, fruit = fruit.below()) {
                    // Only this crown determines the drop. A neighbour's leaf tips yield to the fruit
                    // whether they arrive before or after this tree, even for another cloudcrown.
                    if (plan.occupies(fruit) || !plan.occupies(fruit.above())) continue;
                    var existing = world.getBlockState(fruit);
                    if (!existing.isAir() && !existing.is(BlockTags.LEAVES)) continue;
                    if (!Driftfruit.host(world.getBlockState(fruit.above()))) continue;
                    if (world.setBlock(fruit, Pyrion.DRIFTFRUIT.get().defaultBlockState(), 2)) {
                        world.scheduleTick(fruit, Pyrion.DRIFTFRUIT.get(), 30 + i);
                    }
                    break;
                }
            }
        }
        return true;
    }

    private static boolean canopy(WorldGenLevel world, int x, int z, RandomSource random) {
        int start = random.nextInt(16);
        for (int i = 0; i < 5; i++) {
            int candidate = (start + 7 * i) & 15;
            int bx = x + (candidate & 3), bz = z + (candidate >> 2);
            if (streamDistance(bx, bz) < 8) continue;
            var foot = FigSite.forestFloor(world, bx, bz);
            if (!TrailGrade.soil(world, foot.below()) || !TrailGrade.clear(world, foot)) continue;
            var across = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            var plan = new GroveFeature.Plan(WorkshopTrees.CLOUDCROWN, foot, across);
            if (cloudcrown(plan, world, random, across)) return true;
        }
        return false;
    }

    private static boolean cloudcrown(GroveFeature.Plan plan, WorldGenLevel world, RandomSource random, Direction across) {
        int top = 27 + random.nextInt(19);
        int prevailing = random.nextInt(4);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                int low = 0;
                if (world instanceof WorldGenRegion) {
                    var column = plan.at(x, 0, z);
                    var ground = FigSite.forestFloor(world, column.getX(), column.getZ());
                    low = ground.getY() - column.getY();
                    if (Math.abs(low) > 3 || !TrailGrade.soil(world, ground.below())) return false;
                } else if (!world.getBlockState(plan.at(x, -1, z)).is(BlockTags.DIRT)) return false;
                int taper = x == 0 && z == 0 ? 0 : (x == 0 || z == 0 ? 4 : 10) + random.nextInt(4);
                upright(plan, x, z, low, top - taper);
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
            // A hanging strand may occupy a future trunk column. Only the owner can decide that.
            if (world instanceof WorldGenRegion && !plan.sameChunk(anchor)) continue;
            if (world.ensureCanWrite(anchor) && world.getBlockState(anchor).is(WorkshopTrees.CLOUDCROWN.leaves.get())) {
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

    private static void inkplume(GroveFeature.Plan plan, RandomSource random, Direction across, HighwoodStand stand) {
        int top = stand.height(8 + random.nextInt(2), 8, 2);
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

    private static void pine(GroveFeature.Plan plan, RandomSource random, Direction across, HighwoodStand stand) {
        int top = stand.height(9 + random.nextInt(4), 8, 3);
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

    private static void fig(GroveFeature.Plan plan, RandomSource random, Direction across, HighwoodStand stand) {
        int top = stand.height(6 + random.nextInt(7), 6, 3);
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

    static boolean oldFig(GroveFeature.Plan plan, WorldGenLevel level, RandomSource random, Direction across) {
        return oldFig(plan, level, random, across, false);
    }

    static boolean oldFig(GroveFeature.Plan plan, WorldGenLevel level, RandomSource random, Direction across, boolean walk) {
        int top = walk ? 28 + random.nextInt(7) : 23 + random.nextInt(17);
        // A two-wide passage is reserved for the path that actually crosses the tree.
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x * z) == 4) continue;
                if (walk && (x == 0 || x == 1)) {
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
                // An uphill shoulder ends the tapered root. A log inside the slope would reject the whole grove.
                if (!TrailGrade.clear(level, plan.at(n * side, 0, 0))) break;
                int low = foot(plan, level, n * side, 0);
                if (low > 0) break;
                upright(plan, n * side, 0, low, 6 - n);
            }
        }
        int limbs = walk ? 8 : 6 + random.nextInt(5);
        for (int n = 0; n < limbs; n++) {
            int y = top - 12 + n * 13 / (limbs - 1);
            int length = 5 + random.nextInt(4);
            int sign = (n & 2) == 0 ? 1 : -1;
            boolean along = (n & 1) == 0;
            var axis = along ? across.getAxis() : across.getClockWise().getAxis();
            for (int i = 1; i <= length; i++) {
                int x = along ? i * sign : 0;
                int z = along ? 0 : i * sign;
                plan.log(x, y, z, axis);
                if (i == 3) plan.log(x, ++y, z, Direction.Axis.Y);
                if (i == length - 1) {
                    int rise = 1 + random.nextInt(2);
                    upright(plan, x, z, y + 1, y + rise);
                    y += rise;
                }
                if (i == length || i == 3) fan(plan, x, y, z, 2 + random.nextInt(3));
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
