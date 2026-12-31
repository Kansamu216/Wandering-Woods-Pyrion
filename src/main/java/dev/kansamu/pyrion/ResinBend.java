package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The first fork. Its inner edge rejoins the ferry trail on both ends. */
final class ResinBend {
    private static final int WEST = 4, EAST = 6, DEPTH = 4;
    static final int MID = inset(HighwoodPlan.ARRIVAL.getZ() + 56, DEPTH, DEPTH);
    static final int START = MID - 16;
    static final int END = MID + 20;
    private static final int OUTER = inset(HighwoodPlan.roadX(MID) + 22, WEST, EAST);

    private ResinBend() {}

    // Keep the entire hollow in its owner chunk, even when the road crosses zero.
    static int inset(int coordinate, int before, int after) {
        int local = Math.floorMod(coordinate, 16);
        return coordinate - local + Math.clamp(local, before, 15 - after);
    }

    static int x(int z) {
        int road = HighwoodPlan.roadX(z);
        double turn = WoodlandAtlas.fade(z, START, MID - 4) * (1 - WoodlandAtlas.fade(z, MID + 4, END));
        return road + (int) Math.round((OUTER - road) * turn);
    }

    static boolean near(int x, int z, int margin) {
        if (z < START - margin || z > END + margin) return false;
        int row = Math.clamp(z, START, END);
        int centre = x(row);
        int next = x(Math.min(row + 1, END));
        return x >= Math.min(centre, next) - margin && x <= Math.max(centre, next) + margin;
    }

    static BlockPos site(int east, int south) {
        return new BlockPos(OUTER + east, HighwoodPlan.pathY(MID), MID + south);
    }

    static BlockPos post(int z, int side) {
        return new BlockPos(HighwoodPlan.roadX(z) + side * 4, HighwoodPlan.pathY(z), z);
    }

    static boolean place(WorldGenLevel level, ChunkPos chunk) {
        if (chunk.getMaxBlockZ() < START - 3 || chunk.getMinBlockZ() > END + 3) return false;
        boolean placed = false;
        for (int z = Math.max(START, chunk.getMinBlockZ()); z <= Math.min(END, chunk.getMaxBlockZ()); z++) {
            int here = x(z), next = x(z + 1);
            int left = Math.max(chunk.getMinBlockX(), Math.min(here, next) - 1);
            int right = Math.min(chunk.getMaxBlockX(), Math.max(here, next) + 1);
            for (int x = left; x <= right; x++) {
                if (HighwoodPlan.onRoad(x, z, 1)) continue;
                var feet = new BlockPos(x, HighwoodPlan.pathY(z), z);
                if (Math.abs(z - MID) > DEPTH + 1 && QuarryTrail.keepBank(level, feet, here, next)) continue;
                placed |= FerryTrail.pave(level, feet, x - here);
            }
        }
        for (int z : new int[]{START - 2, END + 2}) {
            for (int side : new int[]{-1, 1}) {
                var base = post(z, side);
                if (!chunk.equals(new ChunkPos(base))) continue;
                if (!FerryTrail.pave(level, base, 0)) continue;
                var marker = side > 0 ? Pyrion.SPUR_POST.get() : Pyrion.TRAIL_POST.get();
                level.setBlock(base, WorkshopTrees.BANNERFIG.log.get().defaultBlockState(), 2);
                level.setBlock(base.above(), marker.defaultBlockState(), 2);
                if (side > 0) level.setBlock(base.above(2), Blocks.LANTERN.defaultBlockState(), 2);
                placed = true;
            }
        }
        if (chunk.equals(new ChunkPos(site(0, 0)))) placed |= hollow(level, chunk);
        return placed;
    }

    private static boolean needsFloor(int east, int south) {
        return Math.abs(east) > 1 && (east >= -2 || Math.abs(south) <= 2);
    }

    private static boolean hollow(WorldGenLevel level, ChunkPos chunk) {
        var center = site(0, 0);
        // Check the approaches, both knot supports and the full beam before changing the shelf.
        for (int east = -WEST; east <= EAST; east++) {
            for (int south = -DEPTH; south <= DEPTH; south++) {
                var foot = center.offset(east, 0, south);
                if (!chunk.equals(new ChunkPos(foot)) || !level.ensureCanWrite(foot.above(8))) return false;
                if (Math.abs(east) <= 1) {
                    if (!level.getBlockState(foot.below()).isCollisionShapeFullBlock(level, foot.below())) return false;
                    for (int i = 0; i <= 2; i++) if (!level.isEmptyBlock(foot.above(i))) return false;
                } else if (needsFloor(east, south) && !FerryTrail.canPave(level, foot)) return false;
                if (east >= 0 && east <= 5 && south == 0 && !FerryTrail.canClear(level, foot.above(5))) return false;
                if (east == 4 && Math.abs(south) <= 3 || east == 3 && Math.abs(south) >= 2 && Math.abs(south) <= 3) {
                    int top = east == 4 ? 7 - Math.abs(south) : 3;
                    for (int i = 3; i <= top; i++) if (!FerryTrail.canClear(level, foot.above(i))) return false;
                }
            }
        }
        for (int east = -WEST; east <= EAST; east++) {
            for (int south = -DEPTH; south <= DEPTH; south++) {
                if (!needsFloor(east, south)) continue;
                var p = center.offset(east, 0, south);
                if (!FerryTrail.pave(level, p, 0)) return false;
                if (east == 2 || east == 3) level.setBlock(p.below(), WorkshopTrees.BANNERFIG.planks.get().defaultBlockState(), 2);
            }
        }
        var trunk = WorkshopTrees.BANNERFIG.log.get().defaultBlockState();
        for (int south = -3; south <= 3; south++) {
            int height = 7 - Math.abs(south);
            for (int y = -1; y <= height; y++) level.setBlock(site(4, south).above(y), trunk, 2);
            if (Math.abs(south) >= 2) {
                for (int y = 0; y <= 3; y++) level.setBlock(site(3, south).above(y), trunk, 2);
                level.setBlock(site(2, south), trunk, 2);
            }
        }
        for (int east = 0; east <= 5; east++) {
            level.setBlock(site(east, 0).above(5), trunk.setValue(
                    net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X), 2);
        }
        for (int east = -3; east <= 6; east++) {
            for (int south = -4; south <= 4; south++) {
                int distance = Math.abs(south) + Math.max(0, Math.max(-east, east - 5));
                int top = 8 - distance / 2;
                for (int y = 5; y <= top; y++) {
                    var p = site(east, south).above(y);
                    int reach = distance + y - 5;
                    if (reach > 6 || reach == 0 || !level.isEmptyBlock(p)) continue;
                    BlockState leaves = WorkshopTrees.BANNERFIG.leaves.get().defaultBlockState()
                            .setValue(LeavesBlock.DISTANCE, reach);
                    level.setBlock(p, leaves, 2);
                }
            }
        }
        for (int south : new int[]{-1, 1}) SapKnot.attach(level, site(3, south).above(), Direction.WEST);
        level.setBlock(site(3, 0), RainCache.state(Direction.WEST, 0, true), 2);
        for (int south = -2; south <= 2; south++) {
            var p = site(-3, south);
            level.setBlock(p.below(), Blocks.TUFF.defaultBlockState(), 2);
            level.setBlock(p, (Math.abs(south) == 1 ? Pyrion.RING_ORE.get() : Blocks.CALCITE).defaultBlockState(), 2);
            if (south == 0) level.setBlock(p.above(), Blocks.CALCITE.defaultBlockState(), 2);
        }
        ApricotBracket.attach(level, site(3, -2).above(2), Direction.WEST);
        ApricotBracket.attach(level, site(3, 3).above(), Direction.WEST);
        FigBough.extend(level, site(2, 0).above(5), Direction.NORTH, 3);
        FigBough.extend(level, site(3, 0).above(5), Direction.SOUTH, 2);
        FigBough.extend(level, site(0, 0).above(5), Direction.WEST, 2);
        return true;
    }
}
