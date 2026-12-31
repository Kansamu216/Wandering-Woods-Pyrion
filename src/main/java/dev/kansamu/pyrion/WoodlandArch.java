package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** A cloudcrown root crossing a glade, with a west-facing pocket behind its eastern foot. */
final class WoodlandArch {
    // The eastern terrace between two tree lines. The former site straddled an open fissure.
    static final int X = 312, Z = 391;
    private final BlockPos base;
    private final Map<BlockPos, BlockState> plan = new LinkedHashMap<>();

    private WoodlandArch(BlockPos base) {
        this.base = base;
    }

    static boolean place(WorldGenLevel level, ChunkPos chunk) {
        if (chunk.x != (X >> 4) || chunk.z != (Z >> 4) || level.getLevel().dimension() != GroveTravel.WOODS) return false;
        int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, X, Z);
        for (int y = top - 1; y >= level.getSeaLevel() && y >= top - 56; y--) {
            var pos = new BlockPos(X, y, Z);
            var state = level.getBlockState(pos);
            if (soil(state)) return build(level, pos.above());
            if (!natural(state)) break;
        }
        return false;
    }

    private static boolean soil(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.STONE);
    }

    private static boolean natural(BlockState state) {
        return !state.hasBlockEntity() && state.getFluidState().isEmpty() && (soil(state) || state.isAir()
                || state.is(BlockTags.LEAVES) || state.getBlock() instanceof FanFern
                || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN) || state.is(Blocks.SHORT_GRASS)
                || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.HANGING_ROOTS) || state.is(Blocks.AZALEA)
                || state.is(Blocks.FLOWERING_AZALEA) || state.canBeReplaced());
    }

    static boolean build(WorldGenLevel level, BlockPos base) {
        var arch = new WoodlandArch(base);
        if (!arch.bank(level)) return false;
        arch.roots();
        arch.flowers();
        // Preflight the complete footprint before changing any terrain or cutting a passage.
        for (var pos : arch.plan.keySet()) {
            if (!level.ensureCanWrite(pos)) return false;
            var old = level.getBlockState(pos);
            // Protect trunks even where the new arch would replace them with wood or stone.
            if (old.is(BlockTags.LOGS) || !natural(old)) return false;
        }
        arch.plan.forEach((pos, state) -> {
            if (level.getBlockState(pos) != state) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        });
        return true;
    }

    private void put(int x, int y, int z, Block block) {
        plan.put(base.offset(x, y, z), block.defaultBlockState());
    }

    private boolean bank(WorldGenLevel level) {
        for (int z = -7; z <= 7; z++) {
            for (int x = -7; x <= 7; x++) {
                double radius = Math.hypot(x - 4, (z + 4) * 1.1);
                boolean lane = Math.abs(x) <= (z >= 2 && z <= 5 ? 2 : 1) && z >= -6;
                boolean span = z >= -1 && z <= 2 && x >= -6 && x <= 5;
                boolean toe = Math.hypot(x + 5, z - 1) <= 3.2 || Math.hypot(x - 4, z - 1) <= 2.4;
                if (!lane && !span && !toe && radius > 3.8) continue;
                var foot = base.offset(x, 0, z);
                if (WoodlandClearance.reserved(level, foot) || FigSite.protectedColumn(level, foot.getX(), foot.getZ())
                        || RainUnderstory.resinAccess(level, foot)) return false;
                // Tie the banks into shallow dips. Avoid leaving an overhang on steep uphill edges.
                if (soil(level.getBlockState(foot.above(3)))) return false;
                int floor = -1;
                while (floor >= -6 && !soil(level.getBlockState(foot.above(floor)))) floor--;
                if (floor < -6) return false;
                for (int h = floor + 1; h < -1; h++) put(x, h, z, Blocks.DIRT);
                long key = RootWalk.siteKey(level.getSeed(), foot.getX(), foot.getZ());
                put(x, -1, z, radius < 4 || (key & 3) == 0 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
                int high = span ? 8 : lane ? 4 : 5;
                for (int h = 0; h <= high; h++) put(x, h, z, Blocks.AIR);

                if (radius > 3.8 || x == 1 && z == -2) continue;
                int cap = (int) Math.floor(5.4 - .33 * radius * radius + .22 * x - .6 * (key & 1));
                boolean room = Math.hypot(x - 4, (z + 4) * 1.25) <= 2.1;
                boolean door = x <= 3 && (z == -3 || z == -4);
                int ceiling = room ? 3 : door ? 2 : 0;
                if (door && x == 1) continue;
                cap = Math.max(ceiling, cap);
                for (int h = ceiling; h <= cap; h++) {
                    put(x, h, z, h == cap ? Blocks.MOSS_BLOCK : h == cap - 1 ? Blocks.ROOTED_DIRT
                            : (key & 2) == 0 ? Blocks.TUFF : Pyrion.CREEKSTONE.get());
                }
            }
        }
        return true;
    }

    private void root(int x, int low, int high, int z, Direction.Axis axis) {
        var bark = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
        for (int h = low; h <= high; h++) plan.put(base.offset(x, h, z), bark);
    }

    private void roots() {
        // Two overlapping strands twist past each other at the crown. The thicker foot folds into the den.
        int[] underside = {0, 0, 2, 4, 5, 6, 6, 5, 4, 2, 0, 0};
        int[] crest =     {2, 4, 5, 6, 7, 7, 7, 7, 6, 5, 4, 2};
        for (int x = -6; x <= 5; x++) {
            int i = x + 6;
            var axis = Math.abs(x) >= 4 ? Direction.Axis.Y : Direction.Axis.X;
            root(x, underside[i], crest[i], 0, axis);
            int z = x < -1 ? 1 : -1;
            root(x, underside[i], crest[i] - 1, z, axis);
            if (x == -1 || x == 0) root(x, 6, 6, 1, Direction.Axis.X);
            if (x == -5 || x == -3 || x == 1 || x == 2) put(x, crest[i] + 1, 0, Blocks.MOSS_CARPET);
        }
        root(-5, 0, 2, 2, Direction.Axis.Y);
        root(-5, 0, 1, 3, Direction.Axis.Z);
        root(-6, 0, 0, 3, Direction.Axis.X);
        root(-7, 0, 0, 3, Direction.Axis.X);
        root(-4, 0, 1, -1, Direction.Axis.Z);
        root(-4, 0, 0, -2, Direction.Axis.Z);
        root(4, 0, 2, 1, Direction.Axis.Z);
        root(5, 0, 1, 1, Direction.Axis.X);
        root(5, 0, 0, 2, Direction.Axis.Z);
        root(6, 0, 0, 2, Direction.Axis.X);
        root(3, 3, 4, -2, Direction.Axis.Z);
        root(3, 4, 4, -3, Direction.Axis.Z);
        root(2, 3, 3, -3, Direction.Axis.X);
        root(2, 2, 3, -4, Direction.Axis.Z);
    }

    private void flowers() {
        var leaves = WorkshopTrees.CLOUDCROWN.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int x = -5; x <= -2; x++) {
            int h = x == -5 ? 4 : x == -4 ? 5 : 6;
            plan.put(base.offset(x, h, 1), leaves);
            plan.put(base.offset(x, h, 2), leaves);
        }
        root(-4, 4, 4, 2, Direction.Axis.Z);
        put(-4, 3, 2, Blocks.HANGING_ROOTS);
        put(-2, 4, 0, Blocks.HANGING_ROOTS);
        put(1, 4, 0, Blocks.HANGING_ROOTS);
        put(-4, 0, 3, WorkshopTrees.FAN_FERN.get());
        put(-3, 0, 2, ForestFlora.RAIN_CUP.block.get());
        put(3, 0, 1, Blocks.FERN);
        put(1, 0, -2, ForestFlora.HONEY_CAP.block.get());
        put(4, 0, -5, Blocks.MOSS_BLOCK);
        put(4, 1, -5, ForestFlora.MOTH_LILY.block.get());
        put(5, 0, -4, ForestFlora.RAIN_CUP.block.get());
        put(3, 0, -3, ForestFlora.MOTH_LILY.block.get());
        put(5, 2, -4, Blocks.HANGING_ROOTS);
    }
}
