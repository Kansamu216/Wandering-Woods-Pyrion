package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** An ice fluke on the low shelf, confined to a single chunk. */
final class SovaCarvings {
    private SovaCarvings() {}

    static final int X = -1592, Z = 2136;

    static boolean place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos cursor) {
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        if (x != X || z != Z) return false;
        int y = SovaUplands.ground(world, cursor, x, z);
        if (y < 67 || y + 26 >= world.getMaxBuildHeight()) return false;
        var base = new BlockPos(x, y, z);
        var cells = plan();
        var blocks = new HashMap<BlockPos, Block>();
        // Follow the snow at the curve of the tail. No clearing or levelling.
        for (var entry : cells.entrySet()) {
            var local = entry.getKey();
            var p = base.offset(local);
            if (!chunk.equals(new ChunkPos(p)) || !world.ensureCanWrite(p)
                    || HorizonFringe.protectedSite(p.getX(), p.getZ()) || ArenaBoundary.contains(p)
                    || RegionMap.at(p.getX(), p.getZ()) != RegionMap.Region.SOVA) return false;
            int floor = SovaUplands.ground(world, cursor, p.getX(), p.getZ());
            if (Math.abs(floor - y) > 5) return false;
            if (local.getY() == 1) {
                if (floor > y + 3 || !footing(world.getBlockState(cursor.set(p.getX(), floor, p.getZ())))
                        || !world.getBlockState(cursor.move(Direction.DOWN)).isFaceSturdy(world, cursor, Direction.UP)) return false;
                for (int h = floor + 1; h < p.getY(); h++) blocks.put(p.atY(h), Blocks.BLUE_ICE);
            }
            if (p.getY() <= floor) {
                if (local.getY() > 3 || !footing(world.getBlockState(p))) return false;
            } else blocks.put(p, entry.getValue());
        }
        for (var p : blocks.keySet()) {
            var state = world.getBlockState(p);
            if (!state.isAir() && !state.is(Blocks.SNOW)) return false;
        }
        blocks.forEach((p,b) -> world.setBlock(p, b.defaultBlockState(), Block.UPDATE_CLIENTS));
        return true;
    }

    private static boolean footing(BlockState s) {
        return s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE)
                || s.is(Pyrion.FROST_GNEISS.get()) || s.is(Pyrion.BANDED_ICE.get()) || s.is(Blocks.ANDESITE);
    }

    static Map<BlockPos, Block> plan() {
        var cells = new HashMap<BlockPos, Block>();
        fluke(cells);
        return cells;
    }

    private static void fluke(Map<BlockPos, Block> cells) {
        // Diagonal span. The peduncle curves towards the viewer before dividing at the notch.
        int[] radius = {0,6,6,5,5,5,4,4,4,4,4,5,6,8,10,11,12,13,13,13,13,13};
        int[] cleft = {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,2,4,7,9,11,12,13};
        for (int y = 1; y < radius.length; y++) {
            int turn = y < 11 ? 5 - y : Math.min(-2, y - 15);
            int thick = y <= 4 ? 4 : y < 10 ? 3 : 2;
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
                int u = Math.abs(x + z), v = x - z;
                int offset = turn + (y >= 11 ? u / 4 : 0);
                if (u > radius[y] || u < cleft[y] || Math.abs(v - offset) > thick
                        || y < 11 && u == radius[y] && Math.abs(v - offset) > 1) continue;
                Block ice = v < offset ? Blocks.BLUE_ICE : Blocks.PACKED_ICE;
                if (y >= 14 && (y == radius.length - 1 || u < cleft[y+1])) ice = Blocks.SNOW_BLOCK;
                else if (u == radius[y] || y > 10 && u == y-9) ice = Pyrion.BANDED_ICE.get();
                cells.put(new BlockPos(x, y, z), ice);
            }
        }
    }
}
