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
        if (h < 56 || h >= 128) return;
        if (weight <= 0) {
            if (h >= 63 && x > -640 && Math.abs(z - 39) < 74) {
                foothill(world, pos, x, h, z, noise, hash);
            }
            return;
        }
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
        double spray = 0, shade = 0;
        for (var island : SkyIslands.near(x >> 4, z >> 4)) {
            // A soft rain shadow, wholly inside the island index. Keep open ground
            // between the damp toe of each island and its downwind neighbour.
            double u = (x - island.x()) / (double)island.width();
            double v = (z - island.z()) / (double)island.depth();
            shade = Math.max(shade, 1 - fade(Math.hypot(u - .14, v - .09 * u), .46, 1.02));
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
        double hollow = weight * shade * (1 - fade(h, 78, 105)) * (1 - fade(spray, .55, .94));
        double seep = hollow * (.45 + .35 * bank - .39 * wind + .21 * noise);
        double scour = weight * (.61 * noise + .53 * wind - .32 * bank + .32 * fade(h, 72, 103)) - wet * .48;
        if (scour > .26 || weight > .26 && noise > .06 && wet < .13 && bank < .18) {
            int rise = (int)(fade(scour, .59, 1.24) * (4 + 5 * fade(h, 70, 96)));
            stone(world, pos, x, z, h, rise, noise, wind);
            if (rise < 2 && wind < .18 && roll < .21 * weight) {
                herb(world, pos, x, h + rise + 1, z, HorizonMaterials.CLOUD_BLOOM.get());
            } else if (seep + .48 * wet > .34 && world.getBlockState(pos.set(x, h + rise, z)).is(Pyrion.WIND_TUFF.get())) {
                put(world, pos, x, h + rise, z, Pyrion.LICHEN_TUFF.get());
                if (seep > .6 && (hash & 3) != 0) herb(world, pos, x, h + rise + 1, z, Blocks.MOSS_CARPET);
            }
            if (rise <= 1 && spray < .2 && weight > .8) {
                tassels(world, pos, x, h + rise, z, noise, weight * (.64 + .36 * shade), true);
            }
            return;
        }
        if (weight + .25 * wind < .42) return;
        boolean damp = wet > .42 || seep > .46;
        Block soil = damp ? (wind > .16 ? Blocks.ROOTED_DIRT : Blocks.MOSS_BLOCK)
                : bank + .43 * wind > .03 ? Pyrion.GOLDEN_SOD.get() : Blocks.GRASS_BLOCK;
        if (!floor.is(soil)) put(world, pos, x, h, z, soil);
        double tuft = ForestFloor.noise(seed ^ 0xc74aL, x * .58, z - .14 * x + 2 * noise, 3.6);
        double cover = tuft + .44 * bank + .73 * wet - .38 * wind + .58 * seep;
        if (cover > 1.03 && h > 63 && spray < .94) {
            shrub(world, pos, x, h, z, cover, damp);
        } else if (roll < weight * .74 * fade(cover, -.58, .86)) {
            Block herb = Blocks.SHORT_GRASS;
            if (damp) {
                herb = h < 66 ? ForestFlora.RIVER_RUSH.block.get() : WorkshopTrees.FAN_FERN.get();
                if (tuft < -.18) herb = ForestFlora.RAIN_CUP.block.get();
                if (tuft > .41 && (hash & 7) == 0) herb = ForestFlora.MOTH_LILY.block.get();
                if (seep > .54 && tuft > .12 && (hash & 7) == 3) herb = ForestFlora.HONEY_CAP.block.get();
            } else if (tuft > .35 && (hash & 3) == 0) {
                herb = wind > 0 ? ForestFlora.CREAM_STAR.block.get() : HorizonMaterials.CLOUD_BLOOM.get();
            }
            herb(world, pos, x, h + 1, z, herb);
        } else if (spray < .2 && weight > .8) {
            tassels(world, pos, x, h, z, noise, weight * (.68 + .32 * shade), true);
        }
    }

    // Broad wind streaks break into smaller tufts where the slope changes.
    // Absolute coordinates keep the field continuous at chunk edges.
    static void tassels(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int h, int z,
                        double noise, double weight, boolean valley) {
        if (h <= 63 || weight <= 0 || !world.isEmptyBlock(pos.set(x, h + 1, z))) return;
        var floor = world.getBlockState(pos.set(x, h, z));
        boolean rock = floor.is(Pyrion.WIND_TUFF.get()) || floor.is(Pyrion.LICHEN_TUFF.get());
        boolean damp = floor.is(Blocks.MOSS_BLOCK) || floor.is(Blocks.ROOTED_DIRT);
        if (!rock && !damp && !floor.is(Pyrion.GOLDEN_SOD.get()) && !floor.is(Blocks.GRASS_BLOCK)) return;
        long seed = world.getSeed();
        double fold = ForestFloor.noise(seed ^ 0x437daL, x, z, 21);
        double across = z - .19 * x + 5 * fold + 1.7 * noise;
        double lane = ForestFloor.noise(seed ^ 0x4bd38L, .42 * x, across, 5.4);
        double tuft = ForestFloor.noise(seed ^ 0xc857L, .73 * x, across, 2.8);
        double patch = weight * (.52 + .62 * lane + .42 * tuft + .21 * fold - .15 * noise);
        long key = RootWalk.siteKey(seed ^ 0x4267L, x, z);
        if ((key & 3) == 0 || patch < .37 + .58 * ((key >>> 11) * 0x1.0p-53)) return;
        // Keep the harvest space below the ledge, the wing tips and low ceilings free.
        for (int dy = 2; dy <= 5; dy++) if (!world.isEmptyBlock(pos.set(x, h + dy, z))) return;
        if (!rock && patch > 1.01 && (damp || fold > .12)) {
            shrub(world, pos, x, h, z, Math.min(1.54, patch + .09), true);
        } else if (valley && !rock && (damp || fold < -.24) && tuft > -.16) {
            herb(world, pos, x, h + 1, z, (key & 7) == 0 ? ForestFlora.RAIN_CUP.block.get() : WorkshopTrees.FAN_FERN.get());
        } else if ((key & 15) < 14 && ForestFloor.noise(seed ^ 0x9c71L, .71 * x, z - .18 * x, 3.7) >= -.38) {
            herb(world, pos, x, h + 1, z, HorizonMaterials.WIND_TASSEL.get());
        }
    }

    // The first island needs room for its path and fall, not a bare rectangular apron.
    // Change only the open ground outside both footprints, before the island is built.
    private static void foothill(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int h, int z,
                                 double noise, long hash) {
        double edge = Math.min(640 + x, 74 - Math.abs(z - 39));
        double inset = RegionMap.forestWest(z) - x;
        double trail = Math.hypot(Math.max(0, ElanRootway.X - x), z - ElanTrail.z(Math.max(x, ElanRootway.X)));
        double spray = Math.hypot(.8 * (x + 574), z - 36);
        double weight = fade(edge, 0, 16) * fade(inset, 12, 41) * fade(trail, 10, 24) * fade(spray, 22, 40);
        if (weight <= 0 || !world.isEmptyBlock(pos.set(x, h + 1, z))) return;
        var floor = world.getBlockState(pos.set(x, h, z));
        if (!floor.is(Blocks.GRASS_BLOCK) && !floor.is(Pyrion.WIND_TUFF.get()) && !floor.is(Blocks.STONE)) return;
        double drift = ForestFloor.noise(world.getSeed() ^ 0x1247eL, x, z, 19);
        double lane = gust(world.getSeed(), x, z, drift);
        double cover = weight * (.72 + .59 * lane - .32 * noise + .36 * drift);
        double roll = (hash >>> 11) * 0x1.0p-53;
        if (cover < .32 + .13 * roll) {
            if (floor.is(Pyrion.WIND_TUFF.get()) && cover > .18) put(world, pos, x, h, z, Pyrion.LICHEN_TUFF.get());
            return;
        }
        put(world, pos, x, h, z, lane + .4 * noise > .16 ? Pyrion.GOLDEN_SOD.get() : Blocks.GRASS_BLOCK);
        if (cover > 1.1) shrub(world, pos, x, h, z, cover, drift > .14);
        else if (roll < .63 * cover) herb(world, pos, x, h + 1, z,
                (hash & 7) == 0 ? ForestFlora.CREAM_STAR.block.get() : Blocks.SHORT_GRASS);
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
                            double drift, double noise, double u, double v, double weight, double fallDistance, long hash) {
        double wind = gust(world.getSeed(), x, z, drift);
        double lee = fade(u, -.36, .48) * (1 - fade(Math.abs(v), .43, .88));
        double thicket = weight * (wind + .63 * lee - .26 * noise + .35 * drift);
        if (thicket > 1.03) {
            shrub(world, pos, x, top, z, thicket, false);
            return true;
        }
        // Broad damp seams follow the wind across island shoulders. Place them after
        // flax but before the flower roll so the moss reads as a continuous hollow.
        if (weight > .35 && fallDistance > 14) {
            double fold = ForestFloor.noise(world.getSeed() ^ 0x5ef45L, .43 * x, z - .17 * x + 6 * drift, 12);
            double wet = weight * fade(fallDistance, 14, 23)
                    * (fold - .28 * drift - .19 * noise + .16 * lee - .13 * wind);
            if (wet > .23) {
                put(world, pos, x, top, z, wet > .55 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
                if ((hash & 7) < 3) herb(world, pos, x, top + 1, z,
                        wet > .58 && (hash & 8) == 0 ? Blocks.FERN : Blocks.SHORT_GRASS);
                return true;
            }
        }
        double roll = (hash >>> 11) * 0x1.0p-53;
        // The flax roll has already won its sites. Small folds across the long
        // wind streaks collect blue flowers, with darker shrubs in their hollows.
        double flowers = weight * .72 * fade(Math.abs(wind) + .25 * lee, .29, .98);
        if (roll >= flowers && weight > .35 && lee > .16 && wind < .32) {
            double pocket = ForestFloor.noise(world.getSeed() ^ 0x1f395L, x * .72, z + 3 * drift, 5.6);
            double meadow = weight * (.62 * lee + .56 * pocket - .31 * wind - .19 * noise);
            if (meadow > .96) {
                shrub(world, pos, x, top, z, 1.1 + 2.2 * (meadow - .96), true);
                return true;
            }
            if (roll < .78 * fade(meadow, .43, .89)) {
                Block flower = (hash & 3) == 0 ? ForestFlora.CREAM_STAR.block.get() : ForestFlora.BLUE_QUILL.block.get();
                herb(world, pos, x, top + 1, z, flower);
                return true;
            }
        }
        if (roll >= flowers) {
            // Preserve the existing flower and flax substrate. Turf fills the hollows between clumps.
            double swale = weight * (-.66 * drift - .37 * noise + .22 * lee - .47 * wind);
            if (swale <= .38) return false;
            put(world, pos, x, top, z, swale > .68 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
            if (swale > .83) shrub(world, pos, x, top, z, .35 + swale, true);
            else if ((hash & 7) < 4) herb(world, pos, x, top + 1, z,
                    (hash & 15) == 0 ? Blocks.FERN : Blocks.SHORT_GRASS);
            return true;
        }
        Block plant = wind < 0 ? ForestFlora.SUN_FAN.block.get() : HorizonMaterials.CLOUD_BLOOM.get();
        if (thicket > .77 && (hash & 7) == 0) plant = ForestFlora.MOTH_LILY.block.get();
        herb(world, pos, x, top + 1, z, plant);
        return true;
    }

    static void fringe(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int bottom,
                       double stain, long hash) {
        // Only the attached lower face of bare rock. Never displace a root or its fruit.
        if (!world.getBlockState(pos.set(x, bottom, z)).is(Pyrion.LICHEN_TUFF.get())) return;
        int drop = (int)(7 * fade(stain, .62, 1.16));
        int tip = bottom;
        while (tip > bottom - drop && world.isEmptyBlock(pos.set(x, tip - 1, z))) {
            put(world, pos, x, --tip, z, HorizonMaterials.SKY_ROOT.get());
        }
        if ((hash & 3) == 0) herb(world, pos, x, tip - 1, z, Blocks.HANGING_ROOTS);
        else if ((hash & 7) == 1 && world.isEmptyBlock(pos.set(x, tip - 1, z))) {
            var light = Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.UP, true);
            if (light.canSurvive(world, pos)) world.setBlock(pos, light, Block.UPDATE_CLIENTS);
        }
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
