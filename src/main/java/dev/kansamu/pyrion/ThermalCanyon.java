package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.Horizons.put;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** The creek runs under a petrified crown whose limbs disappear into the walls of the gorge. */
final class ThermalCanyon {
    private ThermalCanyon() {}

    private static final int ARCH_X = -800, ARCH_Z = 2250;

    static double creek(int z) {
        double t = z - ARCH_Z;
        return ARCH_X + 49 * Math.sin(t / 68) - 19 * Math.sin(t / 27)
                + 5 * Math.sin(t / 12) + 33 * Math.sin(t / 183);
    }

    static boolean springs(int x, int z) {
        return Math.abs(x - creek(z)) < 51 + 8 * Math.sin(z / 31.0) + 6 * Math.cos(z / 19.0);
    }

    static double relief(int x, int z, double natural, double rain, double detail) {
        double river = creek(z);
        double distance = Math.abs(x - river);
        double rib = ForestFloor.noise(0x28c19L, x, z, 17);
        double bank = distance - 8 - 2.3 * Math.cos(z / 24.0) - 2 * rib;
        // The entire channel is cut below the dimension's waterline, even at its tightest bends.
        double bed = Mth.lerp(fade(bank, -4, 3), 59 + .6 * detail, 64 + .7 * detail);
        if (bank <= 0) return bed;

        double fold = ForestFloor.noise(0xb942L, x + 15 * rain, z, 74);
        double ledge = ForestFloor.noise(0x58ceL, x + 9 * fold, z + 6 * detail, 34);
        double wash = Math.abs(fold + .24 * ledge + .15 * rain);
        double mesa = fade(wash, .09, .36);
        double tower = fade(ledge + .35 * rib, .43, .89);
        double highland = 14 + 8 * rain + 5 * detail + 6 * rib + .13 * (natural - 90)
                + mesa * (22 + 15 * fold + 10 * ledge) + 28 * tower;
        // Thin, tilted benches below the caprock, with dry side ravines cut across the plateau.
        double toe = 14 + 8 * ledge + 4 * rib;
        double rise = fade(bank, toe, toe + 21 + 6 * fold) * Math.max(5, highland);
        double steps = rise - 1.2 * Math.sin(rise * .74);
        double ground = bed + fade(bank, 0, 24) * (7 + 4 * rib + 3 * detail) + steps;

        double original = ground;
        ground = CanyonValleys.relief(x, z, river, ground, rib, ledge, detail);

        if (distance < 60 && ground != original) {
            double preserve = 0;
            for (var pool : POOLS) {
                if (pool.near(x, z, 12)) preserve = Math.max(preserve, fade(pool.margin(x, z), -10, -5));
            }
            ground = Mth.lerp(preserve, ground, original);
        }

        // The buried ends of the arch need shoulders on both banks, including in deep washes.
        double anchor = (1 - fade(Math.abs(z - ARCH_Z), 10, 38)) * (1 - fade(distance, 55, 88));
        double buttress = bed + 7 * fade(bank, 0, 23) + (31 + 6 * rib) * fade(distance, 26, 45);
        ground = Mth.lerp(anchor, ground, buttress);
        if (distance < 60) {
            for (var pool : POOLS) {
                if (!pool.near(x, z, 10)) continue;
                double footing = fade(pool.margin(x, z), -9, -1) * fade(bank, 0, 6);
                ground = Mth.lerp(footing, ground, pool.level - 1.5);
            }
        }
        return ground;
    }

    // Overlapping lips share a wall. The highest pool owns the column wherever two edges meet.
    private static final Pool[] POOLS = {
            new Pool(-810, 1640, 66, 9, 7), new Pool(-799, 1644, 68, 7, 6),
            new Pool(-891, 1770, 65, 10, 7), new Pool(-898, 1776, 69, 6, 8),
            new Pool(-752, 1883, 66, 9, 11), new Pool(-742, 1887, 68, 6, 8),
            new Pool(-823, 1952, 65, 7, 7),
            new Pool(-786, 2011, 66, 9, 8), new Pool(-777, 2006, 69, 8, 6),
            new Pool(-901, 2120, 65, 9, 12), new Pool(-912, 2126, 68, 7, 7),
            new Pool(-794, 2221, 65, 8, 7), new Pool(-786, 2217, 68, 6, 6),
            new Pool(-802, 2288, 65, 8, 8), new Pool(-811, 2284, 68, 8, 9),
            new Pool(-821, 2281, 71, 8, 7), new Pool(-819, 2291, 70, 7, 6),
            new Pool(-699, 2373, 66, 7, 9),
            new Pool(-771, 2498, 66, 8, 10), new Pool(-763, 2507, 69, 7, 7),
            new Pool(-817, 2552, 67, 8, 9),
            new Pool(-845, 2616, 65, 7, 10), new Pool(-855, 2610, 69, 7, 8),
            new Pool(-711, 2724, 65, 7, 11), new Pool(-701, 2722, 68, 7, 6)
    };

    private record Pool(int x, int z, int level, int rx, int rz) {
        boolean near(int px, int pz, int pad) {
            return Math.abs(px - x) <= rx + pad && Math.abs(pz - z) <= rz + pad;
        }

        double margin(int px, int pz) {
            double u = (px - x) / (double) rx, v = (pz - z) / (double) rz;
            return (1 - Math.sqrt(u * u + v * v)) * Math.min(rx, rz);
        }

        void place(WorldGenLevel world, BlockPos.MutableBlockPos pos, int px, int pz, int h, double edge, long hash) {
            int ventZ = z + ((x & 1) == 0 ? 2 - rz : rz - 2);
            boolean vent = level >= 68 && pz == ventZ && Math.abs(px - x) <= 1;
            int depth = vent || edge < 1.8 ? 0 : edge < 4 ? 1 : 2;
            // Mineral ridges break into low saddles facing the creek. Keep vents and their ore exposed.
            double crust = ForestFloor.noise(world.getSeed() ^ 0xa71dL, px, pz, 4);
            boolean uphill = (px - x) * (x - creek(z)) > 0;
            boolean ridge = !vent && edge < 1.65 && uphill && (crust > -.18 || Math.abs(pz - z) <= 1);
            int floor = level - depth;
            for (int y = Math.min(h - 1, floor - 2); y <= floor; y++) {
                // A thin white cap over darker, water-stained layers on the exposed pool walls.
                var layer = HorizonMaterials.SINTER.get();
                if (y <= level - 2 && depth == 0 && !vent) {
                    layer = y <= level - 3 ? Pyrion.CREEKSTONE.get() : Blocks.LIGHT_GRAY_TERRACOTTA;
                }
                put(world, pos, px, y, pz, layer);
            }
            for (int y = floor + 1; y <= level; y++) put(world, pos, px, y, pz, Blocks.WATER);
            for (int y = level + 1; y <= h; y++) put(world, pos, px, y, pz, Blocks.AIR);
            if (depth > 0) {
                if (depth == 1 && crust < -.12) put(world, pos, px, floor, pz, Blocks.CLAY);
                return;
            }
            if (ridge) {
                put(world, pos, px, level + 1, pz, HorizonMaterials.SINTER.get());
                return;
            }
            if (vent && px == x) {
                put(world, pos, px, level, pz, HorizonMaterials.STEAM_VENT.get());
            } else if (vent || (crust > .28 && (hash & 7) == 0)) {
                put(world, pos, px, level, pz, HorizonMaterials.SULFUR_CRUST.get());
            }
        }
    }

    static void column(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h, double noise, long hash) {
        double river = creek(z);
        double distance = Math.abs(x - river);
        if (CanyonSeam.place(world, pos, x, z, h, noise)) return;
        boolean kiln = (x >> 4) == (-824 >> 4) && (z >> 4) == (1976 >> 4);
        double apron = 0;
        if (distance < 50) {
            Pool basin = null;
            double inset = 0;
            for (var pool : POOLS) {
                if (!pool.near(x, z, 7) || (basin != null && pool.level <= basin.level)) continue;
                double edge = pool.margin(x, z) + .85 * noise;
                if (edge < 0) {
                    double wet = fade(edge, -6, 0) * (1 - fade(Math.abs(h - pool.level), 2, 6));
                    apron = Math.max(apron, wet);
                    continue;
                }
                basin = pool;
                inset = edge;
            }
            if (basin != null) {
                basin.place(world, pos, x, z, h, inset, hash);
                return;
            }
        }

        boolean inland = distance > 24 && apron == 0 && CanyonValleys.interior(x, z, distance) >= 1;
        var cut = inland ? CanyonValleys.section(x, z, river) : null;
        if (h < 63 && distance > 30 && (cut == null || cut.edge() > 0)) return;
        int warp = Mth.floor(2.8 * Math.sin(x / 43.0 + z / 67.0) + 1.8 * Math.cos(z / 23.0) + noise);
        for (int y = h - 3; y <= h; y++) {
            put(world, pos, x, y, z, rock(y + warp, noise));
        }
        if (inland) {
            // Continue the tilted bands into steep faces, leaving cave air and ore intact.
            if (h >= 110 || cut != null && cut.edge() > 0) {
                for (int y = h - 4; y >= h - 9; y--) {
                    if (!world.getBlockState(pos.set(x, y, z)).is(Blocks.STONE)) break;
                    put(world, pos, x, y, z, rock(y + warp, noise));
                }
            }
            if (CanyonEcology.surface(world, pos, x, z, h, cut, noise, hash)) return;
        }
        if (!kiln && distance < 42 && h >= 63 && h <= 75) {
            double stain = ForestFloor.noise(world.getSeed() ^ 0x479fL, x, z, 18);
            double damp = 66 + 3 * stain + noise - .14 * Math.max(0, distance - 16);
            for (int y = h - 3; y <= h; y++) {
                if (y > damp + 1) continue;
                var stone = y < damp - 2 ? Pyrion.CREEKSTONE.get() : Blocks.LIGHT_GRAY_TERRACOTTA;
                if (y > damp) stone = Blocks.TERRACOTTA;
                put(world, pos, x, y, z, stone);
            }
        }
        double seep = apron + .45 * noise;
        if (!kiln && h >= 63 && seep > .46) {
            put(world, pos, x, h - 1, z, HorizonMaterials.SINTER.get());
            var cap = seep > .77 ? HorizonMaterials.SINTER.get() : Blocks.LIGHT_GRAY_TERRACOTTA;
            put(world, pos, x, h, z, cap);
            if (seep > 1.12 && (hash & 7) == 0) {
                put(world, pos, x, h, z, HorizonMaterials.SULFUR_CRUST.get());
            }
        } else if (h < 63) {
            put(world, pos, x, h, z, noise > .2 ? HorizonMaterials.SINTER.get() : Pyrion.CREEKSTONE.get());
        } else if (distance < 34 && h <= 65 + 3 * noise) {
            if (noise > -.24) put(world, pos, x, h, z, HorizonMaterials.SINTER.get());
            if (noise > .18 && (hash & 511) == 0) put(world, pos, x, h, z, HorizonMaterials.STEAM_VENT.get());
            else if (noise > .38 && (hash & 15) == 0) put(world, pos, x, h, z, HorizonMaterials.SULFUR_CRUST.get());
        } else if (kiln ? noise > .05 && (hash & 15) == 0 : shoulder(world.getSeed(), x, z, h, distance, noise, hash)) {
            var spike = HorizonMaterials.SUN_SPIKE.get().defaultBlockState();
            if (world.isEmptyBlock(pos.set(x, h + 1, z)) && spike.canSurvive(world, pos)) {
                world.setBlock(pos, spike, Block.UPDATE_CLIENTS);
            }
        }

        if (Math.abs(z - 2373) <= 40 && h >= 64 && h <= 87) {
            CanyonSeam.bank(world, pos, x, z, h, noise, hash);
        }
        int dx = x - ARCH_X, dz = z - ARCH_Z;
        if (Math.abs(dx) <= 60 && Math.abs(dz) <= 32) {
            fossil(world, pos, x, z, dx, dz, noise);
            // One collapsed firebrick corner on the east bank, opposite the large terraces.
            if ((dz == 26 && dx >= 27 && dx <= 29) || (dx == 27 && dz == 27)) {
                put(world, pos, x, h + 1, z, Blocks.CRACKED_NETHER_BRICKS);
                if (dx == 27 && dz == 26) put(world, pos, x, h + 2, z, Blocks.RED_NETHER_BRICK_SLAB);
            } else if ((dz == 26 && dx == 32) || (dz == 28 && dx == 28)) {
                put(world, pos, x, h + 1, z, Blocks.NETHER_BRICK_SLAB);
            }
        }
    }

    private static boolean shoulder(long seed, int x, int z, int h, double distance, double noise, long hash) {
        if (h >= 116 || distance <= 12) return false;
        double sun = fade(distance, 12, 36) * (1 - fade(h, 86, 116));
        double patch = ForestFloor.noise(seed ^ 0x23941L, x, z, 43);
        double cover = fade(.6 * patch + noise, .06, .82);
        return (hash & 255) < 48 * sun * cover;
    }

    private static Block rock(int layer, double noise) {
        return switch (Math.floorMod(layer, 39)) {
            case 0, 1 -> noise > -.32 ? Blocks.TERRACOTTA : Blocks.YELLOW_TERRACOTTA;
            case 2, 12, 13, 14, 30 -> Blocks.ORANGE_TERRACOTTA;
            case 7, 8, 21, 22, 23, 32, 33 -> Blocks.RED_TERRACOTTA;
            case 17, 18 -> noise < -.05 ? Blocks.BASALT : Blocks.BROWN_TERRACOTTA;
            case 26 -> noise > .26 ? HorizonMaterials.SINTER.get() : Blocks.TERRACOTTA;
            default -> HorizonMaterials.RED_SHALE.get();
        };
    }

    private static void fossil(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z,
                               int dx, int dz, double noise) {
        // A thickening trunk curves down into the rock. The outer shell has weathered through
        // in places, exposing the original longitudinal grain just below the red strata.
        double bend = .006 * dx * dx;
        double center = 92 - bend - .08 * bend * bend + .8 * Math.sin(dx / 7.0);
        double across = dz - 1.7 * Math.sin(dx / 10.0) - .06 * dx;
        double radius = 4.6 + .35 * bend + .6 * noise;
        if (Math.abs(dx) <= 45 && Math.abs(across) <= radius) {
            section(world, pos, x, z, center, across, radius, Direction.Axis.X, noise, false);
        }

        // Two forks turn into the opposing walls. The shorter southern spur broke off in midair.
        if (dz >= -26 && dz <= 0) {
            double t = -dz / 26.0;
            section(world, pos, x, z, 87 - 11 * t, (dx + 24 + 30 * t) * .73,
                    4.8 - 1.4 * t, Direction.Axis.Z, noise, false);
        } else if (dz > 0 && dz <= 27) {
            double t = dz / 27.0;
            section(world, pos, x, z, 89 - 14 * t, (dx - 20 - 35 * t) * .68,
                    4.4 - t, Direction.Axis.Z, noise, false);
        }
        if (dz >= -2 && dz <= 12) {
            section(world, pos, x, z, 90 + .08 * dz, dx + 16 + .47 * dz,
                    5.4 - .07 * dz, Direction.Axis.Z, noise, dz >= 11);
        }
    }

    private static void section(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z,
                                double center, double across, double radius, Direction.Axis axis, double noise, boolean cut) {
        if (Math.abs(across) > radius) return;
        double half = Math.sqrt(radius * radius - across * across);
        var grain = HorizonMaterials.STONEWOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
        // Continue through the rock so excavating either abutment reveals a continuous limb.
        for (int y = Mth.ceil(center - half); y <= center + half; y++) {
            double radial = Math.sqrt(across * across + (y - center) * (y - center));
            var state = grain;
            if (cut) {
                // Several blocks form one ring on the snapped face, surrounding the finer end grain.
                double ring = radial + .27 * noise;
                if (ring > 3.85) state = HorizonMaterials.RED_SHALE.get().defaultBlockState();
                else if (ring > 3.1 || (ring > 1.35 && ring < 2)) state = Blocks.ORANGE_TERRACOTTA.defaultBlockState();
            } else if (radial > radius - .95 + noise) {
                state = HorizonMaterials.RED_SHALE.get().defaultBlockState();
            }
            pos.set(x, y, z);
            // A fork's weathered rind stops where it meets the heartwood of an older limb.
            if (!world.getBlockState(pos).is(HorizonMaterials.STONEWOOD.get())) {
                world.setBlock(pos, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    // Keep the whole lip, including the noise displacement and a dry buffer, in the pool pass.
    static double bankMoisture(int x, int z, int h) {
        double wet = 0;
        for (Pool pool : POOLS) {
            if (!pool.near(x, z, 16)) continue;
            double gap = -pool.margin(x, z);
            if (gap < 2) return -1;
            wet = Math.max(wet, (1 - fade(gap, 3, 11)) * (1 - fade(Math.abs(h - pool.level), 1, 6)));
        }
        return wet;
    }

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        trees(world, chunk, pos);
        CanyonWeathering.decorate(world, chunk, pos);
    }

    private static void trees(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        CanyonEcology.grove(world, chunk, pos);
        long seed = world.getSeed() ^ 0x23941L;
        double patch = ForestFloor.noise(seed, cx, cz, 43);
        if (patch < .48) return;
        int attempts = patch > .69 ? 3 : 1;
        for (int n = 0; n < attempts; n++) {
            long key = RootWalk.siteKey(seed + n, cx, cz);
            int x = chunk.getBlockX(3 + Math.floorMod(key >>> 12, 10));
            int z = chunk.getBlockZ(3 + Math.floorMod(key >>> 32, 10));
            if (CanyonSeam.near(x, z)) continue;
            double river = creek(z);
            var cut = CanyonValleys.section(x, z, river);
            if (cut != null && Math.abs(x - river) > 24 && (cut.lane() || cut.radius() < 24)) continue;
            int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            if (y < 66 || y > 115 || RegionMap.at(x, z) != RegionMap.Region.CANYON) continue;
            var ground = world.getBlockState(pos.set(x, y - 1, z));
            if (!ground.is(HorizonMaterials.RED_SHALE.get()) && !ground.is(Blocks.RED_TERRACOTTA)
                    && !ground.is(Blocks.ORANGE_TERRACOTTA) && !ground.is(Blocks.TERRACOTTA)) continue;
            if (world.isEmptyBlock(pos.set(x, y, z))) HorizonTrees.grow(world, pos, HorizonTrees.Species.EMBERTHORN, key);
        }
    }
}
