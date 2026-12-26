package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A single pale mineral rib captured in the roots above the first stretch of road. */
final class GroveArch {
    static final int Z = chooseRow();
    static final int X = HighwoodPlan.roadX(Z);
    static final int Y = HighwoodPlan.pathY(Z);

    private GroveArch() {}

    // Keep the arch centred on the road, with a full canopy inside one decorating chunk.
    private static int chooseRow() {
        int preferred = HighwoodPlan.ARRIVAL.getZ() + 26;
        for (int radius = 0; radius <= 10; radius++) {
            for (int z : new int[]{preferred - radius, preferred + radius}) {
                int x = HighwoodPlan.roadX(z);
                if (z < ResinBend.START - 6 && ResinBend.inset(x, 4, 7) == x
                        && ResinBend.inset(z, 3, 3) == z) return z;
            }
        }
        return preferred;
    }

    static BlockPos point(int east, int up, int south) {
        return new BlockPos(X + east, Y + up, Z + south);
    }

    static boolean place(WorldGenLevel world, ChunkPos chunk) {
        if (chunk.x != X >> 4 || chunk.z != Z >> 4) return false;
        var parts = new LinkedHashMap<BlockPos, BlockState>();
        var stone = Blocks.CALCITE.defaultBlockState();
        var base = Blocks.TUFF.defaultBlockState();
        var bark = WorkshopTrees.BANNERFIG.log.get().defaultBlockState();
        var limb = bark.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int side : new int[]{-1, 1}) {
            for (int z = -1; z <= 1; z++) {
                int height = z == 0 ? 4 : (z == side ? 3 : 1);
                for (int y = -1; y <= height; y++) {
                    parts.put(point(side * 4, y, z), y <= 0 ? base : stone);
                }
            }
            for (int y = 4; y <= 5; y++) parts.put(point(side * 3, y, 0), stone);
            parts.put(point(side * 2, 5, 0), stone);
            parts.put(point(side * 2, 6, 0), stone);
        }
        for (int x = -1; x <= 1; x++) parts.put(point(x, 6, 0), stone);
        // Roots wrap around the eastern pier. Leave the west side open to the sky.
        for (int y = -1; y <= 8; y++) parts.put(point(5, y, 0), bark);
        for (int z = -3; z <= 3; z++) {
            for (int y = -1; y <= 3 - Math.abs(z); y++) parts.put(point(5, y, z), bark);
        }
        for (int x = 1; x <= 5; x++) parts.put(point(x, 7, 0), limb);
        parts.put(point(4, 6, 0), bark);
        parts.put(point(4, 5, 0), bark);
        parts.put(point(-4, 0, -1), Pyrion.TRAIL_POST.get().defaultBlockState());
        parts.put(point(-3, 0, -1), base);
        parts.put(point(-3, 1, -1), Blocks.LANTERN.defaultBlockState());
        // Sink exposed feet into the bank, including the lamp pedestal on the approach.
        for (var foot : java.util.List.copyOf(parts.keySet())) {
            if (foot.getY() > Y || parts.containsKey(foot.below())) continue;
            var support = foot.below();
            if (!chunk.equals(new ChunkPos(support))) return false;
            for (int depth = 0; depth < 12; depth++) {
                if (world.getBlockState(support).isCollisionShapeFullBlock(world, support)) break;
                if (!FerryTrail.canClear(world, support)) return false;
                parts.put(support, foot.getX() == X + 5 ? bark : base);
                support = support.below();
            }
            if (!world.getBlockState(support).isCollisionShapeFullBlock(world, support)) return false;
        }
        for (var p : parts.keySet()) {
            if (!chunk.equals(new ChunkPos(p)) || !world.ensureCanWrite(p) || !FerryTrail.canClear(world, p)) return false;
        }
        parts.forEach((p, state) -> world.setBlock(p, state, 2));
        var leaf = WorkshopTrees.BANNERFIG.leaves.get().defaultBlockState();
        for (int x = -1; x <= 7; x++) {
            for (int z = -3; z <= 3; z++) {
                int edge = Math.max(0, Math.max(1 - x, x - 5)) + Math.abs(z);
                if (edge > 3) continue;
                for (int y = 7; y <= 9 - edge / 2; y++) {
                    var p = point(x, y, z);
                    if (!chunk.equals(new ChunkPos(p)) || !world.ensureCanWrite(p) || !world.isEmptyBlock(p)) continue;
                    int reach = edge + y - 7;
                    if (reach > 0) world.setBlock(p, leaf.setValue(LeavesBlock.DISTANCE, reach), 2);
                }
            }
        }
        ApricotBracket.attach(world, point(5, 3, 0), Direction.NORTH);
        ApricotBracket.attach(world, point(5, 4, 0), Direction.EAST);
        FigBough.extend(world, point(3, 7, 0), Direction.NORTH, 2);
        FigBough.extend(world, point(5, 7, 0), Direction.EAST, 2);
        FigBough.extend(world, point(4, 7, 0), Direction.SOUTH, 2);
        return true;
    }
}
