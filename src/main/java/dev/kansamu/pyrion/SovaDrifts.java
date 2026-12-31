package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

import static dev.kansamu.pyrion.ForestFloor.noise;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Low, wind-scoured outcrops between the snow line and the blue ice. */
final class SovaDrifts {
    private SovaDrifts() {}

    static void scatter(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos cursor) {
        // Read the unmodified slope once. At a chunk edge use the inward difference.
        int[] heights = new int[256];
        for (int i = 0; i < heights.length; i++) {
            heights[i] = SovaUplands.ground(world, cursor, chunk.getBlockX(i & 15), chunk.getBlockZ(i >> 4));
        }
        for (int i = 0; i < heights.length; i++) {
            int y = heights[i];
            if (y < 63 || y + 3 >= world.getMaxBuildHeight()) continue;
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            var floor = world.getBlockState(cursor.set(x, y, z));
            if (!rockOrSnow(floor) || RegionMap.at(x, z) != RegionMap.Region.SOVA
                    || HorizonFringe.protectedSite(x, z) || HorizonFringe.depth(RegionMap.Region.SOVA, x, z) < 28
                    || Math.abs(x + 1976) <= 28 && Math.abs(z - 2072) <= 8) continue;
            double river = Horizons.iceDistance(x, z);
            if (river < 30) continue;
            int west = heights[i - Math.min(2, i & 15)], east = heights[i + Math.min(2, 15 - (i & 15))];
            int north = heights[i - 16 * Math.min(2, i >> 4)], south = heights[i + 16 * Math.min(2, 15 - (i >> 4))];
            int dx = east - west, dz = south - north;
            // Do not interpret an adjoining cedar crown as a cliff.
            if (Math.abs(dx) > 10 || Math.abs(dz) > 10) continue;
            double grade = Math.min(1, Math.hypot(dx, dz) / 4);
            double face = Math.clamp((dx - .4 * dz) / 4, -1, 1);
            double score = exposure(world.getSeed(), x, y, z, river, grade, face);
            if (score < .53) {
                if (floor.is(Blocks.SNOW_BLOCK) && river >= 48) {
                    bank(world, cursor, x, y, z, heights, i, face);
                }
                continue;
            }
            var p = new BlockPos(x, y, z);
            // A one-block crest sits against higher ground. Its lee carries a snow tail.
            boolean crest = score > .86 && grade > 0 && grade < 1 && Math.max(east, north) > y;
            place(world, p, crest, face < -.15);
        }
    }

    // Round the foot of a riser without raising its downhill lip. Ignore neighbours
    // outside this chunk, and never bury herbs, low branches or existing deep snow.
    private static void bank(WorldGenLevel world, BlockPos.MutableBlockPos cursor, int x, int y, int z,
                             int[] heights, int i, double face) {
        int left = (i & 15) == 0 ? y : heights[i - 1];
        int right = (i & 15) == 15 ? y : heights[i + 1];
        int back = i < 16 ? y : heights[i - 16];
        int front = i >= 240 ? y : heights[i + 16];
        int rise = Math.max(Math.max(left, right), Math.max(back, front)) - y;
        if (rise < 1 || rise > 2 || Math.min(Math.min(left, right), Math.min(back, front)) < y) return;
        if (!world.isEmptyBlock(cursor.set(x, y + 2, z)) || !world.ensureCanWrite(cursor.set(x, y + 1, z))) return;
        var cover = world.getBlockState(cursor);
        int layers = rise == 2 ? 6 : (face > .35 ? 4 : 5);
        if (cover.isAir() || cover.is(Blocks.SNOW) && cover.getValue(SnowLayerBlock.LAYERS) < layers) {
            SovaUplands.snow(world, cursor, x, y, z, layers);
        }
    }

    static double exposure(long seed, int x, int y, int z, double river, double grade, double face) {
        // Long axis east by north. The two scales bend the streaks around broad snowfields.
        double bend = noise(seed ^ 0xe20bL, x, z, 27);
        double streak = noise(seed ^ 0xd681L, .33 * x, z + .38 * x + 5 * bend, 5.6);
        double moraine = 1 - fade(river, 36, 63);
        double line = 1 - fade(z - RegionMap.snowline(x), 56, 125);
        double lee = SovaUplands.shelter(seed, x, y, z);
        return .55 * streak + .25 * bend + .17 * ForestFloor.bed(seed, x, z)
                + .29 * grade + .13 * face + .20 * moraine + .13 * line - .16 * lee;
    }

    private static boolean rockOrSnow(BlockState state) {
        return state.is(Blocks.SNOW_BLOCK) || state.is(Pyrion.FROST_GNEISS.get());
    }

    static boolean place(WorldGenLevel world, BlockPos floor, boolean crest, boolean lee) {
        var cap = floor.above();
        var cover = world.getBlockState(cap);
        boolean dust = cover.is(Blocks.SNOW);
        if (!rockOrSnow(world.getBlockState(floor)) || !world.ensureCanWrite(floor)
                || !world.ensureCanWrite(cap) || !world.isEmptyBlock(cap.above())
                || !cover.isAir() && (!dust || cover.getValue(SnowLayerBlock.LAYERS) > 3)) return false;
        var under = world.getBlockState(floor.below());
        if (!rockOrSnow(under) && !under.is(Blocks.ANDESITE) && !under.is(Blocks.PACKED_ICE)
                && !under.is(Pyrion.BANDED_ICE.get()) && !under.is(Blocks.BLUE_ICE)) return false;
        var rock = Pyrion.FROST_SCREE.get().defaultBlockState();
        if (!world.setBlock(floor, rock, Block.UPDATE_CLIENTS)) return false;
        if (crest) world.setBlock(cap, rock, Block.UPDATE_CLIENTS);
        else if (lee) SovaUplands.snow(world, new BlockPos.MutableBlockPos(), floor.getX(), floor.getY(), floor.getZ(), 2);
        else if (dust) world.setBlock(cap, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }
}
