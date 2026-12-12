package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;

/** East fork to the north lip of the first root pit. Coordinates refer to feet. */
final class QuarryTrail {
    static final ChunkPos PIT = new ChunkPos(6, 12);
    static final int X = PIT.getMiddleBlockX(), Z = PIT.getMiddleBlockZ();
    static final int HEIGHT = 79;
    static final int MOUTH = Z + RootPitLayout.MIN_Z;
    static final int FORK = 104;
    private static final int TURN = MOUTH - 12;

    private QuarryTrail() {}

    static int x(int z) {
        double bend = WoodlandAtlas.fade(z, FORK, TURN);
        return (int) Math.round(Mth.lerp(bend, (double) HighwoodPlan.roadX(FORK), X));
    }

    // The first flat rows follow the main road grade before the two trails separate.
    static int y(int z) {
        if (z <= FORK + 5) return HighwoodPlan.pathY(z);
        return (int) Math.round(Mth.lerp(WoodlandAtlas.fade(z, FORK + 5, TURN),
                (double) HighwoodPlan.pathY(FORK + 5), HEIGHT));
    }

    static boolean near(int x, int z, int radius) {
        if (Math.abs(x - X) <= 22 + radius && Math.abs(z - Z) <= 22 + radius) return true;
        if (z < FORK - radius || z > MOUTH + radius || x > X + radius) return false;
        int row = Math.clamp(z, FORK, MOUTH);
        return x >= x(row) - radius && x <= x(row + 1) + radius;
    }

    static double grade(int x, int z, double surface) {
        if (z < FORK + 6 || z > Z + 54 || x < -25 || x > X + 54) return surface;
        double rim = Math.max(Math.abs(x - X), Math.abs(z - Z));
        if (z < MOUTH) {
            double reach = 1 - WoodlandAtlas.fade(Math.abs(x - x(z)), 9, 34);
            double start = WoodlandAtlas.fade(z, FORK + 6, FORK + 20);
            double clear = WoodlandAtlas.fade(Math.abs(x - HighwoodPlan.roadX(z)), 6, 18);
            surface = Mth.lerp(reach * start * clear, surface, y(z) - .5);
        }
        return Mth.lerp(WoodlandAtlas.fade(rim, 26, 54), HEIGHT - .5, surface);
    }

    static BlockPos sign(int z) {
        return new BlockPos(x(z) + 5, y(z), z);
    }

    static boolean place(WorldGenLevel world, ChunkPos chunk) {
        if (chunk.getMaxBlockZ() < FORK || chunk.getMinBlockZ() >= MOUTH) return false;
        boolean changed = false;
        for (int z = Math.max(chunk.getMinBlockZ(), FORK); z <= Math.min(chunk.getMaxBlockZ(), MOUTH - 1); z++) {
            int first = x(z), last = x(z + 1);
            int left = Math.max(chunk.getMinBlockX(), first - 1);
            int right = Math.min(chunk.getMaxBlockX(), last + 1);
            for (int x = left; x <= right; x++) {
                if (HighwoodPlan.onRoad(x, z, 1)) continue;
                changed |= FerryTrail.pave(world, new BlockPos(x, y(z), z), x - first);
            }
            if (z != FORK + 3 && z != TURN && z != MOUTH - 4) continue;
            var base = sign(z);
            if (!chunk.equals(new ChunkPos(base)) || !FerryTrail.pave(world, base, 0)) continue;
            world.setBlock(base, Blocks.CALCITE.defaultBlockState(), 2);
            world.setBlock(base.above(), Pyrion.SPUR_POST.get().defaultBlockState(), 2);
            world.setBlock(base.above(2), Blocks.LANTERN.defaultBlockState(), 2);
            changed = true;
        }
        return changed;
    }
}
