package dev.kansamu.pyrion;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Split ice fins on the high moraine. The short blade shields a flower from the wind. */
final class SovaWindIce {
    private SovaWindIce() {}

    static boolean candidate(long seed, ChunkPos chunk) {
        return (RootWalk.siteKey(seed ^ 0x9953L, chunk.x, chunk.z) & 3) == 0;
    }

    static void place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos cursor) {
        long key = RootWalk.siteKey(world.getSeed() ^ 0x9953L, chunk.x, chunk.z);
        if (Math.abs(chunk.getMiddleBlockX() + 1976) < 48
                && Math.abs(chunk.getMiddleBlockZ() - 2072) < 48) return;
        // Each anchor leaves at least one untouched column around the complete footprint.
        for (int t = 0; t < 4; t++) {
            int x = chunk.getBlockX(4 + 2 * (int) (key >>> (3 + 4 * t) & 3));
            int z = chunk.getBlockZ(5 + 2 * (int) (key >>> (5 + 4 * t) & 3));
            if (build(world, chunk, cursor, x, z, key)) return;
        }
    }

    private record Rib(BlockPos base, int height, boolean spine, boolean bell) {}

    private static boolean build(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos cursor,
                                 int x, int z, long key) {
        int y = SovaUplands.ground(world, cursor, x, z);
        if (y < 68 || y + 13 >= world.getMaxBuildHeight()) return false;
        int side = (key & 4) == 0 ? -1 : 1;
        int peak = 6 + (int) (key >>> 19 & 3);
        var ribs = new ArrayList<Rib>();
        int previous = Integer.MIN_VALUE;
        for (int u = -2; u <= 4; u++) {
            for (int v = -1; v <= 3; v++) {
                int height = profile(u, v, peak, key);
                if (height == 0) continue;
                int px = x + u, pz = z + side * (v - (u >= 2 ? 1 : 0));
                if (HorizonFringe.protectedSite(px, pz) || RegionMap.at(px, pz) != RegionMap.Region.SOVA
                        || Horizons.iceDistance(px, pz) < 48) return false;
                int h = SovaUplands.ground(world, cursor, px, pz);
                if (Math.abs(h - y) > 2) return false;
                var p = new BlockPos(px, h, pz);
                if (!clear(world, chunk, p, height)) return false;
                // Keep the west end of the split walkable, including the turn into the pocket.
                if (v == 2) {
                    if (previous != Integer.MIN_VALUE && Math.abs(h - previous) > 1) return false;
                    previous = h;
                    if (u < 1) continue;
                    if (!HorizonMaterials.RIME_BELL.get().defaultBlockState().canSurvive(world, p.above())) {
                        return false;
                    }
                }
                ribs.add(new Rib(p, height, u == 0 && v == 0, v == 2));
            }
        }
        for (var rib : ribs) {
            if (rib.bell()) {
                world.setBlock(rib.base().above(), HorizonMaterials.RIME_BELL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                continue;
            }
            for (int dy = 1; dy <= rib.height(); dy++) {
                Block block = layer(rib.spine(), rib.height(), dy);
                world.setBlock(rib.base().above(dy), block.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (rib.height() == 1) {
                var p = rib.base();
                SovaUplands.snow(world, cursor, p.getX(), p.getY() + 1, p.getZ(), 2);
            }
        }
        return true;
    }

    // Only the heart is packed ice (4–7 blocks). The splinters are snow on striated rock.
    static Block layer(boolean spine, int height, int dy) {
        if (dy == 1) return Pyrion.FROST_SCREE.get();
        if (spine) return dy == 3 ? Pyrion.BANDED_ICE.get() : Blocks.PACKED_ICE;
        if (dy == height) return Blocks.SNOW_BLOCK;
        if (height >= 4 && dy == height - 1) return Pyrion.BANDED_ICE.get();
        return Pyrion.FROST_GNEISS.get();
    }

    // Follow a kink in the fracture. A second tooth sometimes rises through the descending edge.
    static int profile(int u, int v, int peak, long key) {
        return switch (v) {
            case -1 -> u == 0 || u == 1 ? 2 + (int) (key >>> (22 + u) & 1) : 0;
            case 0 -> Math.max(1, peak - (u < 0 ? -3 * u : 2 * u)
                    + (u == 2 && (key & 0x1000000L) != 0 ? 3 : 0));
            case 1 -> u >= -1 && u <= 2 ? Math.max(1, peak - 3 - 2 * Math.abs(u)) : 0;
            case 2 -> u >= -1 && u <= 1 ? 1 : 0;
            case 3 -> u >= 0 && u <= 2 ? (u == 1 ? peak - 3 : 1 + (int) (key >>> 25 & 1)) : 0;
            default -> 0;
        };
    }

    static boolean clear(WorldGenLevel world, ChunkPos chunk, BlockPos floor, int height) {
        if (!chunk.equals(new ChunkPos(floor)) || !natural(world.getBlockState(floor))
                || !natural(world.getBlockState(floor.below()))) return false;
        for (int dy = 1; dy <= height + 1; dy++) {
            var p = floor.above(dy);
            if (!world.ensureCanWrite(p)) return false;
            var state = world.getBlockState(p);
            if (!state.isAir() && !(dy == 1 && state.is(Blocks.SNOW))) return false;
        }
        return true;
    }

    private static boolean natural(BlockState state) {
        return state.is(Blocks.SNOW_BLOCK) || state.is(Pyrion.FROST_GNEISS.get())
                || state.is(Pyrion.FROST_SCREE.get()) || state.is(Blocks.ANDESITE);
    }
}
