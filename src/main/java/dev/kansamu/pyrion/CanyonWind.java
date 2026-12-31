package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

import static dev.kansamu.pyrion.Horizons.put;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Wind-scoured benches, with short emberthorns in the lee of the rock. */
final class CanyonWind {
    private CanyonWind() {}

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos, int[] heights) {
        long seed = world.getSeed();
        long key = RootWalk.siteKey(seed ^ 0x3e17aL, chunk.x, chunk.z);
        boolean hasSpire = (key & 3) == 0 && needles(world, chunk, pos, heights, key);
        boolean shrub = false;
        for (int i = 0; i < 256; i++) {
            int h = heights[i];
            if (h < 66 || h > 91 || CanyonWeathering.drop(heights, i) > 1) continue;
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            double wind = ForestFloor.noise(seed ^ 0x6557L, x, z, 21);
            double grit = ForestFloor.noise(seed ^ 0x35e1L, x + 4 * wind, z * 1.4, 5);
            double patch = .63 * wind + .51 * grit - .26 * fade(h, 81, 92);
            if (patch < .18 || !bench(x, z, h) || !world.isEmptyBlock(pos.set(x, h + 1, z))) continue;
            var soil = world.getBlockState(pos.set(x, h, z));
            if (!CanyonWeathering.dryRock(soil) || soil.is(Blocks.YELLOW_TERRACOTTA)) continue;
            long fleck = RootWalk.siteKey(seed ^ 0xb7c3L, x, z);
            if (!hasSpire && !shrub && patch > .51 && (fleck & 15) == 0
                    && (i & 15) >= 2 && (i & 15) <= 13 && (i >> 4) >= 2 && (i >> 4) <= 13) {
                shrub = thorn(world, new BlockPos(x, h + 1, z), fleck);
                if (shrub) continue;
            }
            if (patch > .53) {
                put(world, pos, x, h, z, grit > .54 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT);
            } else if (grit > .31 && patch > .33) {
                put(world, pos, x, h, z, Blocks.BROWN_TERRACOTTA);
            }
            if ((fleck & 255) < 118 * patch) {
                Block plant = patch > .63 ? Blocks.SHORT_GRASS
                        : grit > .07 ? HorizonMaterials.SUN_SPIKE.get() : Blocks.DEAD_BUSH;
                CanyonWeathering.sprout(world, pos.set(x, h + 1, z), plant);
            }
        }
    }

    private static boolean bench(int x, int z, int h) {
        double river = ThermalCanyon.creek(z);
        if (Math.abs(x - river) < 22 || !CanyonWeathering.open(x, z)
                || Math.abs(x + 824) <= 20 && Math.abs(z - 1976) <= 20
                || ThermalCanyon.bankMoisture(x, z, h) != 0) return false;
        var cut = CanyonValleys.section(x, z, river);
        return cut == null || cut.edge() > 2;
    }

    // One low, windblown crown. Only leaves connected to the log can survive.
    private static boolean thorn(WorldGenLevel world, BlockPos base, long key) {
        var tree = HorizonTrees.Species.EMBERTHORN;
        var parts = new HashMap<BlockPos, BlockState>();
        var crown = new HashSet<BlockPos>();
        parts.put(base, tree.log.get().defaultBlockState());
        var tip = base.above();
        crown.add(tip);
        for (var dir : Direction.Plane.HORIZONTAL) {
            var side = tip.relative(dir);
            if (!bench(side.getX(), side.getZ(), base.getY() - 1) || !world.isEmptyBlock(side)
                    || !world.isEmptyBlock(side.below())) return false;
            crown.add(side);
            if ((key & 256) != 0) crown.add(side.below());
            key >>>= 1;
        }
        HorizonTrees.attachLeaves(world, parts, crown, tree.leaves.get().defaultBlockState(), BlockState::isAir);
        if (parts.size() < 5 || !parts.containsKey(tip)) return false;
        parts.forEach((p, state) -> world.setBlock(p, state, Block.UPDATE_CLIENTS));
        return true;
    }

    // Local wind coordinates. Even the longest spur has a full block of clearance inside its own chunk.
    static int index(long key, int u, int v) {
        int cx = 7 + (int) (key >>> 4 & 1), cz = 7 + (int) (key >>> 5 & 1);
        return cx + 16 * cz + switch ((int) (key >>> 6 & 3)) {
            case 0 -> u + 16 * v;
            case 1 -> -v + 16 * u;
            case 2 -> -u - 16 * v;
            default -> v - 16 * u;
        };
    }

    static int rise(long key, int u, int v) {
        double bend = .18 + .08 * (key >>> 14 & 3);
        double main = Math.hypot((u + 2 + bend * (v + 1)) / 2.2, (v + 1) / 2.85);
        double lee = Math.hypot((u - 3 - .26 * v) / 1.78, (v - (key >>> 16 & 1)) / 2.58);
        double stub = Math.hypot((u - 1 + .33 * (v + 4)) / 1.7, (v + 4) / 1.55);
        return Math.max(peak(main, 10 + (int) (key >>> 10 & 3)),
                Math.max(peak(lee, 6 + (int) (key >>> 12 & 3)), peak(stub, 3 + (int) (key >>> 18 & 3))));
    }

    private static int peak(double r, int height) {
        return r >= 1 ? 0 : 1 + (int) ((height - 1) * (1 - r * r) * (1 - .18 * r));
    }

    static boolean trace(int u, int v) {
        return v == 2 && u == -2 || v == 3 && u >= -2 && u <= 0 || v == 4 && u == 0 || v == 5 && u == 1;
    }

    static boolean clear(WorldGenLevel world, BlockPos.MutableBlockPos pos, int rise) {
        int x = pos.getX(), h = pos.getY(), z = pos.getZ();
        var rock = world.getBlockState(pos);
        if (!CanyonWeathering.dryRock(rock) && !rock.is(Pyrion.CINDER_BRECCIA.get())) return false;
        pos.set(x, h - 1, z);
        if (!world.getBlockState(pos).isFaceSturdy(world, pos, Direction.UP)) return false;
        for (int y = 1; y <= Math.max(3, rise); y++) {
            if (!world.isEmptyBlock(pos.set(x, h + y, z))) return false;
        }
        return true;
    }

    private static boolean needles(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos,
                                   int[] heights, long key) {
        int mid = heights[index(key, 0, 0)];
        if (mid < 71 || mid > 119) return false;
        // Reject the whole group, including the curved trail, before writing anything.
        for (int v = -6; v <= 6; v++) for (int u = -6; u <= 6; u++) {
            int rise = rise(key, u, v);
            if (rise == 0 && !trace(u, v)) continue;
            int i = index(key, u, v), x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4), h = heights[i];
            if (Math.abs(h - mid) > 3 || !bench(x, z, h) || !clear(world, pos.set(x, h, z), rise)) return false;
            if (trace(u, v) && v > 2) {
                int previous = v == 3 && u > -2 ? index(key, u - 1, v) : index(key, Math.min(u, 0), v - 1);
                if (Math.abs(h - heights[previous]) > 1) return false;
            }
        }
        for (int v = -6; v <= 6; v++) for (int u = -6; u <= 6; u++) {
            int rise = rise(key, u, v);
            if (rise == 0 && !trace(u, v)) continue;
            int i = index(key, u, v), x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4), h = heights[i];
            if (rise > 0) {
                for (int dy = 1; dy <= rise; dy++) {
                    put(world, pos, x, h + dy, z, layer(rise, dy, h + dy - mid, u));
                }
            } else if (v == 2) {
                var axis = (key & 64) == 0 ? Direction.Axis.X : Direction.Axis.Z;
                var log = HorizonTrees.Species.EMBERTHORN.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
                world.setBlock(pos.set(x, h + 1, z), log, Block.UPDATE_CLIENTS);
            } else if (u != -1) {
                put(world, pos, x, h, z, u == 0 ? Blocks.ORANGE_TERRACOTTA : Blocks.YELLOW_TERRACOTTA);
                if (u == -2 || v == 4) CanyonWeathering.sprout(world, pos.set(x, h + 1, z), HorizonMaterials.SUN_SPIKE.get());
            }
        }
        return true;
    }

    static Block layer(int rise, int dy, int datum, int u) {
        if (dy == rise) return Pyrion.CINDER_BRECCIA.get();
        if (rise >= 6 && dy == rise - 1) return Blocks.WHITE_TERRACOTTA;
        if (rise >= 6 && dy == rise - 2) return Blocks.YELLOW_TERRACOTTA;
        if (datum == 3 + Math.floorDiv(u, 3)) return Blocks.BASALT;
        return datum == 5 ? Blocks.ORANGE_TERRACOTTA : HorizonMaterials.RED_SHALE.get();
    }
}
