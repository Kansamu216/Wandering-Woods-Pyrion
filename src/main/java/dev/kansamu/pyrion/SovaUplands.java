package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.ForestFloor.noise;
import static dev.kansamu.pyrion.Horizons.put;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Wind combs the dry shoulders into fins. In their lee the same snow shelf holds tarns and cedar woods. */
final class SovaUplands {
    private SovaUplands() {}

    // Return true when this stand takes the place of the ordinary bank groves.
    static boolean decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        double interior = SovaGlacier.interior(cx, cz);
        double river = Horizons.iceDistance(cx, cz);
        if (Math.abs(cx + 1224) <= 88 && cz >= 1344 && cz <= 1648) return false;
        var terrain = world.getChunk(chunk.x, chunk.z);
        if (!terrain.getBlockEntitiesPos().isEmpty()
                || terrain.getAllReferences().values().stream().anyMatch(starts -> !starts.isEmpty())) return false;

        long seed = world.getSeed();
        // Leave the iceway and outposts to their own passes. The outer snow belt
        // and moraine still need the ordinary groves, even when we add scree.
        if (interior <= 0 || river < 48) {
            SovaDrifts.scatter(world, chunk, pos);
            return false;
        }
        var hollow = SovaHollow.site(world, chunk, pos);
        for (int i = 0; i < 256; i++) {
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            int y = ground(world, pos, x, z);
            if (y < 63) continue;
            var floor = world.getBlockState(pos.set(x, y, z));
            if (!floor.is(Blocks.SNOW_BLOCK) && !floor.is(Pyrion.FROST_GNEISS.get())) continue;
            if (hollow != null && hollow.column(world, pos, x, y, z)) continue;
            double weight = SovaGlacier.interior(x, z);
            if (river < 104) weight *= fade(Horizons.iceDistance(x, z), 49, 77);
            if (weight > 0) surface(world, pos, x, y, z, weight);
        }
        if (hollow != null) return true;
        if (interior < .5 || river < 62) {
            SovaDrifts.scatter(world, chunk, pos);
            return false;
        }
        if (SovaCarvings.place(world, chunk, pos)) return true;
        var random = RandomSource.create(RootWalk.siteKey(seed ^ 0x65374L, chunk.x, chunk.z));
        SovaCedars.stand(world, chunk, pos, random);
        SovaDrifts.scatter(world, chunk, pos);
        boolean ice = river <= 165 && SovaWindIce.candidate(seed, chunk);
        if (ice) {
            SovaWindIce.place(world, chunk, pos);
        } else {
            SovaSnowCedar.place(world, chunk, pos);
        }
        SovaThickets.scatter(world, chunk, pos, ice);
        return true;
    }

    static int ground(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z) {
        int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        return world.getBlockState(pos.set(x, y, z)).is(Blocks.SNOW) ? y - 1 : y;
    }

    static double shelter(long seed, int x, int y, int z) {
        double lee = noise(seed ^ 0x5f18L, x, z, 39);
        double wet = noise(seed ^ 0xc31aL, x + 8 * lee, z, 57);
        return .78 * wet + .52 * lee - .95 * fade(y, 97, 151);
    }

    private static void surface(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int y, int z, double weight) {
        long seed = world.getSeed();
        double lee = shelter(seed, x, y, z);
        double drift = noise(seed ^ 0x7f4eL, x, z, 8);
        double bed = ForestFloor.bed(seed, x, z);
        long key = RootWalk.siteKey(seed ^ 0x437aL, x, z);
        // The ice sits within one step of all three shelf heights, even across chunk boundaries.
        if (y >= 75 && y <= 77 && weight > .5) {
            double bowl = 1 - Math.hypot(x + 1992 + .32 * (z - 2072), .58 * (z - 2072)) / 13;
            double pool = noise(seed ^ 0x36bfL, x, z, 22) + .45 * lee - .77;
            double depth = Math.max(bowl, pool) + .16 * drift + .09 * bed - (1 - weight);
            if (depth > 0) {
                clearDust(world, pos, x, y, z);
                if (y == 77) put(world, pos, x, y, z, Blocks.AIR);
                for (int h = 74; h < 76; h++) {
                    put(world, pos, x, h, z, depth > .3 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
                }
                put(world, pos, x, 76, z, depth < .14 ? Pyrion.BANDED_ICE.get() : Blocks.ICE);
                return;
            }
        }

        double wind = fade(-lee - .32 * drift, .18, .96) * weight;
        double seam = noise(seed ^ 0x4027L, x + 6 * bed, z + 4 * drift, 19);
        double rib = 1 - fade(Math.abs(seam + .18 * drift), .035, .35);
        int rise = (int) (wind * rib * (8 + 4 * bed));
        boolean bare = wind + .19 * bed > .35;
        if (bare || rise > 0) {
            int stripe = (int) Math.floor(.24 * x - .13 * z + 1.6 * drift);
            for (int h = y - 4; h <= y + rise; h++) {
                int band = Math.floorMod(h + stripe, 8);
                Block layer = band == 0 ? Blocks.ANDESITE : Pyrion.FROST_GNEISS.get();
                if (band == 1 && bed > .15) layer = Pyrion.BANDED_ICE.get();
                put(world, pos, x, h, z, layer);
            }
            if (rise == 0) clearDust(world, pos, x, y, z);
            if (drift + .38 * bed > .12) snow(world, pos, x, y + rise, z, 2 + (int) (5 * drift));
            return;
        }

        double thaw = (lee + .5 * bed - .29 * drift) * weight;
        if (thaw > .49 && y < 122) {
            boolean moss = thaw > .85 && bed > .15;
            put(world, pos, x, y, z, moss ? Blocks.MOSS_BLOCK : Blocks.PODZOL);
            put(world, pos, x, y - 1, z, Blocks.DIRT);
            clearDust(world, pos, x, y, z);
            if ((key & 7) < 3) {
                Block plant = moss && drift < -.35 ? Blocks.MOSS_CARPET : Blocks.FERN;
                if (bed > .43 && (key & 3) == 0) plant = HorizonMaterials.RIME_BELL.get();
                put(world, pos, x, y + 1, z, plant);
            }
        } else if (weight > .45) {
            double hollow = bed + .52 * lee - .36 * drift;
            if (hollow > .51 && (key & 7) <= 1 && y < 136) {
                put(world, pos, x, y + 1, z, HorizonMaterials.RIME_BELL.get());
            } else if (drift > -.18) {
                snow(world, pos, x, y, z, (int) (2.5 + 4 * drift - 1.4 * bed));
            }
        }
    }

    private static void clearDust(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        if (world.getBlockState(pos.set(x, y + 1, z)).is(Blocks.SNOW)) put(world, pos, x, y + 1, z, Blocks.AIR);
    }

    static void snow(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int y, int z, int layers) {
        var cap = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.clamp(layers, 1, 7));
        if (cap.canSurvive(world, pos.set(x, y + 1, z))) world.setBlock(pos, cap, Block.UPDATE_CLIENTS);
    }
}
