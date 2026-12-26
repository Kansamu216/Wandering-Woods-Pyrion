package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** The lower river and the eastern fault, evaluated in the same columns as the cave shell. */
final class DeepWonders {
    private DeepWonders() {}

    static double clearance(int x, int z) {
        if (x > -9 && x < 69 && z > 325 && z < 389) {
            return 1 - fade(Math.hypot(x - 30, (z - 357) * .75), 9, 20);
        }
        if (x > 108 && x < 188 && z > 252 && z < 348) {
            return 1 - fade(Math.hypot(x - 148, (z - 300) * .82), 16, 39);
        }
        return 0;
    }

    static boolean inClearing(int x, int z) {
        return clearance(x, z) > .22;
    }

    static void place(UndergroveFeature.Slice slice, int x, int z, Underwood.Column cave, double patch) {
        if (x >= 9 && x <= 51 && z >= 330 && z <= 384) {
            if (Math.abs(z - 357) > 13) vaultLip(slice, x, z, cave, patch);
            roots(slice, x, z, cave, patch);
        } else if (x >= 127 && x <= 180 && z >= 262 && z <= 339
                && Underwood.faultDistanceSq(x, z) > 12 && cave.roof() - cave.floor() > 26) {
            fault(slice, x, z, cave, patch);
        }
        if (cave.roof() - cave.floor() > 12) lightBeds(slice, x, z, cave, patch);
    }

    // Broken ribbons of growth follow the waterline, rock seams and damp hollows.
    // Evaluate only natural floor columns, before the ordinary undergrowth fills the gaps.
    private static void lightBeds(UndergroveFeature.Slice slice, int x, int z, Underwood.Column cave, double patch) {
        int floor = cave.floor();
        int tide = floor - Underwood.WATER;
        boolean river = cave.shore() && tide >= -4 && tide <= 7;
        boolean grotto = LuminousFungi.inGrotto(x, z);
        boolean fault = x > 118 && x < 178 && z > 262 && z < 339 && inClearing(x, z);
        if (!river && !grotto && !fault) return;
        if (Underwood.faultDistanceSq(x, z) <= 24 || Underwood.pit(x, z) || CrownStone.within(x, z, 34)) return;

        long seed = slice.world.getSeed();
        long key = RootWalk.siteKey(seed ^ 0x56bbL, x, z);
        int density = grotto || inClearing(x, z) ? 4 : 1;
        if ((key & 7) >= density) return;
        double humidity = ForestFloor.noise(seed ^ 0xbceaL, x, z, 4.8) + .4 * patch;
        if (humidity < .24) return;
        var base = new BlockPos(x, floor, z);
        var support = slice.world.getBlockState(base);
        if (!support.isFaceSturdy(slice.world, base, Direction.UP)) return;
        if (tide < 0) {
            // Preserve the top layer of water for wood, fruit and boats.
            if (tide < -1 && slice.world.getBlockState(base.above()).is(Blocks.WATER)) {
                var lichen = Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.DOWN, true)
                        .setValue(BlockStateProperties.WATERLOGGED, true);
                slice.set(x, floor + 1, z, lichen);
            }
            return;
        }
        if (!slice.empty(x, floor + 1, z) || !slice.empty(x, floor + 2, z)) return;
        BlockState growth;
        if (fault) {
            // Rust-red blooms at the foot of the white crystals; leave the ore cuts exposed.
            growth = humidity > .58 ? ForestFlora.COAL_BLOSSOM.block.get().defaultBlockState()
                    : Blocks.MOSS_CARPET.defaultBlockState();
        } else if (grotto) {
            growth = humidity > .72 && (key & 1) == 0 ? GroveCutting.ripe(Pyrion.LANTERN_BED.get())
                    : humidity > .48 ? ForestFlora.VIOLET_SHELF.block.get().defaultBlockState()
                    : Pyrion.CUPLEAF.get().defaultBlockState();
        } else {
            growth = humidity > .54 ? ForestFlora.MOON_CORAL.block.get().defaultBlockState()
                    : tide <= 2 ? ForestFlora.RIVER_RUSH.block.get().defaultBlockState()
                    : Pyrion.CUPLEAF.get().defaultBlockState();
        }
        slice.set(x, floor, z, Blocks.MOSS_BLOCK.defaultBlockState());
        slice.set(x, floor + 1, z, growth);
    }

    // Split the roof above each bank into offset stone fins. The outer lip reaches lower
    // than the bedrock shelf behind it, framing the roots without closing the boat channel.
    private static void vaultLip(UndergroveFeature.Slice slice, int x, int z, Underwood.Column cave, double patch) {
        int side = z < 357 ? -1 : 1;
        double run = x - 30 + side * 8;
        double offset = Math.abs(z - 357) - 20 - 2 * Math.sin(run * .38) - patch;
        double thickness = 1 - fade(Math.hypot(run * .44, offset), 1, 5.2);
        if (thickness <= 0) return;
        int length = (int) Math.round(thickness * (27 + 4 * patch + 3 * Math.sin(.71 * run)));
        int foot = Math.max(cave.floor() + 8, cave.roof() - length);
        double tilt = slice.relief.tilt(x, z);
        for (int y = cave.roof() - 1; y >= foot; y--) {
            slice.set(x, y, z, slice.relief.stratum(y, tilt));
        }
        long key = RootWalk.siteKey(slice.world.getSeed(), x, z);
        if (length >= 6 && (key & 7) == 0) slice.drape(x, foot, z, 5, (key & 8) == 0);
    }

    // Common cross-sections for both banks. Sample the twist once per level, not per voxel.
    private record Braid(double x, double z, double splitX, double splitZ, double radius, double angle) {
        private static final Braid[] LEVELS = levels();

        private static Braid[] levels() {
            Braid[] path = new Braid[Underwood.MAX_ROOF - Underwood.WATER + 1];
            for (int y = Underwood.WATER; y <= Underwood.MAX_ROOF; y++) {
                double twist = .087 * (y + 38);
                double fork = fade(-y, 37, 66);
                path[y - Underwood.WATER] = new Braid(
                        30 + 2.7 * Math.sin(.073 * y), 357 + 1.8 * Math.sin(.107 * y),
                        5 * Math.sin(twist) + 3 * fork, 5 * Math.cos(twist) + 17 * fork,
                        3.4 + 2.6 * fade(y, -1, 23) + 1.8 * fade(-y, 67, 80), .19 * y);
            }
            return path;
        }
    }

    // Two descending roots braid together, then separate to leave the river open below.
    // Each carries a thinner strand and intermittent mossy balconies on its outside edge.
    private static void roots(UndergroveFeature.Slice slice, int x, int z, Underwood.Column cave, double patch) {
        int bank = Math.max(cave.floor(), Underwood.WATER);
        var wood = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        long key = RootWalk.siteKey(slice.world.getSeed(), x, z);
        boolean above = false;
        for (int y = cave.roof(); y > bank; y--) {
            Braid path = Braid.LEVELS[y - Underwood.WATER];
            double dx = x - path.x, dz = z - path.z;
            int side = dx * path.splitX + dz * path.splitZ < 0 ? -1 : 1;
            dx -= side * path.splitX;
            dz -= side * path.splitZ;
            double radius = path.radius + .45 * side + .55 * patch;
            double angle = path.angle + side;
            double bark = Math.sqrt(dx * dx + dz * dz) - radius;
            if (!above && bark > 4) continue;
            double strand = Math.hypot(dx - radius * Math.cos(angle), dz - radius * Math.sin(angle));
            double distance = Math.min(bark, strand - 1.5);
            double tier = Math.sin(.37 * y + side * 2 + .5 * patch) + .4 * Math.cos(.21 * y + .24 * dx);
            boolean shelf = tier > .85 && distance < 4.2 * (tier - .85);
            if (distance <= 0 || shelf) {
                if (shelf && distance > 0 && !above && y < cave.roof() - 1 && slice.empty(x, y + 1, z)) {
                    slice.set(x, y, z, Blocks.MOSS_BLOCK.defaultBlockState());
                    if ((key & 3) != 0) {
                        // Colonies spread around the curve of a ledge; leave dark bark between them.
                        double damp = slice.relief.patch(x + side * 13, z - y);
                        var plant = damp > .36 && (key & 1) != 0 ? GroveCutting.ripe(Pyrion.LANTERN_BED.get())
                                : damp > .12 ? ForestFlora.MOON_CORAL.block.get().defaultBlockState()
                                : damp > -.42 ? Pyrion.CUPLEAF.get().defaultBlockState()
                                : WorkshopTrees.FAN_FERN.get().defaultBlockState();
                        slice.set(x, y + 1, z, plant);
                    }
                } else {
                    slice.set(x, y, z, wood);
                }
                above = true;
            } else if (above) {
                if (y > bank + 4 && slice.empty(x, y, z)) {
                    long roll = key ^ (y * 0x5dbL);
                    if ((roll & 15) == 0 && Driftfruit.host(slice.world.getBlockState(new BlockPos(x, y + 1, z)))) {
                        slice.set(x, y, z, Pyrion.DRIFTFRUIT.get().defaultBlockState());
                    } else if ((roll & 3) == 1) {
                        int length = Math.min(y - bank - 3, 3 + Math.floorMod(roll >>> 7, 11));
                        boolean fruiting = (roll & 12) == 4 || (y < -42 && patch > .12);
                        slice.drape(x, y + 1, z, length, fruiting);
                    }
                }
                above = false;
            }
        }
        if (above && cave.floor() < bank) {
            for (int y = bank; y > cave.floor(); y--) slice.set(x, y, z, wood);
        }
    }

    // Broken faces of one calcite seam. Narrow points rise in groups either side of the ore cuts.
    private record Spar(int x, int z, double radius, int height) {
        double reach(int px, int pz) {
            double dx = Math.abs(px - x + .31 * (pz - z));
            double dz = Math.abs(pz - z - .19 * (px - x));
            double facet = Math.max(Math.max(dx, dz), .73 * (dx + dz));
            double edge = Math.max(0, 1 - facet / radius);
            return height * Math.sqrt(edge);
        }
    }

    private static final Spar[] SPIRES = {
            new Spar(141, 278, 5.2, 14), new Spar(147, 281, 4, 22),
            new Spar(149, 292, 6.4, 34), new Spar(145, 294, 3.4, 20),
            new Spar(153, 295, 3, 16), new Spar(139, 298, 3.7, 7),
            new Spar(155, 311, 5, 23), new Spar(150, 313, 4, 13),
            new Spar(154, 316, 3, 9), new Spar(168, 321, 3.3, 20)
    };
    private static final Spar[] PENDANTS = {
            new Spar(152, 281, 6, 22), new Spar(156, 284, 4, 11),
            new Spar(147, 308, 5.5, 29), new Spar(151, 311, 4, 19), new Spar(146, 305, 3, 14)
    };

    private static void fault(UndergroveFeature.Slice slice, int x, int z, Underwood.Column cave, double patch) {
        if (cave.floor() >= Underwood.WATER) {
            spar(slice, x, z, cave, patch, SPIRES, Direction.UP);
        }
        spar(slice, x, z, cave, patch, PENDANTS, Direction.DOWN);
    }

    private static void spar(UndergroveFeature.Slice slice, int x, int z, Underwood.Column cave, double patch,
                             Spar[] cluster, Direction direction) {
        double reach = 0;
        for (Spar spar : cluster) reach = Math.max(reach, spar.reach(x, z));
        if (reach <= 0) return;
        int height = Math.min((int) Math.ceil(reach + patch), (cave.roof() - cave.floor() - 8) / 2);
        int base = direction == Direction.UP ? cave.floor() : cave.roof();
        int step = direction.getStepY();
        for (int h = 1; h <= height; h++) {
            int y = base + h * step;
            double band = Math.sin(.53 * y + .36 * x - .21 * z + patch);
            var layer = band < -.7 && h < height - 2 ? Blocks.TUFF : Blocks.CALCITE;
            slice.set(x, y, z, layer.defaultBlockState());
        }
        int tip = base + (height + 1) * step;
        long key = RootWalk.siteKey(slice.world.getSeed() ^ base, x, z);
        if (height <= 0 || !slice.empty(x, tip, z)) return;
        if (reach > 25 || (key & 7) == 0) {
            slice.set(x, tip, z, Pyrion.RING_BLOOM.get().defaultBlockState()
                    .setValue(AmethystClusterBlock.FACING, direction));
        } else if (patch > .28 && (key & 3) == 1) {
            var face = step > 0 ? BlockStateProperties.DOWN : BlockStateProperties.UP;
            slice.set(x, tip, z, Blocks.GLOW_LICHEN.defaultBlockState().setValue(face, true));
        }
    }
}
