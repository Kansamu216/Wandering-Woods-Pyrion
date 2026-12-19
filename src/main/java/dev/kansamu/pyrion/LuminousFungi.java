package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Honey caps on the damp banks, and their much larger relatives in the western cavern. */
final class LuminousFungi {
    private static final int GROTTO_X = -194, GROTTO_Z = 184;
    private static final BlockState STEM = Blocks.MUSHROOM_STEM.defaultBlockState();
    private static final BlockState LIGHT = Blocks.SHROOMLIGHT.defaultBlockState();

    private LuminousFungi() {}

    static boolean inGrotto(int x, int z) {
        int dx = x - GROTTO_X, dz = z - GROTTO_Z;
        return Math.abs(dx) < 24 && Math.abs(dz) < 24 && dx * dx + dz * dz < 24 * 24;
    }

    static double clearing(int x, int z) {
        if (!inGrotto(x, z)) return 0;
        return 1 - WoodlandAtlas.fade(Math.hypot(x - GROTTO_X, z - GROTTO_Z), 10, 24);
    }

    static boolean nearSurface(int x, int z) {
        return Math.hypot(x + 36, z - 184) < 19 || Math.hypot(x + 184, z - 360) < 23;
    }

    // Each wild cap fits completely within its owner chunk. Search around the intended
    // foot before writing anything so a nearby trunk never cuts through a cap.
    static void surface(WorldGenLevel world, ChunkPos chunk) {
        if (!nearSurface(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ())) return;
        bank(world, chunk, -37, 184, 7, 3);
        bank(world, chunk, -36, 178, 4, 2);
        bank(world, chunk, -38, 196, 5, 2);
        bank(world, chunk, -29, 189, 4, 2);
        bank(world, chunk, -184, 360, 9, 4);
        bank(world, chunk, -189, 355, 5, 2);
        bank(world, chunk, -195, 358, 4, 2);
        bank(world, chunk, -181, 365, 4, 2);
        bank(world, chunk, -176, 350, 6, 3);
        scatter(world, chunk, null);
    }

    private static void bank(WorldGenLevel world, ChunkPos chunk, int x, int z, int height, int radius) {
        if (chunk.x != (x >> 4) || chunk.z != (z >> 4)) return;
        var cursor = new BlockPos.MutableBlockPos();
        for (int ring = 0; ring <= 6; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    int cx = x + dx, cz = z + dz;
                    if (cx - radius < chunk.getMinBlockX() || cx + radius > chunk.getMaxBlockX()
                            || cz - radius < chunk.getMinBlockZ() || cz + radius > chunk.getMaxBlockZ()) continue;
                    int floor = ground(world, cursor, cx, cz);
                    if (floor == 0) continue;
                    var cap = new Cap(cx, cz, floor + height, radius);
                    if (!cap.clear(world, floor, cursor)) continue;
                    for (int y = floor + 1; y < cap.rim(); y++) {
                        world.setBlock(cursor.set(cx, y, cz), STEM, Block.UPDATE_CLIENTS);
                    }
                    cap.open(world, chunk, false);
                    return;
                }
            }
        }
    }

    private static int ground(WorldGenLevel world, BlockPos.MutableBlockPos cursor, int x, int z) {
        if (WoodlandClearance.reserved(world, cursor.set(x, 76, z)) || FigSite.protectedColumn(world, x, z)) return 0;
        int top = world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        for (int y = top - 1; y >= world.getSeaLevel(); y--) {
            var state = world.getBlockState(cursor.set(x, y, z));
            if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.DIRT)) return y;
        }
        return 0;
    }

    // The cave floor and the roof are mathematical samples. Every intersecting
    // chunk therefore agrees on the same cap height, even before the stem exists.
    static void grow(UndergroveFeature.Slice slice) {
        if (Math.hypot(slice.chunk.getMiddleBlockX() - GROTTO_X, slice.chunk.getMiddleBlockZ() - GROTTO_Z) > 36) return;
        giant(slice, 0, 0, 29, 10);
        giant(slice, -11, 4, 19, 6);
        giant(slice, 8, 8, 14, 5);
        giant(slice, 11, -5, 21, 6);
        giant(slice, -5, -13, 11, 5);
        giant(slice, -14, -8, 8, 3);
        giant(slice, -8, 13, 10, 4);
        giant(slice, 16, 4, 9, 3);
        scatter(slice.world, slice.chunk, slice);
    }

    private static void giant(UndergroveFeature.Slice slice, int dx, int dz, int height, int radius) {
        int x = GROTTO_X + dx, z = GROTTO_Z + dz;
        if (Math.abs(slice.chunk.getMiddleBlockX() - x) > radius + 8
                || Math.abs(slice.chunk.getMiddleBlockZ() - z) > radius + 8) return;
        var column = slice.column(x, z);
        int top = Math.min(column.floor() + height, column.roof() - 5);
        if (top - column.floor() < radius + 3) return;
        var cap = new Cap(x, z, top, radius);
        int spread = radius / 3 + 1;
        for (int px = x - spread; px <= x + spread; px++) {
            for (int pz = z - spread; pz <= z + spread; pz++) {
                if (!slice.owns(px, pz)) continue;
                int floor = slice.column(px, pz).floor();
                // Flute the foot and flare out again just below the gills.
                double angle = Math.atan2(pz - z, px - x);
                double distance = Math.hypot(px - x, pz - z);
                double flute = .65 + .35 * Math.sin(5 * angle + x);
                for (int y = floor + 1; y < cap.rim(); y++) {
                    double flare = Math.max(0, 1 - Math.min(y - floor, cap.rim() - y) / 5.);
                    if (distance <= radius * (.19 + .26 * flare * flute)) slice.set(px, y, pz, STEM);
                }
            }
        }
        cap.open(slice.world, slice.chunk, true);
    }

    private record Cap(int x, int z, int top, int radius) {
        int rim() { return top - 1 - radius / 3; }

        boolean clear(WorldGenLevel world, int floor, BlockPos.MutableBlockPos cursor) {
            for (int px = x - radius; px <= x + radius; px++) {
                for (int pz = z - radius; pz <= z + radius; pz++) {
                    if (Math.hypot(px - x, pz - z) > (radius + .25) * 1.12) continue;
                    int bottom = px == x && pz == z ? floor + 1 : rim();
                    for (int y = bottom; y <= top; y++) {
                        var old = world.getBlockState(cursor.set(px, y, pz));
                        if (!old.isAir() && !old.is(Blocks.FERN) && !old.is(Blocks.SHORT_GRASS)
                                && !old.is(Blocks.MOSS_CARPET) && !(old.getBlock() instanceof FanFern)) return false;
                    }
                }
            }
            return true;
        }

        void open(WorldGenLevel world, ChunkPos chunk, boolean deep) {
            var skin = deep ? Blocks.WARPED_WART_BLOCK.defaultBlockState() : Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState();
            var cursor = new BlockPos.MutableBlockPos();
            for (int px = Math.max(x - radius, chunk.getMinBlockX()); px <= Math.min(x + radius, chunk.getMaxBlockX()); px++) {
                for (int pz = Math.max(z - radius, chunk.getMinBlockZ()); pz <= Math.min(z + radius, chunk.getMaxBlockZ()); pz++) {
                    double angle = Math.atan2(pz - z, px - x);
                    double scallop = .07 * Math.sin(5 * angle + z) + .05 * Math.cos(3 * angle + x);
                    double r = Math.hypot(px - x, (pz - z) * 1.07) / (radius + .25);
                    if (r > 1 + scallop) continue;
                    long key = RootWalk.siteKey(world.getSeed() ^ top, px, pz);
                    double rib = Math.cos(angle * radius * 1.5 + r);
                    int high = Math.max(rim(), top - (int) Math.round((top - rim()) * r * r));
                    int low = rim() + (radius >= 5 && r < .76 && rib < 0 ? 1 : 0);
                    boolean lit = radius <= 4 ? px == x - radius / 2 && pz == z
                            : r > .47 && r < .78 && rib > .7 && (key & 3) == 0;
                    for (int y = low; y <= high; y++) {
                        var state = y == low && y < high && r < .85 ? (lit ? LIGHT : STEM) : skin;
                        world.setBlock(cursor.set(px, y, pz), state, Block.UPDATE_CLIENTS);
                    }
                    if (deep && r > .78 && (key & 15) == 0) {
                        LeafdropVine.hang(world, cursor.set(px, low, pz), 2 + (int)(key >>> 9 & 7), (key & 16) == 0);
                    }
                }
            }
        }
    }

    private static void scatter(WorldGenLevel world, ChunkPos chunk, UndergroveFeature.Slice cave) {
        var plant = (cave == null ? ForestFlora.HONEY_CAP : ForestFlora.VIOLET_SHELF).block.get().defaultBlockState();
        var cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 256; i++) {
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            if (cave == null ? !nearSurface(x, z) : !inGrotto(x, z)) continue;
            long key = RootWalk.siteKey(world.getSeed() ^ 0x3fc9L, x, z);
            if ((key & 7) > 1 || ForestFloor.noise(world.getSeed(), x, z, 4) < .25) continue;
            int floor = cave == null ? ground(world, cursor, x, z) : cave.column(x, z).floor();
            if (floor == 0 || !world.isEmptyBlock(cursor.set(x, floor + 1, z))) continue;
            if (plant.canSurvive(world, cursor)) world.setBlock(cursor, plant, Block.UPDATE_CLIENTS);
        }
    }
}
