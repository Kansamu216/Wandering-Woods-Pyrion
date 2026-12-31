package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Low banks of light at changes of direction, after the trail and its verge are finished. */
final class TrailGlow {
    private TrailGlow() {}

    // Signed offsets from the outermost step of the row. Leave long straights dark.
    private record Patch(int z, int offset, ForestFlora focus) {
        Patch(int z, int offset) { this(z, offset, null); }
    }

    private static final List<Patch> PATCHES = List.of(
            // Where the tracks separate, catch both inside edges with a single lily.
            new Patch(ResinBend.START + 5, 2, ForestFlora.MOTH_LILY), new Patch(ResinBend.END - 8, 3),
            new Patch(QuarryTrail.FORK - 4, 2), new Patch(QuarryTrail.FORK + 6, 2, ForestFlora.MOTH_LILY),
            new Patch(QuarryTrail.FORK + 11, -2, ForestFlora.EMBER_TIP),
            new Patch(141, -2), new Patch(166, 3), new Patch(174, 2, ForestFlora.EMBER_TIP),
            // Light the foot of the riser as well as its crest, including the return approach.
            new Patch(183, -2, ForestFlora.MOTH_LILY), new Patch(187, 2, ForestFlora.EMBER_TIP),
            new Patch(194, -2, ForestFlora.MOTH_LILY), new Patch(201, 2, ForestFlora.EMBER_TIP),
            new Patch(207, -3),
            new Patch(243, 3), new Patch(287, -2), new Patch(HighwoodPlan.TRAIL_END - 9, 3));

    record Shoot(BlockPos grade, Block plant) {}

    static boolean place(WorldGenLevel level, ChunkPos chunk) {
        if (chunk.getMaxBlockX() < -32 || chunk.getMinBlockX() > HighwoodPlan.CREEK_X + 32
                || chunk.z < 0 || chunk.getMinBlockZ() >= HighwoodPlan.TRAIL_END
                || level.getLevel().dimension() != GroveTravel.WOODS) return false;
        boolean changed = false;
        for (var shoot : plan(level.getSeed(), chunk)) {
            var pos = shoot.grade();
            if (WoodlandClearance.structure(level, pos)
                    || FigSite.protectedColumn(level, pos.getX(), pos.getZ())) continue;
            changed |= plant(level, shoot);
        }
        return changed;
    }

    // Shape the whole clump before clipping it. A seam must never re-roll a second centre.
    static List<Shoot> plan(long seed, ChunkPos chunk) {
        var shoots = new ArrayList<Shoot>();
        for (var patch : PATCHES) {
            int z = patch.z(), offset = patch.offset();
            if (z + 1 < chunk.getMinBlockZ() || z - 1 > chunk.getMaxBlockZ()) continue;
            long key = RootWalk.siteKey(seed ^ 0x9a73L, offset, z);
            int along = (key & 1) == 0 ? -1 : 1;
            int out = Integer.signum(offset);
            var leaf = Pyrion.CUPLEAF.get();
            var center = patch.focus() != null ? patch.focus().block.get()
                    : (key & 4) != 0 ? ForestFlora.EMBER_TIP.block.get() : leaf;
            add(shoots, chunk, z, offset, center);
            add(shoots, chunk, z + along, offset + ((key & 2) == 0 ? out : 0), leaf);
            if ((key & 8) != 0) add(shoots, chunk, z, offset + out, leaf);
        }
        return shoots;
    }

    private static void add(List<Shoot> shoots, ChunkPos chunk, int z, int offset, Block plant) {
        var row = new TrailVerge.Row(z);
        var road = row.road();
        int edge = offset < 0 ? Math.min(road.first(), road.last()) : Math.max(road.first(), road.last());
        int x = edge + offset;
        if ((x >> 4) != chunk.x || (z >> 4) != chunk.z || row.nearest(x).distance(x) < 2) return;
        if (Math.abs(z - ResinBend.MID) <= 5 && Math.abs(x - ResinBend.site(0, 0).getX()) <= 6) return;
        shoots.add(new Shoot(new BlockPos(x, HighwoodPlan.pathY(z), z), plant));
    }

    private static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.MOSS_CARPET);
    }

    static boolean plant(WorldGenLevel level, Shoot shoot) {
        // Search only the surface within two steps of this row. Never dig through a ledge or water.
        var feet = shoot.grade().above(2);
        if (level.isOutsideBuildHeight(feet.above()) || level.isOutsideBuildHeight(feet.below(5))
                || !level.ensureCanWrite(feet) || !level.ensureCanWrite(feet.below(5))) return false;
        if (!open(level.getBlockState(feet))) return false;
        for (int i = 0; i < 4 && open(level.getBlockState(feet.below())); i++) feet = feet.below();
        if (!level.isEmptyBlock(feet.above())) return false;
        var floor = feet.below();
        if (!TrailGrade.soil(level, floor) && !level.getBlockState(floor).is(Blocks.MOSS_BLOCK)) return false;
        if (RainUnderstory.resinAccess(level, feet)) return false;
        for (var at : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 1, 1))) {
            var state = level.getBlockState(at);
            if (state.hasBlockEntity() || state.getBlock() instanceof RainCache || state.getBlock() instanceof TrailMarker
                    || state.is(Pyrion.ROOT_BLOOM.get()) || state.is(Pyrion.APRICOT_BRACKET.get())) return false;
        }
        var plant = shoot.plant().defaultBlockState();
        return plant.canSurvive(level, feet) && level.setBlock(feet, plant, Block.UPDATE_CLIENTS);
    }
}
