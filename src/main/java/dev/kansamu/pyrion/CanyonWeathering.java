package dev.kansamu.pyrion;

import dev.kansamu.pyrion.CanyonValleys.Heat;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.Horizons.put;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Finish exposed rock after the kiln, vents, fossil banks and trees have claimed their sites. */
final class CanyonWeathering {
    private CanyonWeathering() {}

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        int[] heights = new int[256];
        for (int i = 0; i < heights.length; i++) {
            heights[i] = world.getHeight(Heightmap.Types.OCEAN_FLOOR, chunk.getBlockX(i & 15),
                    chunk.getBlockZ(i >> 4)) - 1;
        }
        fin(world, chunk, pos, heights);
        for (int i = 0; i < heights.length; i++) {
            int h = heights[i];
            if (h < 63) continue;
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            if (!open(x, z) || !world.isEmptyBlock(pos.set(x, h + 1, z))) continue;
            var floor = world.getBlockState(pos.set(x, h, z));
            boolean rock = dryRock(floor);
            if (!rock && !floor.is(Blocks.COARSE_DIRT) && !floor.is(Pyrion.CREEKSTONE.get())) continue;

            double river = ThermalCanyon.creek(z);
            double distance = Math.abs(x - river);
            var cut = CanyonValleys.section(x, z, river);
            double wet = distance < 68 ? ThermalCanyon.bankMoisture(x, z, h) : 0;
            if (wet < 0) continue;
            boolean furnace = cut != null && cut.heat() == Heat.FURNACE && cut.edge() < 9;
            if (cut != null && !furnace && distance > 24 && h < 70) {
                wet = Math.max(wet, (1 - fade(h, 64, 70)) * (1 - fade(cut.edge(), -2, 8)));
            }
            // Two tongues of scree descend from the dry side of the old twin flues.
            double kiln = kilnFall(x, z);
            if (wet == 0 && kiln == 0 && !furnace && h < 86) continue;
            long seed = world.getSeed();
            double drift = ForestFloor.noise(seed ^ 0x74a1L, x, z, 13);
            double chips = ForestFloor.noise(seed ^ 0xc6e9L, x + 3 * drift, z, 3.7);
            long key = RootWalk.siteKey(seed ^ 0xf131L, x, z);
            int drop = drop(heights, i);
            if (wet > 0 && drop <= 1) {
                double damp = wet + .44 * drift + .33 * chips;
                if (damp < .55) continue;
                Block soil = damp > 1 ? Blocks.MOSS_BLOCK : damp > .78 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT;
                put(world, pos, x, h, z, soil);
                Block herb = damp > .98 ? Blocks.FERN : damp > .76 ? Blocks.SHORT_GRASS : HorizonMaterials.SUN_SPIKE.get();
                if ((key & 255) < 78 * damp) sprout(world, pos.set(x, h + 1, z), herb);
            } else if (rock && wet == 0) {
                double heat = furnace ? .58 * (1 - fade(Math.abs(cut.across()), 8, 19)) : kiln;
                double scar = .58 * drift + .49 * chips + .13 * Math.min(3, drop) + heat;
                if (scar > .69) {
                    crust(world, pos.set(x, h, z), drop, chips);
                } else if (scar > .34 && drop <= 1 && h < 126 && (key & 255) < 62) {
                    sprout(world, pos.set(x, h + 1, z), chips > .12 ? Blocks.DEAD_BUSH : HorizonMaterials.SUN_SPIKE.get());
                }
            }
        }
        CanyonWind.decorate(world, chunk, pos, heights);
        CanyonKeeper.place(world, chunk, heights);
        CanyonScrub.decorate(world, chunk, pos, heights);
    }

    // Stay outside the creek path, mapped grove, fossil forks, seam banks and every landmark throat.
    static boolean open(int x, int z) {
        if (RegionMap.outer(x, z) < 32 || HorizonFringe.depth(RegionMap.Region.CANYON, x, z) < 32
                || RegionMap.at(x, z) != RegionMap.Region.CANYON) return false;
        if (Math.abs(x + 800) <= 65 && Math.abs(z - 2250) <= 36
                || Math.abs(x + 710) <= 54 && Math.abs(z - 2373) <= 40
                || Math.abs(x + 952) <= 22 && Math.abs(z - 2120) <= 22
                || Math.abs(x + 824) <= 9 && Math.abs(z - 1976) <= 9) return false;
        double river = ThermalCanyon.creek(z);
        if (Math.abs(x - river) < 14) return false;
        var cut = CanyonValleys.section(x, z, river);
        return cut == null || (!cut.lane() && Math.abs(cut.across()) > 5
                && (Math.abs(cut.along()) > 11 || Math.abs(cut.side() - cut.landmark()) > 9));
    }

    private static double kilnFall(int x, int z) {
        int dx = -824 - x, dz = z - 1976;
        if (dx < 5 || dx > 25 || Math.abs(dz) > 20) return 0;
        double run = Math.min(Math.abs(dz + 3 + .42 * (dx - 7)), Math.abs(dz - 3 - .68 * (dx - 7)));
        return .91 * (1 - fade(run, 1, 6)) * (1 - fade(dx, 12, 25));
    }

    static boolean dryRock(BlockState state) {
        return state.is(HorizonMaterials.RED_SHALE.get()) || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.BASALT);
    }

    static void crust(WorldGenLevel world, BlockPos.MutableBlockPos pos, int drop, double chips) {
        int x = pos.getX(), h = pos.getY(), z = pos.getZ();
        if (!world.isEmptyBlock(pos.set(x, h + 1, z))) return;
        for (int d = 0; d < Math.min(4, drop + 1); d++) {
            if (!dryRock(world.getBlockState(pos.set(x, h - d, z)))) break;
            Block rubble = d == 0 || chips + .23 * d < .66 ? Pyrion.CINDER_BRECCIA.get() : Blocks.BASALT;
            put(world, pos, x, h - d, z, rubble);
        }
    }

    static void sprout(WorldGenLevel world, BlockPos.MutableBlockPos pos, Block plant) {
        var state = plant.defaultBlockState();
        if (world.isEmptyBlock(pos) && state.canSurvive(world, pos)) world.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    static int drop(int[] heights, int i) {
        int low = heights[i];
        if ((i & 15) > 0) low = Math.min(low, heights[i - 1]);
        if ((i & 15) < 15) low = Math.min(low, heights[i + 1]);
        if (i >= 16) low = Math.min(low, heights[i - 16]);
        if (i < 240) low = Math.min(low, heights[i + 16]);
        return heights[i] - low;
    }

    // Small remnants of a hard cap. Validate the entire tilted footprint before touching the first cell.
    private static void fin(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos, int[] heights) {
        long key = RootWalk.siteKey(world.getSeed() ^ 0x4df9L, chunk.x, chunk.z);
        if ((key & 3) != 0) return;
        int cx = 4 + (int) (key >>> 8 & 7), cz = 4 + (int) (key >>> 16 & 7);
        int center = heights[cz * 16 + cx];
        if (center < 95) return;
        int x = chunk.getBlockX(cx), z = chunk.getBlockZ(cz);
        if (ForestFloor.noise(world.getSeed() ^ 0x74a1L, x, z, 13) < -.12) return;
        double length = 2.45 + .14 * (key >>> 28 & 7);
        double width = 1.25 + .14 * (key >>> 32 & 3);
        double tilt = ((key & 8) == 0 ? 1 : -1) * (.26 + .09 * (key >>> 34 & 3));
        int[] rise = new int[49];
        for (int i = 0; i < rise.length; i++) {
            int dx = i % 7 - 3, dz = i / 7 - 3;
            int u = (key & 4) == 0 ? dx : dz, v = (key & 4) == 0 ? dz : dx;
            double radius = Math.hypot(u / length, (v + tilt * u) / width);
            if (radius >= 1) continue;
            int h = heights[(cz + dz) * 16 + cx + dx];
            if (Math.abs(h - center) > 2 || !open(x + dx, z + dz)
                    || !dryRock(world.getBlockState(pos.set(x + dx, h, z + dz)))) return;
            rise[i] = 1 + (int) ((1 - radius * radius) * (3 + (key >>> 24 & 1)));
            for (int dy = 1; dy <= rise[i]; dy++) {
                if (!world.isEmptyBlock(pos.set(x + dx, h + dy, z + dz))) return;
            }
        }
        for (int i = 0; i < rise.length; i++) {
            if (rise[i] == 0) continue;
            int dx = i % 7 - 3, dz = i / 7 - 3;
            int h = heights[(cz + dz) * 16 + cx + dx];
            for (int dy = 1; dy <= rise[i]; dy++) {
                Block block = dy == rise[i] ? Pyrion.CINDER_BRECCIA.get()
                        : dy == 2 ? Blocks.BASALT : HorizonMaterials.RED_SHALE.get();
                put(world, pos, x + dx, h + dy, z + dz, block);
            }
        }
    }
}
