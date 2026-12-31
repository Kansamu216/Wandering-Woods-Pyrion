package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** One seated guardian on the west shoulder. All three possible seats belong to the same chunk. */
final class CanyonKeeper {
    private CanyonKeeper() {}

    private static final int X = -875, Z = 1896;

    // Horizontal slices from crown down. Each string runs from the buried back to the east face.
    // Strings start at the centreline and mirror out to each elbow. Dots preserve negative space.
    private static final String[][] CARVING = {
            {"...RR....", "...R....."}, // hood
            {"..SRRO...", "..SRR....", "...R....."},
            {".SSROY...", "..SRRO...", "..SRR....", "...R....."},
            {".SSSBOY..", "..SSBO...", "..SSRO...", "..SRR...."},
            {".SSSTT...", "..SSL....", "..SSBO...", "..SRR...."}, // recessed eyes
            {".SSSTW...", "..SST....", "..SSBB...", "..SRR...."},
            {".SSST....", ".SSSB....", "..SSBO...", ".SSRR....", "..SR....."},
            {"SSSRB....", "SSSBO....", ".SSRRY...", ".SSSRO...", "..SCC....", "...R....."}, // shoulders
            {"SSSCOBB..", "SSSORBB..", "SSSRCO...", ".SSSROO..", ".SSSCCR..", "..SCCR..."},
            {"SSSCBBBBB", "SSSSBBBBC", "SSSRCCCTW", ".SSSSOYT.", "..SSROY..", "..SSSCC.."}, // thumbs and lintel
            {"SSSCCSSL.", "SSSSCSOB.", "SSSSCBBCW", ".SSSSOCTW", "..SSRROY.", "..SSSCC.."},
            {"SSSCCSSL.", "SSSSCSYL.", "SSSSCBBCT", ".SSSSOCTT", ".SSSSRRY.", "..SSCCC.."}, // hearth
            {"SSSCCCCCB", "SSSCCCCCB", "SSSSCCCTT", ".SSSSRCC.", ".SSSRRC..", "..SSCC..."},
            {"SSSSCCCC.", "SSSSCCCB.", "SSSSCCCC.", ".SSSRRCC.", ".SSSSCC..", "..SSC...."}, // buried robe
            {"SSSSSSCC.", "SSSSSSCC.", "SSSSSCCC.", ".SSSSSC..", ".SSSSCC..", "..SSC...."}
    };

    static char voxel(int depth, int y, int side) {
        String[] row = CARVING[CARVING.length - y];
        return Math.abs(side) >= row.length ? '.' : row[Math.abs(side)].charAt(depth + 3);
    }

    private static Block stone(char cell) {
        return switch (cell) {
            case 'C' -> Pyrion.CINDER_BRECCIA.get();
            case 'S' -> HorizonMaterials.RED_SHALE.get();
            case 'R' -> Blocks.RED_TERRACOTTA;
            case 'O' -> Blocks.ORANGE_TERRACOTTA;
            case 'Y' -> Blocks.YELLOW_TERRACOTTA;
            case 'T' -> Blocks.TERRACOTTA;
            case 'W' -> Blocks.WHITE_TERRACOTTA;
            case 'B' -> Blocks.BASALT;
            case 'L' -> Blocks.SHROOMLIGHT;
            default -> throw new IllegalArgumentException("Unknown keeper stone " + cell);
        };
    }

    static void place(WorldGenLevel world, ChunkPos chunk, int[] heights) {
        if (chunk.x != (X >> 4) || chunk.z != (Z >> 4)) return;
        if (trySeat(world, chunk, heights, X, Z)) return;
        if (trySeat(world, chunk, heights, X + 2, Z + 1)) return;
        trySeat(world, chunk, heights, X - 1, Z);
    }

    private static int height(int[] heights, int x, int z) {
        return heights[(x & 15) + 16 * (z & 15)];
    }

    private static boolean trySeat(WorldGenLevel world, ChunkPos chunk, int[] heights, int x, int z) {
        int sill = height(heights, x + 4, z);
        if (sill < 74 || sill > 116 || height(heights, x - 3, z) < sill + 2
                || height(heights, chunk.getMaxBlockX(), z) > sill) return false;
        var pos = new BlockPos.MutableBlockPos();
        for (int side = -5; side <= 5; side++) {
            for (int d = -3; d <= 5; d++) {
                int px = x + d, pz = z + side;
                if ((px >> 4) != chunk.x || (pz >> 4) != chunk.z) return false;
                int h = height(heights, px, pz);
                if (h < sill - 2 || h > sill + (d >= 3 ? 2 : 6)
                        || !CanyonWeathering.open(px, pz) || ThermalCanyon.bankMoisture(px, pz, h) != 0
                        || !clear(world, pos.set(px, h, pz), sill + CARVING.length)) return false;
            }
        }
        // The slope itself hides the hem. Extend only the existing folds down to the rock.
        for (int side = -5; side <= 5; side++) {
            for (int d = -3; d <= 5; d++) {
                int h = height(heights, x + d, z + side);
                for (int y = h + 1; y <= sill + CARVING.length; y++) {
                    char cell = voxel(d, Math.max(1, y - sill), side);
                    if (cell != '.') Horizons.put(world, pos, x + d, y, z + side, stone(cell));
                }
            }
        }
        return true;
    }

    static boolean clear(WorldGenLevel world, BlockPos.MutableBlockPos pos, int top) {
        int x = pos.getX(), h = pos.getY(), z = pos.getZ();
        for (int y = h - 1; y <= h; y++) {
            var base = world.getBlockState(pos.set(x, y, z));
            if (!CanyonWeathering.dryRock(base) && !base.is(Pyrion.CINDER_BRECCIA.get())) return false;
            if (!base.isFaceSturdy(world, pos, Direction.UP)) return false;
        }
        for (int y = h + 1; y <= top; y++) {
            pos.set(x, y, z);
            if (world.isOutsideBuildHeight(pos) || !world.ensureCanWrite(pos) || !world.isEmptyBlock(pos)) return false;
        }
        return true;
    }
}
