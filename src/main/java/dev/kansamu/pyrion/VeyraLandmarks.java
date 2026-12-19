package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;

/** Landmarks share the same owner rules as the cutaway. Coordinates are local to Veyra. */
final class VeyraLandmarks {
    private static final int CROWN_X = -264, CROWN_Z = -72;
    private static final int CROWN_RADIUS = 29;

    private VeyraLandmarks() {}

    static boolean nearCrown(ChunkPos chunk) {
        return Math.abs(chunk.getMiddleBlockX() - CROWN_X) < CROWN_RADIUS + 8
                && Math.abs(chunk.getMiddleBlockZ() - CROWN_Z) < CROWN_RADIUS + 8;
    }

    static void place(UndergroveFeature.Slice slice) {
        boolean north = nearCrown(slice.chunk);
        for (int x = slice.chunk.getMinBlockX(); x <= slice.chunk.getMaxBlockX(); x++) {
            int crossing = Underwood.bridgeZ(x);
            for (int z = slice.chunk.getMinBlockZ(); z <= slice.chunk.getMaxBlockZ(); z++) {
                if (x >= -166 && x <= 80 && Math.abs(z - crossing) <= 4) {
                    branch(slice, x, z, z - crossing);
                }
                double radius = Math.hypot(x + 104, z - 232);
                if (radius < 65) rootValley(slice, x, z, radius);
                if (Math.abs(x + 205) < 40 && Math.abs(z - 310) < 44) {
                    shelf(slice, x, z);
                }
                AmberGrove.scatter(slice, x, z);
                if (north) crown(slice, x, z);
                if (x >= 87 && x <= 136 && z >= 470 && z <= 519) cascade(slice, x, z);
                if (x < -235 && z < 206 || x > 202 && z < 128 || z > 380 && x > 208) {
                    surface(slice, x, z);
                }
            }
        }
    }

    // A split spring on the outside of the bend, between the two southern root bridges.
    // The lip, falling water and plunge pool are all evaluated in the owning column.
    private static void cascade(UndergroveFeature.Slice slice, int x, int z) {
        int dz = z - 495;
        long seed = slice.world.getSeed();
        double grain = ForestFloor.noise(seed ^ 0x8931L, x, z, 4.6);
        double seam = ForestFloor.noise(seed ^ 0x2f68L, x, z, 2.1);
        double pool = Math.min(Math.hypot((x - 96) * .57, dz - 1.8 * Math.sin(x * .48)),
                Math.hypot((x - 101) * .82, dz - 4) + 1.2) + 1.4 * grain;
        boolean main = dz >= -2 && dz <= 1;
        boolean side = dz == 5 || dz == 6;
        int lip = main ? 104 : 107;
        int high = main ? 82 : 76;
        boolean curtain = (main || side) && x == lip;
        boolean throat = (main || side) && x > lip && x <= lip + 4;
        double face = 105 + 3.5 * Math.sin(dz * .38) + 1.6 * grain;
        double apron = WoodlandAtlas.fade(x, face - 10, face - 2);
        double flank = 1 - WoodlandAtlas.fade(Math.abs(dz) + grain * 3, 8, 21);
        double weight = flank * (1 - WoodlandAtlas.fade(x, 114, 134));
        if (weight == 0 || x < 89 && pool > 7) return;
        int old = slice.world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
        double crest = 65 + 8 * apron + 16 * WoodlandAtlas.fade(x, face - 1, face + 2)
                + 4 * grain + 2 * Math.sin(dz * .63 + .27 * x);
        double bed = 59 + 2 * grain + 1.4 * seam;
        double bank = Mth.lerp(WoodlandAtlas.fade(pool, 5, 11), bed, crest);
        int top = (int)Math.round(Mth.lerp(weight * WoodlandAtlas.fade(x, 87, 91), old, bank));
        if ((main || side) && x <= lip) top = Math.min(top, 60 + (int)(1.5 * grain));
        // Wrap the spring heads in a continuous shoulder; both chutes drain west.
        double wall = Math.max(0, 1 - Math.abs(dz + 1) / 13.0);
        double saddle = WoodlandAtlas.fade(x + grain, 99, 105) * (1 - WoodlandAtlas.fade(x, 109, 121));
        if (x > lip || !main && !side) top = Math.max(top, (int)(59 + (25 + 6 * grain) * wall * saddle));
        if (throat) top = high - 1;
        if (x >= 105 && x <= 109 && (dz == -3 || dz == 2)) top = Math.max(83, top);
        if (x >= 108 && x <= 112 && (dz == 4 || dz == 7)) top = Math.max(77, top);
        if (x == lip + 5 && (main || side)) top = Math.max(high + 1, top);
        if (top == old && !curtain && !throat && (weight < .4 || x < 91)) return;
        var slate = Pyrion.DUSK_SLATE.get().defaultBlockState();
        var stone = Pyrion.CREEKSTONE.get().defaultBlockState();
        var water = Blocks.WATER.defaultBlockState();
        for (int y = Math.min(old, top) - 2; y <= Math.max(62, Math.max(old, top)); y++) {
            if (y > top) {
                slice.set(x, y, z, y < 63 ? water : Blocks.AIR.defaultBlockState());
            } else {
                double band = Math.sin(y * .64 + z * .24 + grain) + seam * .6;
                var layer = band < -.62 ? slate : band < -.25 ? Blocks.TUFF.defaultBlockState() : stone;
                if (top - y <= 2 && grain + .6 * seam > .16) layer = Blocks.MOSS_BLOCK.defaultBlockState();
                slice.set(x, y, z, layer);
            }
        }
        if (curtain) {
            var falling = net.minecraft.world.level.material.Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock();
            for (int y = 63; y <= high; y++) slice.set(x, y, z, falling);
        } else if (throat) {
            slice.set(x, high, z, water);
            if (x >= lip + 3) {
                int ceiling = high + (x == lip + 3 ? 4 : 3);
                for (int y = ceiling; y <= Math.max(ceiling + 2, old); y++) slice.set(x, y, z, stone);
                slice.set(x, Math.max(ceiling + 3, old + 1), z, Blocks.MOSS_BLOCK.defaultBlockState());
                if (dz == -2 || dz == 6) slice.drape(x, ceiling, z, 2, false);
            }
        } else if (top >= 63) {
            slice.set(x, top, z, (grain + seam < -.73 ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSS_BLOCK).defaultBlockState());
            var plant = seam > .32 ? ForestFlora.RAIN_CUP.block.get() : WorkshopTrees.FAN_FERN.get();
            long key = RootWalk.siteKey(seed, x, z);
            if (top > 64 && Math.abs(dz) > 3 && grain - .55 * seam > .33 && slice.empty(x, top + 1, z)) {
                var shrub = WorkshopTrees.JADEVEIN.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
                slice.set(x, top + 1, z, shrub);
                if (grain > .52 && slice.empty(x, top + 2, z)) slice.set(x, top + 2, z, shrub);
            } else {
                ForestFloor.cover(slice.world, new BlockPos(x, top + 1, z), plant, 2.6);
            }
            // The projecting shelves carry vegetation down the cliff beside the two springs.
            if (x >= 98 && x <= 110 && !main && !side && Math.abs(dz) <= 12) {
                int edge = 101 + (int)Math.round(2.3 * Math.sin(dz * .72));
                int rim = (int)Math.round(78 + 4 * Math.sin(dz * .41));
                if (x >= edge && top < rim) {
                    int bottom = x < edge + 3 ? Math.max(top + 1, rim - 1) : top + 1;
                    for (int y = bottom; y <= rim; y++) slice.set(x, y, z, y < rim - 1 && seam < .2 ? slate : stone);
                    slice.set(x, rim + 1, z, Blocks.MOSS_BLOCK.defaultBlockState());
                    ForestFloor.cover(slice.world, new BlockPos(x, rim + 2, z), plant, 2.8);
                    if ((key & 3) != 0) slice.drape(x, bottom, z, 2 + Math.floorMod(key >> 6, 8), (key & 28) == 0);
                }
            }
        }
    }

    private static void branch(UndergroveFeature.Slice slice, int x, int z, int dz) {
        int y = Underwood.bridgeY(x);
        long seed = slice.world.getSeed();
        int side = Integer.signum(dz);
        double bulge = ForestFloor.noise(seed ^ 0x297aL, x, 11 * side, 9);
        int width = 2 + (int) Math.round(.51 * Math.sin(x * .15) + .92 * bulge);
        if (Math.abs(dz) > width) return;
        var log = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        boolean edge = Math.abs(dz) == width;
        int h = edge ? y - 1 : y;
        for (int i = 1; i <= 3; i++) slice.set(x, h + i, z, Blocks.CAVE_AIR.defaultBlockState());
        double damp = ForestFloor.noise(seed ^ 0x3697L, x, z, 5);
        slice.set(x, h, z, dz != 0 && damp > -.06 ? Blocks.MOSS_BLOCK.defaultBlockState() : log);
        slice.set(x, h - 1, z, log);
        if (dz == 0) slice.set(x, h - 2, z, log);
        if (!edge || x >= 70) return;

        // Each stretch has one bright bed. Its neighbours are younger and the darker
        // side carries hanging light, so the span reads from both above and below.
        long knot = RootWalk.siteKey(seed ^ 0x568dL, Math.floorDiv(x, 13), 0);
        int offset = Math.floorMod(x, 13) - (2 + Math.floorMod(knot, 9));
        int bank = knot < 0 ? -1 : 1;
        if (side == bank && offset == 0) {
            slice.set(x, h + 1, z, GroveCutting.ripe(Pyrion.LANTERN_BED.get()));
        } else if (side == bank && Math.abs(offset) == 1 && damp > -.06) {
            slice.set(x, h + 1, z, Pyrion.LANTERN_BED.get().defaultBlockState());
        } else if (side != bank && offset == (int) (knot >>> 62) - 1 && slice.empty(x, h - 2, z)) {
            slice.set(x, h - 2, z, GroveCutting.ripe(Pyrion.HANGING_SHOOT.get()));
        } else if (damp > .32) {
            slice.drape(x, h - 1, z, 2 + (int) (damp * 7), damp > .72);
        }
    }

    // Roots enclose a usable clearing, with broad openings on the west and north-east.
    private static void rootValley(UndergroveFeature.Slice slice, int x, int z, double radius) {
        var cave = slice.column(x, z);
        if (!cave.open()) return;
        double angle = Math.atan2(z - 232, x + 104);
        if (radius > 32 && radius < 55 && Math.abs(angle) < 2.74 && Math.abs(angle + .74) > .3) {
            for (int y = cave.floor(); y <= cave.roof(); y++) {
                double rib = 43 + 3 * Math.sin(5 * angle + y / 17.0) + 3 * Math.cos(y / 21.0);
                double width = 2.6 + Math.max(0, 8 - (y - cave.floor())) * .6;
                if (Math.abs(radius - rib) < width && Math.cos(13 * angle + .024 * y) > .73) {
                    slice.set(x, y, z, WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState());
                }
            }
        }
        if (radius < 10 + 2 * Math.cos(angle * 3)) {
            for (int h = 1; h <= 6; h++) slice.set(x, cave.floor() + h, z, Blocks.CAVE_AIR.defaultBlockState());
        }
        if (radius > 29 && (Math.abs(angle) > 2.87 || Math.abs(angle + .74) < .23)) {
            wornApproach(slice, x, cave.floor(), z, angle, radius);
        }
    }

    // Short patches of the old floor show through the moss in the two gaps between roots.
    private static void wornApproach(UndergroveFeature.Slice slice, int x, int y, int z, double angle, double radius) {
        if (y <= Underwood.WATER || !slice.empty(x, y + 1, z)) return;
        double across = radius * Math.sin(Math.abs(angle) > 2.87 ? angle : angle + .74);
        double wear = slice.relief.patch(x, z);
        double width = 3.6 + 2 * wear - .055 * (radius - 29);
        double offset = Math.abs(across + 2.1 * Math.sin(radius * .23) + wear);
        if (offset > width || Math.cos(radius * .45) + wear < -.25) return;
        var at = new BlockPos(x, y, z);
        var floor = slice.world.getBlockState(at);
        if (!floor.is(Blocks.MOSS_BLOCK) && !floor.is(Pyrion.DUSK_SLATE.get())
                && !floor.is(Pyrion.CREEKSTONE.get()) && !floor.is(Blocks.TUFF)) return;
        long key = RootWalk.siteKey(slice.world.getSeed(), x, z);
        if (offset > width - 1) {
            if ((key & 3) == 0) {
                slice.set(x, y, z, Blocks.MOSS_BLOCK.defaultBlockState());
                slice.set(x, y + 1, z, GroveCutting.ripe(Pyrion.LANTERN_BED.get()));
            }
        } else if ((key & 3) != 0) {
            var paving = wear > .18 ? Blocks.MOSSY_STONE_BRICKS : Pyrion.DUSK_SLATE.get();
            slice.set(x, y, z, paving.defaultBlockState());
        }
    }

    private static double shelfWest(int z) {
        return -205 + 8 * Math.sin((z - 310) / 9.0);
    }

    private static void shelf(UndergroveFeature.Slice slice, int x, int z) {
        var cave = slice.column(x, z);
        if (!cave.open()) return;
        double west = shelfWest(z);
        double lip = 5 + 2 * Math.sin(z * .32) + 1.5 * Math.sin(z * .83);
        double back = west - 14 + 2.7 * Math.cos(.37 * z);
        if (x > west + lip || x < back || Math.abs(z - 310) >= 38) return;
        int top = slice.shelfHeight(x, z);
        var wood = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        if (top < cave.floor() + 2 || top + 4 >= cave.roof()) return;
        int depth = Math.min(top - cave.floor(), 2 + Mth.floor(.63 * (west + lip - x)));
        for (int y = top - depth; y < top; y++) slice.set(x, y, z, wood);
        for (int y = top + 1; y <= top + 3; y++) slice.set(x, y, z, Blocks.CAVE_AIR.defaultBlockState());
        long key = RootWalk.siteKey(slice.world.getSeed(), x, z);
        shelfGarden(slice, x, top, z, key);
        if (x > west + lip - 2 && (key & 3) == 1) {
            slice.drape(x, top - depth, z, 4 + Math.floorMod(key >>> 11, 12), (key & 4) == 0);
        }
        if (x < west - 5) {
            for (int y = cave.floor(); y < top - depth; y++) {
                double root = west - 10 + 1.7 * Math.sin(y * .13 + z * .27);
                if (Math.abs(x - root) < 2.2 + 1.3 * Math.sin(z * .43 + y * .08)) {
                    slice.set(x, y, z, wood);
                }
            }
        }
    }

    private static void shelfGarden(UndergroveFeature.Slice slice, int x, int y, int z, long key) {
        // Each stretch of the winding shelf shares one amber nodule, even across chunk seams.
        int stretch = 310 + 16 * Math.floorDiv(z - 310 + 8, 16);
        long colony = RootWalk.siteKey(slice.world.getSeed() ^ 0xB3D5L, -205, stretch);
        int centerZ = stretch + Math.floorMod(colony, 7) - 3;
        int centerX = (int)Math.round(shelfWest(centerZ)) - 2 - Math.floorMod(colony >>> 12, 5);
        int dx = x - centerX, dz = z - centerZ;
        int distanceSq = dx * dx + dz * dz;
        if (distanceSq == 0) {
            slice.set(x, y, z, Pyrion.GLOW_AMBER.get().defaultBlockState());
            return;
        }
        double mat = Math.cos(x * .49 + z * .17) + Math.sin(z * .52 - x * .24);
        boolean covered = distanceSq <= 5 || mat > -1.1 || (key & 3) == 0;
        slice.set(x, y, z, covered ? Blocks.MOSS_BLOCK.defaultBlockState() : WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState());
        if (!covered) return;
        boolean ripe = distanceSq == 1 && ((colony & 1) == 0 ? dx + dz > 0 : dx + dz < 0);
        if (ripe || mat > .45 && (key & 7) == 0) {
            slice.set(x, y + 1, z, GroveCutting.ripe(Pyrion.LANTERN_BED.get()));
        } else if (distanceSq <= 5 && (key & 3) == 0) {
            int age = (int)((key >>> 5) & 1);
            slice.set(x, y + 1, z, Pyrion.LANTERN_BED.get().defaultBlockState().setValue(GroveCutting.AGE, age));
        } else if ((key & 3) == 1) {
            slice.set(x, y + 1, z, WorkshopTrees.FAN_FERN.get().defaultBlockState());
        }
    }

    private static void surface(UndergroveFeature.Slice slice, int x, int z) {
        if (Math.abs(x + 296) < 30 && Math.abs(z - 160) < 12) {
            int dx = x + 296, dz = z - 160 - (int)Math.round(4 * Math.sin(dx / 8.0));
            int girth = Math.abs(dx) > 20 ? 5 : 2 + Mth.floor(1.6 + Math.sin(dx * .32));
            if (Math.abs(dz) > girth) return;
            long key = RootWalk.siteKey(slice.world.getSeed(), x, z);
            double cover = ForestFloor.drift(slice.world.getSeed(), x, z);
            int ground = slice.world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            int height = 94 + (int)Math.round(5 * Math.cos(dx * .082)) - Math.abs(dz) / 2;
            var wood = WorkshopTrees.BANNERFIG.log.get().defaultBlockState();
            int bottom = Math.abs(dx) > 22 ? ground - 1 : height - girth + Math.abs(dz);
            var limb = Math.abs(dx) > 22 ? wood : wood.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            for (int y = bottom; y <= height; y++) slice.set(x, y, z, limb);
            if (dz == 0 || Math.abs(dz) <= 2 + cover) {
                slice.set(x, height + 1, z, Blocks.MOSS_BLOCK.defaultBlockState());
                if (Math.abs(dz) > 1 && (key & 3) == 0) slice.set(x, height + 2, z, WorkshopTrees.FAN_FERN.get().defaultBlockState());
            }
            if (Math.abs(dx) > 19) {
                double rim = Math.hypot((Math.abs(dx) - 26) * .73, dz);
                int fork = height + 13 + (int) Math.round(cover * 1.5 + Math.sin(dx * .21) * 2);
                if (rim < 2.8 + .5 * cover) {
                    for (int y = height; y <= fork; y++) slice.set(x, y, z, wood);
                }
                var leaf = WorkshopTrees.BANNERFIG.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
                int top = fork + (int) Math.round(4.2 - .92 * rim + cover);
                for (int y = fork - 1; y <= top; y++) if (slice.empty(x, y, z)) slice.set(x, y, z, leaf);
            } else if (Math.abs(dz) >= girth - 1 && cover > .08 && (key & 3) != 0) {
                int length = 2 + (int) (cover * 6) + Math.floorMod(key >>> 9, 5);
                slice.drape(x, bottom, z, length, (key & 12) == 0);
            }
            return;
        }
        double cove = Math.hypot((x - 248) * .82, z - 408);
        if (cove < 28) {
            long key = RootWalk.siteKey(slice.world.getSeed(), x, z);
            if (slice.world.getBlockState(new BlockPos(x, 62, z)).is(Blocks.WATER)
                    && slice.empty(x, 63, z) && Math.floorMod(key, 33) == 0) {
                slice.set(x, 63, z, Pyrion.STRANDED_FRUIT.get().defaultBlockState());
            }
        }
        double window = Math.hypot(x - 264, z - 104);
        if (window < 10) {
            int ground = slice.world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
            var rock = Pyrion.CHIME_STONE.get().defaultBlockState();
            int depth = (int)Math.round(15 * (1 - WoodlandAtlas.fade(window, 2, 9)));
            for (int y = ground; y > ground - depth; y--) slice.set(x, y, z, Blocks.CAVE_AIR.defaultBlockState());
            if (window < 8) slice.set(x, ground - depth, z, window < 2 ? Pyrion.CREEKSTONE.get().defaultBlockState() : rock);
        }
    }

    // Five flared trunks frame a skylight. Keep the arm and its leaf mass on the same
    // height field so neighbouring slices meet even where the canopy dips.
    private static void crown(UndergroveFeature.Slice slice, int x, int z) {
        int dx = x - CROWN_X, dz = z - CROWN_Z;
        double radius = Math.hypot(dx, dz);
        if (radius >= CROWN_RADIUS || radius < 7) return;
        long seed = slice.world.getSeed();
        double rough = ForestFloor.noise(seed ^ 0x4ed9L, x, z, 4.3);
        double angle = Math.atan2(dz, dx);
        double arm = Math.cos(5 * angle + .5 + .28 * Math.sin(3 * angle));
        double reach = Math.abs(radius - 19 - Math.sin(3 * angle)) - 1.6 * rough;
        double depth = 6.7 + 2.6 * arm - reach;
        if (depth <= 0 || arm + .18 * rough < -.92) return;

        int y = 123 + (int) Math.round(4 * Math.cos(x * .26) + 3 * Math.sin(z * .33) + 2 * rough);
        double core = Math.abs(radius - 20) + (1 - arm) * 16 - .95 * rough;
        var wood = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        if (core < 8) {
            int ground = slice.world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            int foot = ground + (int) Math.round(2.6 * (8 - core));
            int fork = y - (int) Math.round(1.5 * (8 - core));
            for (int h = ground - 1; h < y; h++) {
                if (core < 4 || h < foot || h >= fork) slice.set(x, h, z, wood);
            }
        }
        var leaf = WorkshopTrees.CLOUDCROWN.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int thickness = 2 + (int) (.42 * depth);
        for (int h = 0; h < thickness; h++) slice.set(x, y + h, z, leaf);
        if (!slice.empty(x, y - 1, z)) return;
        long key = RootWalk.siteKey(seed, x, z);
        if (Math.floorMod(key, 33) == 0) {
            slice.set(x, y - 1, z, Pyrion.DRIFTFRUIT.get().defaultBlockState());
        } else if (depth < 3 && rough > .12 && (key & 3) == 0) {
            slice.drape(x, y, z, 4 + (int) (rough * 9) + (int) (key >>> 62), (key & 12) == 0);
        }
    }
}
