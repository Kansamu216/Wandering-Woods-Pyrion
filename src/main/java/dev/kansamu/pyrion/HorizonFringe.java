package dev.kansamu.pyrion;

import dev.kansamu.pyrion.RegionMap.Region;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.RegionMap.Region.*;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Longer tongues of rock and low cover around the small RegionTransition patches. */
final class HorizonFringe {
    private static final int SADDLE = 44;

    private HorizonFringe() {}

    static double depth(Region home, int x, int z) {
        double forest = Math.min(x - RegionMap.forestWest(z), RegionMap.forestSouth(x) - z);
        if (home == VEYRA) return forest;
        double sea = RegionMap.shore(x, z);
        if (home == LOSSA) return sea;
        double inland = Math.min(-forest, -sea);
        double heat = RegionMap.thermal(x, z);
        if (home == CANYON) return Math.min(inland, heat);
        return Math.min(Math.min(inland, -heat), .60 * Math.abs(z - RegionMap.snowline(x)));
    }

    static double width(Region home) {
        // ElanEcology leaves the first 52 blocks (96 along the snowline) open.
        return home == ELAN ? 68 : home == SOVA || home == CANYON ? SADDLE : 26;
    }

    static boolean divide(long seed, Region home, int x, int z) {
        if (home != SOVA && home != CANYON && home != LOSSA) return false;
        double heat = Math.abs(RegionMap.thermal(x, z));
        if (heat >= SADDLE) return false;
        double sea = RegionMap.shore(x, z);
        // Let the two coastal palettes interleave at the mouth of the pass.
        return sea < 26 && (sea < -26 || heat < 32 + 11 * ForestFloor.noise(seed ^ 0xc3b2L, x, z, 9));
    }

    static boolean near(int x, int z) {
        Region center = RegionMap.at(x, z);
        // All scaled fields change by less than 24 from centre to corner.
        return center != OUTER && depth(center, x, z) < width(center) + 24;
    }

    static boolean protectedSite(int x, int z) {
        return RegionMap.outer(x, z) < 24
                || Math.abs(x - Lossa.X) < 80 && Math.abs(z - Lossa.Z) < 162
                || x >= ElanRootway.X - 12 && x <= ElanTrail.WINDOW + 12 && Math.abs(z - ElanTrail.z(x)) <= 12
                || Math.hypot(.8 * (x + 574), z - 36) <= 31
                || z >= SovaIceway.START && z <= SovaIceway.END && Math.abs(x - SovaIceway.channel(z)) <= 22
                || CanyonSeam.near(x, z)
                // First actual pool at z=1640. The projected creek farther north
                // crosses the saddle high above the water and must not cut a gap.
                || z >= 1616 && RegionMap.thermal(x, z) > -SADDLE && ThermalCanyon.springs(x, z);
    }

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        if (!near(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ())) return;
        long seed = world.getSeed();
        for (int i = 0; i < 256; i++) {
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            if (protectedSite(x, z)) continue;
            Region home = RegionMap.at(x, z);
            double d = depth(home, x, z);
            if (d >= width(home)) continue;
            boolean saddle = divide(seed, home, x, z);
            long key = RootWalk.siteKey(seed ^ 0xb61afL, x, z);
            double density = 1 - fade(d, 9, width(home));
            double roll = (key >>> 12 & 1023) / 1024.0;
            if (!saddle && d >= 26 && roll >= .45 * density) continue;
            int h = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
            if (h < Lossa.SEA || h + 2 >= world.getMaxBuildHeight() || home == ELAN && h >= 128) continue;
            if (home == CANYON && h <= 75 && ThermalCanyon.springs(x, z)) continue;
            var floor = world.getBlockState(pos.set(x, h, z));
            if (floor.is(Blocks.SNOW)) floor = world.getBlockState(pos.set(x, --h, z));
            if (!nativeFloor(home, floor) || WoodlandClearance.reserved(world, pos)
                    || FigSite.protectedColumn(world, x, z)) continue;
            var cover = world.getBlockState(pos.set(x, h + 1, z));
            if (!cover.isAir() && cover != Blocks.SNOW.defaultBlockState()) continue;
            if (!world.isEmptyBlock(pos.set(x, h + 2, z))) continue;
            double wet = ForestFloor.noise(seed ^ 0x628d1L, x, z, 27) + .55 * (1 - fade(h, 64, 81));
            boolean face = RegionTransition.drop(world, x, h, z);
            Block surface = saddle || d < 26
                    ? surface(seed, x, z, h, home, d, floor.getBlock(), saddle, wet, face) : floor.getBlock();
            if (!floor.is(surface)) {
                if (!cover.isAir()) Horizons.put(world, pos, x, h + 1, z, Blocks.AIR);
                Horizons.put(world, pos, x, h, z, surface);
                if (face && surface != Blocks.SNOW_BLOCK) RegionTransition.veneer(world, pos, x, h, z, surface);
            } else if (!cover.isAir()) continue;
            if (face || surface == Blocks.SNOW_BLOCK) continue;
            double pocket = ForestFloor.noise(seed ^ 0x493aL, x, z, 7);
            boolean dry = surface == HorizonMaterials.RED_SHALE.get() || surface.defaultBlockState().is(BlockTags.TERRACOTTA);
            double growth = .085 + .24 * pocket + (dry ? -.10 : .085) * wet - .05 * fade(h, 93, 142);
            if (roll < density * Math.min(.45, growth)) {
                var plant = (dry ? HorizonMaterials.SUN_SPIKE.get() : flower(surface, key, wet)).defaultBlockState();
                if (plant.canSurvive(world, pos.set(x, h + 1, z))) world.setBlock(pos, plant, Block.UPDATE_CLIENTS);
            }
        }
    }

    static boolean nativeFloor(Region home, BlockState floor) {
        return switch (home) {
            case VEYRA -> floor.is(Blocks.GRASS_BLOCK) || floor.is(Blocks.PODZOL) || floor.is(Blocks.MOSS_BLOCK);
            case ELAN -> floor.is(Blocks.GRASS_BLOCK) || floor.is(Pyrion.WIND_TUFF.get());
            case LOSSA -> floor.is(Blocks.GRASS_BLOCK) || floor.is(Pyrion.SHELLSTONE.get());
            case SOVA -> floor.is(Blocks.SNOW_BLOCK) || floor.is(Pyrion.FROST_GNEISS.get());
            case CANYON -> floor.is(HorizonMaterials.RED_SHALE.get()) || floor.is(BlockTags.TERRACOTTA);
            default -> false;
        };
    }

    private static Block surface(long seed, int x, int z, int h, Region home, double d, Block original,
                                 boolean saddle, double wet, boolean face) {
        double patch = ForestFloor.noise(seed ^ 0x38e1L, x, z, 13);
        double grain = ForestFloor.noise(seed ^ 0x873aL, x, z, 4);
        double seam = ForestFloor.noise(seed ^ 0x916fL, x + 5 * patch, z + 3 * wet, 6) + .28 * grain;
        boolean fleck = seam > .66 + .45 * fade(d, 6, 26) - (face ? .09 : 0);
        double sea = RegionMap.shore(x, z);
        if (saddle) {
            // The same shoals cut across both sides of the pass. Avoid a third,
            // straight colour change where the two mountains meet the strand.
            double beach = sea + 14 * ForestFloor.noise(seed ^ 0x156aL, x, z, 15) + 5 * grain + 3 * wet;
            if (beach > 0) {
                if (fleck) return Pyrion.SHELL_LIMESTONE.get();
                return home == LOSSA ? original : Pyrion.SHELLSTONE.get();
            }
            return saddle(x, z, h, home, original, patch, grain, wet, face, fleck);
        }
        // The coast was excluded from the inland snow pass. Share one signed melt
        // line across the shelf, leaving the glacier, beach and submerged reef alone.
        if ((home == SOVA || home == LOSSA) && Math.abs(sea) < 26
                && RegionMap.thermal(x, z) < 0 && z > RegionMap.snowline(x)
                && sea < z - RegionMap.forestSouth(x)) {
            double cold = 15 * patch + 7 * grain + 6 * fade(h, 72, 108) - 4 - sea;
            if (fleck && cold < 0) return cold < -6 ? Pyrion.SHELL_LIMESTONE.get() : Pyrion.FROST_SCREE.get();
            if (home == SOVA && cold < 0) return cold < -8 ? Pyrion.SHELLSTONE.get() : Pyrion.FROST_GNEISS.get();
            if (home == LOSSA && cold > -5) return cold > 0 ? Blocks.SNOW_BLOCK : Pyrion.FROST_GNEISS.get();
            return original;
        }
        if (d >= 8 + 13 * Math.abs(patch) + 5 * grain) return original;
        Region guest = RegionMap.at(x + 23 * patch + 4 * grain,
                z + 23 * ForestFloor.noise(seed ^ 0x156aL, x, z, 15) - 4 * grain);
        if (guest == OUTER) return original;
        if (fleck) {
            return switch (guest) {
                case VEYRA -> wet > .05 && !face ? Pyrion.LEAF_MOULD.get() : Pyrion.LICHEN_TUFF.get();
                case ELAN -> Pyrion.LICHEN_TUFF.get();
                case SOVA -> Pyrion.FROST_SCREE.get();
                case CANYON -> Pyrion.CINDER_BRECCIA.get();
                case LOSSA -> Pyrion.SHELL_LIMESTONE.get();
                default -> original;
            };
        }
        if (guest == home) return original;
        return switch (guest) {
            case VEYRA -> Blocks.MOSS_BLOCK;
            case ELAN -> Pyrion.WIND_TUFF.get();
            case LOSSA -> Pyrion.SHELLSTONE.get();
            case SOVA -> Pyrion.FROST_GNEISS.get();
            case CANYON -> HorizonMaterials.RED_SHALE.get();
            default -> original;
        };
    }

    private static Block saddle(int x, int z, int h, Region home, Block original, double patch,
                                double grain, double wet, boolean face, boolean fleck) {
        double heat = RegionMap.thermal(x, z);
        double wind = 19 * patch + 9 * grain + 6 - 9 * fade(h, 80, 136) - 4 * wet + (face ? 3 : 0);
        double thaw = heat + wind * (1 - fade(Math.abs(heat), 19, SADDLE));
        // Exposed inland cliffs weather into wider, broken bands than sheltered snowfields.
        if (face && RegionMap.shore(x, z) < -26) {
            double erosion = (.41 + .13 * grain) * (1 - fade(Math.abs(heat), 14, SADDLE));
            thaw *= 1 - erosion;
        }
        // Keep the original crags and tilted strata outside the moving melt line.
        // Vary the width of each exposed rib independently of its centre.
        if (thaw < -7 + 3 * grain) return home == SOVA ? original : Blocks.SNOW_BLOCK;
        if (thaw > 6 + 2 * patch) return home == CANYON ? original : HorizonMaterials.RED_SHALE.get();
        if (fleck) return thaw < 0 ? Pyrion.FROST_SCREE.get() : Pyrion.CINDER_BRECCIA.get();
        if (thaw < -1 + 3 * patch) return Pyrion.FROST_GNEISS.get();
        if (thaw < 2 - 3 * grain) return Blocks.TUFF;
        return wet > .2 ? Blocks.LIGHT_GRAY_TERRACOTTA : Blocks.TERRACOTTA;
    }

    private static Block flower(Block surface, long key, double wet) {
        if (surface == Pyrion.WIND_TUFF.get()) return HorizonMaterials.CLOUD_BLOOM.get();
        if (surface == Pyrion.FROST_GNEISS.get()) return HorizonMaterials.RIME_BELL.get();
        if (surface == Pyrion.SHELLSTONE.get()) return HorizonMaterials.DUNE_REED.get();
        return wet > .18 || (key & 3) == 0 ? Blocks.FERN : Blocks.SHORT_GRASS;
    }
}
