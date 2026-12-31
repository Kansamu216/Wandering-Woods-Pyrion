package dev.kansamu.pyrion;

import dev.kansamu.pyrion.RegionMap.Region;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Borrow the neighbouring surface in small patches after the regional columns have settled. */
final class RegionTransition {
    private RegionTransition() {}

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        if (!nearBoundary(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ())) return;
        long seed = world.getSeed();
        for (int i = 0; i < 256; i++) {
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            if (HorizonFringe.protectedSite(x, z)) continue;
            Region home = RegionMap.at(x, z);
            long key = RootWalk.siteKey(seed ^ 0xb45d7L, x, z);
            // The forest pass stops at chunk interior 24. The steepest edge can move
            // by <17 from centre to corner. Feather out within the remaining seven.
            if (home == Region.VEYRA && RegionMap.interior(x, z) > 3 + (key & 7) * .5) continue;

            // Only the palette lookup moves. Two independent fields bend the edge;
            // a little scree breaks up each lobe. Terrain reads stay within this chunk.
            double dx = 13 * ForestFloor.noise(seed ^ 0x5183L, x, z, 7) + ((key >>> 3 & 31) - 15.5) * .18;
            double dz = 13 * ForestFloor.noise(seed ^ 0xd92aL, x, z, 7) + ((key >>> 8 & 31) - 15.5) * .18;
            Region guest = RegionMap.at(x + dx, z + dz);
            if (guest == Region.OUTER) continue;
            double west = RegionMap.forestWest(z) - x;
            double snow = z - RegionMap.snowline(x);
            // The snow belt turns twice, from the forest wall onto the high pass
            // and then down the thermal divide. Keep the estuary on its own palette.
            double depth = Double.NEGATIVE_INFINITY;
            if (home != Region.LOSSA && guest != Region.LOSSA) {
                // Only the west wall meets snow from inside Veyra. Its south edge opens onto the sea.
                double forest = home == Region.VEYRA ? west : Math.max(west, z - RegionMap.forestSouth(x));
                depth = Math.min(forest, Math.min(.60 * snow, -RegionMap.thermal(x, z)));
            }
            boolean meadow = (home == Region.ELAN || home == Region.VEYRA)
                    && snow < -24 && west < 22 && west > -7;
            if (home == guest && Math.abs(depth) >= 22 && !meadow) continue;
            blend(world, pos, x, z, home, guest, key, depth, meadow ? 1 - fade(west, 1, 22) : 0);
        }
    }

    private static boolean nearBoundary(int x, int z) {
        // Centre to furthest lookup <= 8 + 16 per axis. Round up the maximum
        // change of each signed field over that box, respecting RegionMap.at's priority.
        double forest = Math.min(x - RegionMap.forestWest(z), RegionMap.forestSouth(x) - z);
        if (forest >= -52) return forest <= 24;
        double sea = RegionMap.shore(x, z);
        if (sea >= -54) return sea <= 54;
        double thermal = RegionMap.thermal(x, z);
        if (thermal >= -64) return thermal <= 64;
        return Math.abs(z - RegionMap.snowline(x)) <= 96;
    }

    private static void blend(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z,
                              Region home, Region guest, long key, double depth, double meadow) {
        int h = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        if (h < Lossa.SEA - 4 || h + 2 >= world.getMaxBuildHeight()) return;
        // A single late pass grades the entire thermal saddle, including the dry
        // end of the estuary. Keep the submerged erratics in this pass.
        if (h >= Lossa.SEA && HorizonFringe.divide(world.getSeed(), home, x, z)) return;
        if (home == Region.CANYON && h <= 75 && ThermalCanyon.springs(x, z)) return;
        if (home == Region.ELAN && h >= 128) return;
        var ground = world.getBlockState(pos.set(x, h, z));
        if (ground.is(Blocks.SNOW)) ground = world.getBlockState(pos.set(x, --h, z));
        // Leave ice, resource nodes, pool rims, island sod, trails and structures alone.
        boolean natural = HorizonFringe.nativeFloor(home, ground) || home == Region.LOSSA && ground.is(Blocks.SAND);
        if (!natural || WoodlandClearance.reserved(world, pos) || FigSite.protectedColumn(world, x, z)) return;
        var cover = world.getBlockState(pos.set(x, h + 1, z));
        boolean shoal = cover.is(Blocks.WATER) && home == Region.LOSSA;
        if (!cover.isAir() && cover != Blocks.SNOW.defaultBlockState() && !shoal) return;

        // Coarse wet hollows connect reed beds. Wind-scoured shoulders retain bare
        // rock, with an occasional exposed second band instead of a raised barrier.
        long seed = world.getSeed();
        double wet = ForestFloor.noise(seed ^ 0x628d1L, x, z, 27) + .55 * (1 - fade(h, 64, 81));
        double ridge = fade(h, 87, 128);
        boolean face = !shoal && drop(world, x, h, z);
        if (Math.abs(depth) < 22 && h >= Lossa.SEA) {
            boolean snow = keepsSnow(seed, x, z, h, depth, face, guest);
            if (home == Region.SOVA) {
                if (snow && ground.is(Blocks.SNOW_BLOCK)) return;
                // Remove the single dusting left by glacier() as well as the white
                // substrate. Otherwise the exposed rock is invisible from above.
                if (cover.is(Blocks.SNOW)) {
                    if (cover != Blocks.SNOW.defaultBlockState()) return;
                    Horizons.put(world, pos, x, h + 1, z, Blocks.AIR);
                }
                if (guest == home) {
                    if (ground.is(Blocks.SNOW_BLOCK)) Horizons.put(world, pos, x, h, z, Pyrion.FROST_GNEISS.get());
                    return;
                }
            } else if (snow) {
                // Full snow replaces the top solid cell. No meltable layer, powder
                // trap or added step on the warm side of the pass.
                Horizons.put(world, pos, x, h, z, Blocks.SNOW_BLOCK);
                return;
            }
        }
        if (home == guest) {
            if (meadow > 0 && !face && cover.isAir()) {
                fringe(world, pos.set(x, h + 1, z), ground.is(Pyrion.WIND_TUFF.get()), meadow, wet, key);
            }
            return;
        }
        Block surface = switch (guest) {
            case VEYRA -> shoal ? Blocks.CLAY : face && wet < .1 ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSS_BLOCK;
            case ELAN -> Pyrion.WIND_TUFF.get();
            case SOVA -> Pyrion.FROST_GNEISS.get();
            case CANYON -> HorizonMaterials.RED_SHALE.get();
            case LOSSA -> face && wet < .1 ? Pyrion.TIDE_STONE.get() : Pyrion.SHELLSTONE.get();
            default -> throw new IllegalArgumentException("Outside woodland");
        };
        Horizons.put(world, pos, x, h, z, surface);
        if (face) {
            veneer(world, pos, x, h, z, surface);
            return;
        }
        if (!cover.isAir()) return;
        double patch = ForestFloor.noise(seed ^ 0xc930fL, x, z, 5);
        double habitat = switch (guest) {
            case CANYON -> -.48 * wet;
            case SOVA -> .32 * ridge;
            case ELAN -> .18 * ridge;
            default -> .55 * wet - .44 * ridge;
        };
        double growth = patch + habitat + .18 * wet - .33 * ridge;
        if (growth <= .06 + (key >>> 13 & 255) / 220.0) return;
        Block plant = switch (guest) {
            case VEYRA -> growth > .8 && (key & 1) == 0 ? Blocks.LARGE_FERN : Blocks.FERN;
            case ELAN -> HorizonMaterials.CLOUD_BLOOM.get();
            case SOVA -> HorizonMaterials.RIME_BELL.get();
            case CANYON -> HorizonMaterials.SUN_SPIKE.get();
            case LOSSA -> HorizonMaterials.DUNE_REED.get();
            default -> throw new IllegalArgumentException("Outside woodland");
        };
        var state = plant.defaultBlockState();
        if (plant == Blocks.LARGE_FERN && !world.isEmptyBlock(pos.set(x, h + 2, z))) return;
        if (!state.canSurvive(world, pos.set(x, h + 1, z))) return;
        if (world.setBlock(pos, state, Block.UPDATE_CLIENTS) && plant == Blocks.LARGE_FERN) {
            world.setBlock(pos.set(x, h + 2, z), state.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER),
                    Block.UPDATE_CLIENTS);
        }
    }

    private static boolean keepsSnow(long seed, int x, int z, int h, double depth, boolean face, Region guest) {
        double drifts = .62 * ForestFloor.noise(seed ^ 0x38e1L, x, z, 10)
                + .63 * ForestFloor.noise(seed ^ 0xf296L, x, z, 3.4);
        double shelter = .14 * fade(h, 78, 125) + (guest == Region.SOVA ? .05 : -.05) - (face ? .12 : 0);
        return drifts * (1 - fade(Math.abs(depth), 9, 22)) + .047 * depth + shelter > .075;
    }

    private static void fringe(WorldGenLevel world, BlockPos pos, boolean tuff, double meadow, double wet, long key) {
        double group = ForestFloor.noise(world.getSeed() ^ 0xa77dL, pos.getX(), pos.getZ(), 6);
        if ((key >>> 21 & 1023) / 1024.0 >= meadow * (.16 + .32 * group + .18 * wet)) return;
        Block plant = tuff ? HorizonMaterials.CLOUD_BLOOM.get() : wet > .15 ? Blocks.FERN : Blocks.SHORT_GRASS;
        var state = plant.defaultBlockState();
        if (state.canSurvive(world, pos)) world.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    static void veneer(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int h, int z, Block surface) {
        var below = world.getBlockState(pos.set(x, h - 1, z));
        if (below.is(Blocks.DIRT) || below.is(Pyrion.FROST_GNEISS.get())
                || below.is(HorizonMaterials.RED_SHALE.get()) || below.is(BlockTags.TERRACOTTA)
                || below.is(Pyrion.SHELLSTONE.get())) {
            boolean shaleOnGneiss = surface == HorizonMaterials.RED_SHALE.get() && below.is(Pyrion.FROST_GNEISS.get());
            boolean gneissOnShale = surface == Pyrion.FROST_GNEISS.get()
                    && (below.is(HorizonMaterials.RED_SHALE.get()) || below.is(BlockTags.TERRACOTTA));
            if (shaleOnGneiss || gneissOnShale) {
                surface = thawFace(world.getSeed(), x, h, z, surface);
            }
            Horizons.put(world, pos, x, h - 1, z, surface);
        }
    }

    // Break up doubled caps on steep inland ledges without changing the walking surface.
    private static Block thawFace(long seed, int x, int h, int z, Block cap) {
        Region home = RegionMap.at(x, z);
        if ((home != Region.SOVA && home != Region.CANYON) || RegionMap.shore(x, z) >= -26
                || !HorizonFringe.divide(seed, home, x, z)) return cap;
        // Follow the rock bands across adjacent columns, letting the cap run through in places.
        double rib = ForestFloor.noise(seed ^ 0x716dL, x, z, 7)
                + .35 * ForestFloor.noise(seed ^ 0x873aL, x + .5 * h, z, 3);
        if (rib < -.12) return cap;
        if (rib < .45) return Blocks.TUFF;
        return home == Region.SOVA ? Pyrion.FROST_SCREE.get() : Pyrion.CINDER_BRECCIA.get();
    }

    static boolean drop(WorldGenLevel world, int x, int h, int z) {
        // A visible two-block ledge. Never request a neighbouring chunk at its edge.
        var floor = Heightmap.Types.OCEAN_FLOOR;
        return (x & 15) > 0 && world.getHeight(floor, x - 1, z) < h
                || (x & 15) < 15 && world.getHeight(floor, x + 1, z) < h
                || (z & 15) > 0 && world.getHeight(floor, x, z - 1) < h
                || (z & 15) < 15 && world.getHeight(floor, x, z + 1) < h;
    }
}
