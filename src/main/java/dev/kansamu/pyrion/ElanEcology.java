package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.Horizons.put;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** The same eastbound gusts comb the valley floor and the high meadows. */
final class ElanEcology {
    private ElanEcology() {}

    // Stay beyond the full palette lookup of RegionTransition, including the snow pass.
    static double interior(int x, int z) {
        double west = RegionMap.forestWest(z) - x;
        double snow = RegionMap.snowline(x) - z;
        double margin = Math.min(RegionMap.outer(x, z) - 40, Math.min(west - 52, snow - 96));
        // Keep the low island, the spray fan, the route and the loft's approaches intact.
        margin = Math.min(margin, Math.max(-639 - x, Math.abs(z - 39) - 73));
        margin = Math.min(margin, Math.max(Math.abs(x + 744), Math.abs(z - 136)) - 19);
        return fade(margin, 0, 29);
    }

    private static double gust(long seed, int x, int z, double bend) {
        return ForestFloor.noise(seed ^ 0x7a95L, x * .31, z - .14 * x + 4 * bend, 6.5);
    }

    static void ground(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h,
                       double noise, long hash) {
        double weight = interior(x, z);
        if (weight <= 0 || h < 56 || h >= 128) return;
        // By the southeast corner all possible tree cells have been surfaced.
        if ((x & 15) == 15 && (z & 15) == 15 && weight == 1) copse(world, pos, x, z, hash);

        var floor = world.getBlockState(pos.set(x, h, z));
        if (!floor.is(Blocks.GRASS_BLOCK) && !floor.is(Pyrion.WIND_TUFF.get()) && !floor.is(Blocks.STONE)
                && !floor.is(Blocks.GRAVEL) && !floor.is(Blocks.SAND) && !floor.is(Blocks.DIRT)) return;
        long seed = world.getSeed();
        double bank = ForestFloor.noise(seed ^ 0x83baL, x, z, 38);
        double wind = gust(seed, x, z, bank);
        double roll = (hash >>> 11) * 0x1.0p-53;
        if (h < 63) {
            // Continue the clay tongues and the rock feet through the shallows. Never fill water.
            if (weight * fade(h, 56, 62) + .23 * wind > .49 && world.getBlockState(pos.set(x, h + 1, z)).is(Blocks.WATER)) {
                if (noise + .4 * bank > .15) stone(world, pos, x, z, h, 0, noise, wind);
                else if (wind < -.12) put(world, pos, x, h, z, Blocks.CLAY);
            }
            return;
        }
        if (!world.isEmptyBlock(pos.set(x, h + 1, z))) return;
        double spray = 0;
        for (var island : SkyIslands.near(x >> 4, z >> 4)) {
            if (!island.falls()) continue;
            int dx = x - island.fallX();
            int dz = z - island.z();
            if (dx == 0 && dz == 0) return;
            // Mist hangs farther downstream of the waterfall.
            double radius = Math.hypot(dx * (dx > 0 ? .63 : 1), dz - .14 * dx);
            spray = Math.max(spray, 1 - fade(radius, 4, 22 + 5 * wind));
        }
        double shore = 1 - fade(h, 63, 73 + 5 * bank);
        double wet = weight * (Math.max(spray, .85 * shore) + .31 * bank - .23 * wind - .14 * noise);
        double scour = weight * (.61 * noise + .53 * wind - .32 * bank + .32 * fade(h, 72, 103)) - wet * .48;
        if (scour > .26 || weight > .26 && noise > .06 && wet < .13 && bank < .18) {
            int rise = (int)(fade(scour, .59, 1.24) * (4 + 5 * fade(h, 70, 96)));
            stone(world, pos, x, z, h, rise, noise, wind);
            if (rise < 2 && wind < .18 && roll < .21 * weight) {
                herb(world, pos, x, h + rise + 1, z, HorizonMaterials.CLOUD_BLOOM.get());
            }
            return;
        }
        if (weight + .25 * wind < .42) return;
        boolean damp = wet > .42;
        Block soil = damp ? (wind > .16 ? Blocks.ROOTED_DIRT : Blocks.MOSS_BLOCK)
                : bank + .43 * wind > .03 ? Pyrion.GOLDEN_SOD.get() : Blocks.GRASS_BLOCK;
        if (!floor.is(soil)) put(world, pos, x, h, z, soil);
        double tuft = ForestFloor.noise(seed ^ 0xc74aL, x * .58, z - .14 * x + 2 * noise, 3.6);
        double cover = tuft + .44 * bank + .73 * wet - .38 * wind;
        if (cover > 1.03 && h > 63 && spray < .94) {
            shrub(world, pos, x, h, z, cover, damp);
        } else if (roll < weight * .74 * fade(cover, -.58, .86)) {
            Block herb = Blocks.SHORT_GRASS;
            if (damp) {
                herb = h < 66 ? ForestFlora.RIVER_RUSH.block.get() : WorkshopTrees.FAN_FERN.get();
                if (tuft < -.18) herb = ForestFlora.RAIN_CUP.block.get();
                if (tuft > .41 && (hash & 7) == 0) herb = ForestFlora.MOTH_LILY.block.get();
            } else if (tuft > .35 && (hash & 3) == 0) {
                herb = wind > 0 ? ForestFlora.CREAM_STAR.block.get() : HorizonMaterials.CLOUD_BLOOM.get();
            }
            herb(world, pos, x, h + 1, z, herb);
        }
    }

    private static void copse(WorldGenLevel world, BlockPos.MutableBlockPos pos, int east, int south, long key) {
        // HorizonGroves already handles all chunks in the island index.
        if (!SkyIslands.near(east >> 4, south >> 4).isEmpty()) return;
        double cover = ForestFloor.noise(world.getSeed() ^ 0x9d4fL, east - 7, south - 7, 53);
        if (cover < .14) return;
        int firstX = 0, firstZ = 0;
        int planted = 0;
        for (int i = 0; i < (cover > .55 ? 5 : 2); i++) {
            long sample = RootWalk.siteKey(key, i, 11);
            int x = east - 4 - (int)(sample & 7), z = south - 4 - (int)(sample >>> 8 & 7);
            if (planted > 0 && Math.abs(x - firstX) + Math.abs(z - firstZ) < 6) continue;
            int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            if (!world.getBlockState(pos.set(x, y - 1, z)).is(Pyrion.GOLDEN_SOD.get())) continue;
            long tree = (sample >>> 12 & ~3L) | Direction.EAST.get2DDataValue();
            if (!HorizonTrees.grow(world, pos.set(x, y, z), HorizonTrees.Species.WINDPLUM, tree)) continue;
            if (++planted == 2 || cover <= .55) return;
            firstX = x;
            firstZ = z;
        }
    }

    private static void stone(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z,
                              int h, int rise, double noise, double wind) {
        int depth = 2 + (int)(4 * fade(noise + wind, .1, 1.5));
        int seam = (int)Math.floor(3 * noise + 2 * wind);
        for (int y = h - 1; y >= h - depth; y--) {
            var old = world.getBlockState(pos.set(x, y, z));
            if (!old.is(Blocks.DIRT) && !old.is(Blocks.STONE)) break;
            put(world, pos, x, y, z, (y + seam) % 9 == 0 ? Blocks.TUFF : Pyrion.WIND_TUFF.get());
        }
        for (int y = h; y <= h + rise; y++) {
            var old = world.getBlockState(pos.set(x, y, z));
            if (y > h && !old.isAir()) break;
            Block rock = (y + seam) % 9 == 0 ? Blocks.TUFF : Pyrion.WIND_TUFF.get();
            if (!old.is(rock)) put(world, pos, x, y, z, rock);
        }
    }

    // The western lip rises abruptly, then runs downwind into a long, open saddle.
    static double crest(double u, double v, double phase, double noise) {
        double axis = .18 * u + .27 * Math.sin(phase) + .11 * Math.sin(5 * u + phase);
        double blade = 1 - fade(Math.abs(v - axis + .045 * noise), .018, .28);
        return blade * fade(u, -.96, -.54) * (1 - fade(u, -.54, .33));
    }

    static boolean shoulder(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int top,
                            double drift, double noise, double u, double v, double weight, long hash) {
        double wind = gust(world.getSeed(), x, z, drift);
        double lee = fade(u, -.36, .48) * (1 - fade(Math.abs(v), .43, .88));
        double thicket = weight * (wind + .58 * lee - .26 * noise + .35 * drift);
        if (thicket > 1.03) {
            shrub(world, pos, x, top, z, thicket, false);
            return true;
        }
        double roll = (hash >>> 11) * 0x1.0p-53;
        if (roll >= weight * .72 * fade(Math.abs(wind) + .25 * lee, .29, .98)) return false;
        Block plant = wind < 0 ? ForestFlora.SUN_FAN.block.get() : HorizonMaterials.CLOUD_BLOOM.get();
        if (thicket > .77 && (hash & 7) == 0) plant = ForestFlora.MOTH_LILY.block.get();
        herb(world, pos, x, top + 1, z, plant);
        return true;
    }

    static void pendant(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int bottom,
                        double shelter, double drift, double noise, long hash) {
        if (shelter <= 0 || !world.isEmptyBlock(pos.set(x, bottom - 1, z))) return;
        double wind = gust(world.getSeed(), x, z, drift);
        double vein = ForestFloor.noise(world.getSeed() ^ 0x54adL, .62 * x, z - .14 * x + 2 * wind, 4.3);
        double dew = shelter * (.56 + .45 * wind + .42 * vein - .24 * noise);
        if (dew < .65) return;
        put(world, pos, x, bottom, z, Blocks.MOSS_BLOCK);
        int tip = bottom;
        if (dew > .91) {
            int length = 1 + (int)(8 * fade(dew, .91, 1.64));
            for (int i = 0; i < length; i++) {
                if (!world.isEmptyBlock(pos.set(x, tip - 1, z))) return;
                put(world, pos, x, --tip, z, HorizonMaterials.SKY_ROOT.get());
            }
            if (length >= 3 && (hash & 31) == 0 && world.isEmptyBlock(pos.set(x, tip - 1, z))) {
                put(world, pos, x, tip, z, WorkshopTrees.CLOUDCROWN_WOOD.get());
                HorizonGroves.hangFruit(world, new BlockPos(x, tip - 1, z), RandomSource.create(hash));
                return;
            }
        }
        if ((hash & 3) == 0) herb(world, pos, x, tip - 1, z, Blocks.HANGING_ROOTS);
        else if (vein > .36 && (hash & 7) == 1 && world.isEmptyBlock(pos.set(x, tip - 1, z))) {
            var light = Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.UP, true);
            world.setBlock(pos, light, Block.UPDATE_CLIENTS);
        }
    }

    static void bank(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int cap, int base, long hash) {
        if (!world.getBlockState(pos.set(x, cap, z)).is(Blocks.MOSS_BLOCK)) return;
        if ((hash & 3) == 0) {
            Block plant = (hash & 4) == 0 ? WorkshopTrees.FAN_FERN.get() : ForestFlora.RAIN_CUP.block.get();
            herb(world, pos, x, cap + 1, z, plant);
        }
        if ((hash & 24) != 0) return;
        int length = 1 + (int)(hash >>> 6 & 3);
        for (int y = base - 1; y >= base - length; y--) {
            if (!world.isEmptyBlock(pos.set(x, y, z))) return;
            put(world, pos, x, y, z, HorizonMaterials.SKY_ROOT.get());
        }
    }

    private static void shrub(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int h, int z,
                              double cover, boolean damp) {
        var leaves = damp ? WorkshopTrees.CLOUDCROWN.leaves.get() : HorizonTrees.Species.WINDPLUM.leaves.get();
        var state = leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int height = 1 + (int)(2.7 * fade(cover, 1.03, 1.84));
        for (int y = h + 1; y <= h + height; y++) {
            if (!world.isEmptyBlock(pos.set(x, y, z))) break;
            world.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    private static void herb(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int y, int z, Block plant) {
        if (world.isEmptyBlock(pos.set(x, y, z)) && plant.defaultBlockState().canSurvive(world, pos)) {
            put(world, pos, x, y, z, plant);
        }
    }
}
