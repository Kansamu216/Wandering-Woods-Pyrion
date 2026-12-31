package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

import static dev.kansamu.pyrion.HorizonTrees.Species.SNOWCEDAR;

/** A wild, wind-trained cedar. The leader bends twice above a clear lower bole. */
final class SovaSnowCedar {
    private SovaSnowCedar() {}

    static void place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos cursor) {
        long key = RootWalk.siteKey(world.getSeed() ^ 0x47ceL, chunk.x, chunk.z);
        if ((key & 7) > 5 || Math.abs(chunk.getMiddleBlockX() + 1976) < 48
                && Math.abs(chunk.getMiddleBlockZ() - 2072) < 48) return;
        // The longer eastern boughs have six cells of clearance even at the last anchor.
        for (int t = 0; t < 4; t++) {
            int x = chunk.getBlockX(5 + (int) (key >>> (3 + 4 * t) & 3));
            int z = chunk.getBlockZ(6 + (int) (key >>> (5 + 4 * t) & 3));
            int y = SovaUplands.ground(world, cursor, x, z);
            if (y < 68 || y > 132 || y + 28 >= world.getMaxBuildHeight()) continue;
            var foot = new BlockPos(x, y + 1, z);
            if (!shelf(world, cursor, foot)) continue;
            var parts = plan(world, chunk, foot, key);
            if (parts.isEmpty()) continue;
            parts.forEach((p, state) -> world.setBlock(p, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
            // Accumulate only on exposed leaf shelves. Never cap a bare cut end.
            for (var entry : parts.entrySet()) {
                var p = entry.getKey();
                if (!entry.getValue().is(SNOWCEDAR.leaves.get()) || parts.containsKey(p.above())
                        || !world.isEmptyBlock(p.above()) || !world.ensureCanWrite(p.above())) continue;
                long dust = RootWalk.siteKey(key ^ p.getY(), p.getX(), p.getZ());
                // Break up long snow bars and leave the underside of overlapping boughs dark.
                if (parts.containsKey(p.above(2)) || (dust & 7) < (p.getX() < x + 2 ? 3 : 2)) continue;
                int layers = 1 + (int) (dust >>> 3 & 3);
                if (entry.getValue().getValue(LeavesBlock.DISTANCE) >= 3) layers = Math.min(2, layers);
                SovaUplands.snow(world, cursor, p.getX(), p.getY(), p.getZ(), layers);
            }
            return;
        }
    }

    private static boolean shelf(WorldGenLevel world, BlockPos.MutableBlockPos cursor, BlockPos foot) {
        var ground = world.getBlockState(foot.below());
        if (!ground.is(Blocks.SNOW_BLOCK) && !ground.is(Blocks.PODZOL) && !ground.is(Blocks.MOSS_BLOCK)) return false;
        var under = world.getBlockState(foot.below(2));
        if (!under.is(Pyrion.FROST_GNEISS.get()) && !under.is(Blocks.DIRT)
                && !under.is(Blocks.SNOW_BLOCK) && !under.is(Blocks.ANDESITE)) return false;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int x = foot.getX() + dx, z = foot.getZ() + dz;
            int h = SovaUplands.ground(world, cursor, x, z);
            if (Math.abs(h + 1 - foot.getY()) > 1 || HorizonFringe.protectedSite(x, z)) return false;
            var soil = world.getBlockState(cursor.set(x, h, z));
            if (!soil.is(Blocks.SNOW_BLOCK) && !soil.is(Blocks.MOSS_BLOCK) && !soil.is(Blocks.PODZOL)
                    && !soil.is(Pyrion.FROST_GNEISS.get()) && !soil.is(Pyrion.FROST_SCREE.get())
                    && !soil.is(Blocks.ANDESITE)) return false;
        }
        return true;
    }

    static Map<BlockPos, BlockState> plan(WorldGenLevel world, ChunkPos chunk, BlockPos foot, long key) {
        int height = 21 + (int) (key >>> 19 & 3);
        var wood = new LinkedHashMap<BlockPos, BlockState>();
        var leaves = new LinkedHashSet<BlockPos>();
        var log = SNOWCEDAR.log.get().defaultBlockState();
        int lean = 0;
        for (int h = 0; h < height; h++) {
            var stem = foot.offset(lean, h, 0);
            wood.put(stem, log);
            if (h == height - 9 || h == height - 4) {
                lean++;
                stem = stem.east();
                wood.put(stem, log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            int depth = height - h;
            if (depth <= 5) {
                for (var d : Direction.Plane.HORIZONTAL) leaves.add(stem.relative(d));
                if (depth >= 3) {
                    leaves.add(stem.west().south());
                    leaves.add(stem.west().north());
                    leaves.add(stem.east().east());
                }
            } else if (depth <= 14) {
                // Carry needles around the exposed elbows between successive whorls.
                leaves.add(stem.north());
                leaves.add(stem.south());
                leaves.add(stem.east());
            }
            if (h < 6 || depth < 3 || depth % 3 != 0) continue;
            long ring = RootWalk.siteKey(key, h, depth);
            int span = Math.min(4, 1 + depth / 4);
            for (var d : Direction.Plane.HORIZONTAL) {
                int length = switch (d) {
                    case EAST -> Math.min(6 - lean, span + 1 + (int) (ring & 1));
                    case WEST -> Math.max(1, span - 1 - (int) (ring >>> 1 & 1));
                    default -> Math.max(1, span - (int) (ring >>> d.ordinal() & 1));
                };
                // Stagger the pairs and split one side of the long bough into a hanging fan.
                int drop = d != Direction.EAST && depth > 3 && depth != 9
                        ? (int) (ring >>> (8 + d.ordinal()) & 1) : 0;
                var fan = (ring & 32) == 0 ? d.getClockWise() : d.getCounterClockWise();
                var axis = log.setValue(RotatedPillarBlock.AXIS, d.getAxis());
                for (int i = 1; i <= length; i++) {
                    var p = stem.below(drop).relative(d, i);
                    if (i <= length - 2) wood.putIfAbsent(p, axis);
                    // The last spray falls away from a thick shoulder, without a vertical hook.
                    if (length >= 3 && i == length) {
                        leaves.add(p.below());
                        continue;
                    }
                    leaves.add(p);
                    if (length >= 3 && i == length - 1) {
                        leaves.add(p.below());
                        leaves.add(p.below().relative(fan));
                    }
                    if (length >= 4 && i <= length - 2) {
                        leaves.add(p.below());
                        leaves.add(p.above().relative(fan));
                    }
                    if (i < length) {
                        leaves.add(p.relative(d.getClockWise()));
                        leaves.add(p.relative(d.getCounterClockWise()));
                        if (i <= length - 2) leaves.add(p.above());
                        if (length >= 4 && i >= 2) {
                            leaves.add(p.relative(fan, 2));
                            if (i == length - 1) leaves.add(p.relative(fan, 2).below());
                        }
                    }
                }
            }
        }
        var leader = foot.offset(lean, height, 0);
        leaves.add(leader);
        leaves.add(leader.east());
        leaves.add((key & 32) == 0 ? leader.north() : leader.south());
        leaves.add(leader.above());
        leaves.removeAll(wood.keySet());
        for (var p : wood.keySet()) {
            if (!chunk.equals(new ChunkPos(p)) || world.isOutsideBuildHeight(p) || !world.ensureCanWrite(p)) return Map.of();
            var state = world.getBlockState(p);
            if (!state.isAir() && !(p.equals(foot) && state.is(Blocks.SNOW))) return Map.of();
        }
        for (var p : leaves) if (!chunk.equals(new ChunkPos(p))) return Map.of();
        int expected = wood.size() + leaves.size();
        HorizonTrees.attachLeaves(world, wood, leaves, SNOWCEDAR.leaves.get().defaultBlockState(), BlockState::isAir);
        return wood.size() == expected ? wood : Map.of();
    }
}
