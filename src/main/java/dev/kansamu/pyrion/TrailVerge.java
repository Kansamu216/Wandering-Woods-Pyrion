package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Finish the reserved strips after the ferry road, both forks and their markers have been built. */
final class TrailVerge {
    private TrailVerge() {}

    // Keep the existing fine grain inside broader runs of roots and compacted earth.
    static Block tread(long seed, BlockPos feet, boolean rootFleck) {
        double roots = ForestFloor.noise(seed ^ 0x54d7L, feet.getX(), feet.getZ(), 3.4);
        return roots > (rootFleck ? -.30 : .24) ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT;
    }

    static boolean earth(BlockState state) {
        return state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT);
    }

    static boolean isTread(BlockState state) {
        return earth(state) || state.is(Pyrion.WORN_PAVERS.get());
    }

    // A buried course shows through in patches. Wear eats into both edges first.
    static boolean exposed(long seed, int x, int z, int distance) {
        if (distance > 1) return false;
        double chip = (RootWalk.siteKey(seed ^ 0x7142L, x, z) >>> 11) * 0x1.0p-53;
        if (chip >= .88) return false;
        double course = ForestFloor.noise(seed ^ 0xd152L, x, z, 4.6)
                + .52 * ForestFloor.noise(seed ^ 0x9ef1L, x, z, 1.85);
        return course > (distance == 0 ? .18 : .47) + .36 * (chip - .5);
    }

    static boolean finish(WorldGenLevel world, BlockPos feet, int distance) {
        if (exposed(world.getSeed(), feet.getX(), feet.getZ(), distance)) {
            var floor = feet.below();
            // The same row can include a bridge, a marker footing or an unpaved obstruction.
            if (world.ensureCanWrite(floor) && earth(world.getBlockState(floor)) && world.isEmptyBlock(feet)) {
                return world.setBlock(floor, Pyrion.WORN_PAVERS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return distance > 0 && plant(world, feet, distance);
    }

    // A bend includes every horizontal step to the next row, even across a chunk seam.
    record Span(int first, int last, int radius) {
        int distance(int x) {
            return Math.max(0, Math.max(Math.min(first, last) - x, x - Math.max(first, last)));
        }

        boolean near(ChunkPos chunk) {
            return chunk.getMinBlockX() <= Math.max(first, last) + radius
                    && chunk.getMaxBlockX() >= Math.min(first, last) - radius;
        }
    }

    record Row(Span road, Span fork) {
        Row(int z) {
            this(new Span(HighwoodPlan.roadX(z), HighwoodPlan.roadX(z + 1), 6),
                    z >= ResinBend.START && z <= ResinBend.END ? new Span(ResinBend.x(z), ResinBend.x(z + 1), 8)
                    : z >= QuarryTrail.FORK && z < QuarryTrail.MOUTH ? new Span(QuarryTrail.x(z), QuarryTrail.x(z + 1), 7)
                    : null);
        }

        Span nearest(int x) {
            return fork != null && fork.distance(x) < road.distance(x) ? fork : road;
        }
    }

    // One bank can creep across the outermost step. On a single-file row the
    // opposite shoulder stays worn, so even a long patch leaves a visible track.
    record GrassPatch(int core, int side) {
        static GrassPatch at(long seed, Row row, int z) {
            if (z < 12 || z >= HighwoodPlan.TRAIL_END - 6 || Math.abs(z - GroveArch.Z) <= 5) return null;
            int y = HighwoodPlan.pathY(z);
            if (HighwoodPlan.pathY(z - 1) != y || HighwoodPlan.pathY(z + 1) != y) return null;
            var road = row.road;
            if (row.fork != null && Math.min(row.fork.distance(road.first), row.fork.distance(road.last)) <= 3)
                return null;
            double spread = ForestFloor.noise(seed ^ 0x2172L, road.first, z, 4.3);
            if (Math.abs(spread) < .32) return null;
            int side = spread < 0 ? -1 : 1;
            int core = side < 0 ? Math.min(road.first, road.last) : Math.max(road.first, road.last);
            if (exposed(seed, core, z, 0) || exposed(seed, core + side, z, 1)) return null;
            return new GrassPatch(core, side);
        }

        boolean tuft(long seed, int x, int z) {
            double roll = (RootWalk.siteKey(seed ^ 0x7efL, x, z) >>> 11) * 0x1.0p-53;
            return roll < (x == core ? .68 : .85);
        }

        boolean grow(WorldGenLevel world, BlockPos feet) {
            var floor = feet.below();
            if (!world.ensureCanWrite(floor) || !world.ensureCanWrite(feet) || !world.isEmptyBlock(feet)
                    || !earth(world.getBlockState(floor))) return false;
            if (!world.setBlock(floor, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS)) return false;
            if (tuft(world.getSeed(), feet.getX(), feet.getZ())) {
                world.setBlock(feet, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            return true;
        }
    }

    static boolean place(WorldGenLevel world, ChunkPos chunk, int start, int end) {
        if (start > end || chunk.getMinBlockX() > QuarryTrail.X + 8 || chunk.getMaxBlockX() < -32) return false;
        boolean changed = false;
        for (int z = Math.max(start, 12); z <= end; z++) {
            var row = new Row(z);
            if (!row.road.near(chunk) && (row.fork == null || !row.fork.near(chunk))) continue;
            int roadY = HighwoodPlan.pathY(z);
            var grass = GrassPatch.at(world.getSeed(), row, z);
            boolean quarry = row.fork != null && z >= QuarryTrail.FORK;
            int forkY = quarry ? QuarryTrail.y(z) : roadY;
            boolean hollow = Math.abs(z - ResinBend.MID) <= 5;
            int hollowX = hollow ? ResinBend.site(0, 0).getX() : 0;
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                var span = row.nearest(x);
                int d = span.distance(x);
                if (d > span.radius) continue;
                // Keep the cache, resin faces and the quarry entrance clear for gathering.
                if (hollow && Math.abs(x - hollowX) <= 6
                        || quarry && span == row.fork && z >= QuarryTrail.MOUTH - 4) continue;
                var feet = new BlockPos(x, span == row.road ? roadY : forkY, z);
                if (WoodlandClearance.structure(world, feet)) continue;
                if (grass != null && span == row.road && d <= 1) {
                    if (x == grass.core || x == grass.core + grass.side) {
                        changed |= grass.grow(world, feet);
                        continue;
                    }
                    if (d == 1 && !exposed(world.getSeed(), x, z, d)) continue;
                }
                changed |= finish(world, feet, d);
            }
        }
        return changed;
    }

    static boolean plant(WorldGenLevel world, BlockPos feet, int distance) {
        if (distance <= 0) return false;
        // Follow the bank within two blocks of the track. Never cut or fill a slope.
        if (distance > 1) {
            feet = feet.above(2);
            for (int i = 0; i < 4 && world.isEmptyBlock(feet.below()); i++) feet = feet.below();
        }
        var floor = feet.below();
        if (!world.ensureCanWrite(floor) || !world.ensureCanWrite(feet) || !world.isEmptyBlock(feet)) return false;
        var soil = world.getBlockState(floor);
        boolean edge = distance == 1;
        if (edge ? !earth(soil) : !TrailGrade.soil(world, floor)) return false;
        long seed = world.getSeed();
        int x = feet.getX(), z = feet.getZ();
        double patch = ForestFloor.noise(seed ^ 0x83a6L, x, z, 6.5)
                + .52 * ForestFloor.noise(seed ^ 0xfab4L, x, z, 2.3);
        double bed = ForestFloor.bed(seed, x, z);
        long key = RootWalk.siteKey(seed ^ 0x71afL, x, z);
        double roll = (key >>> 11) * 0x1.0p-53;
        boolean changed = false;
        if (edge) {
            if (patch < .08 + .38 * roll) return false;
            var margin = bed < -.28 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
            changed = world.setBlock(floor, margin.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        double growth = WoodlandAtlas.fade(distance, 1, 4);
        double density = (.23 + .64 * growth) * WoodlandAtlas.fade(patch, -.68, .39);
        if (roll >= density) return changed;
        // Short, patchy turf beside the tread. Fern crowns rise only in the outer clumps.
        Block cover = bed > .30 ? Blocks.MOSS_CARPET : bed < -.16 || edge ? Blocks.SHORT_GRASS : Blocks.FERN;
        if (cover == Blocks.FERN && distance >= 3 && (key & 7) == 1) cover = WorkshopTrees.FAN_FERN.get();
        if (distance >= 4 && patch > .32 && bed > -.16 && (key & 3) == 0
                && world.ensureCanWrite(feet.above()) && world.isEmptyBlock(feet.above())) {
            cover = Blocks.LARGE_FERN;
        }
        var state = cover.defaultBlockState();
        if (!state.canSurvive(world, feet) || !world.setBlock(feet, state, Block.UPDATE_CLIENTS)) return changed;
        if (cover == Blocks.LARGE_FERN) {
            world.setBlock(feet.above(), state.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        }
        return true;
    }
}
