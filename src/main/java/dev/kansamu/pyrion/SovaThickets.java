package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;

import static dev.kansamu.pyrion.HorizonTrees.Species.SNOWCEDAR;

/** Low drifts of fruit and snow-bent scrub between the last tall cedars. */
final class SovaThickets {
    private SovaThickets() {}

    static void scatter(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos cursor, boolean ice) {
        if (Math.abs(chunk.getMiddleBlockX() + 1976) <= 48 && Math.abs(chunk.getMiddleBlockZ() - 2072) <= 48) return;
        long seed = world.getSeed();
        long salt = RootWalk.siteKey(seed ^ 0x711aL, chunk.x, chunk.z);
        boolean wood = !ice && (salt & 3) != 0;
        var berries = HorizonMaterials.FROSTBERRY.get().defaultBlockState();
        // Visit each column once, with a different starting point for the one woody group.
        for (int i = 0; i < 256; i++) {
            int index = (i * 73 + (int) (salt >>> 8)) & 255;
            int x = chunk.getBlockX(index & 15), z = chunk.getBlockZ(index >>> 4);
            int y = SovaUplands.ground(world, cursor, x, z);
            if (y < 65 || y > 157) continue;
            double patch = cover(seed, x, y, z);
            if (patch < .21) continue;
            long key = RootWalk.siteKey(seed ^ 0x7548L, x, z);
            var p = new BlockPos(x, y + 1, z);
            if (!open(world, chunk, p)) continue;
            if (wood && y < 136 && (key & 3) == 0 && bough(world, chunk, p, key)) {
                wood = false;
                continue;
            }
            if (fruit(patch, key) && berries.canSurvive(world, p)) {
                world.setBlock(p, berries, Block.UPDATE_CLIENTS);
            }
        }
    }

    static boolean fruit(double patch, long key) {
        return patch > .36 && (key >>> 4 & 7) < (patch > .72 ? 5 : 3);
    }

    static double cover(long seed, int x, int y, int z) {
        double drift = ForestFloor.noise(seed ^ 0x8bc3L, x * .7, z + .32 * x, 4.2);
        double lee = SovaUplands.shelter(seed, x, y, z);
        return .84 * drift + .31 * ForestFloor.bed(seed, x, z) + .22 * lee;
    }

    static boolean open(WorldGenLevel world, ChunkPos chunk, BlockPos p) {
        if (!chunk.equals(new ChunkPos(p)) || !world.ensureCanWrite(p) || !world.ensureCanWrite(p.above())
                || ArenaBoundary.contains(p) || ArenaBoundary.contains(p.above())
                || HorizonFringe.protectedSite(p.getX(), p.getZ()) || !world.isEmptyBlock(p.above())) return false;
        var state = world.getBlockState(p);
        if (!state.isAir() && !(state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) <= 3)) return false;
        var soil = world.getBlockState(p.below());
        if (!soil.is(Blocks.SNOW_BLOCK) && !soil.is(Pyrion.FROST_SCREE.get()) && !soil.is(Pyrion.FROST_GNEISS.get())
                && !soil.is(Blocks.DIRT) && !soil.is(Blocks.PODZOL) && !soil.is(Blocks.MOSS_BLOCK)) return false;
        var under = world.getBlockState(p.below(2));
        return under.is(Pyrion.FROST_GNEISS.get()) || under.is(Blocks.SNOW_BLOCK) || under.is(Blocks.DIRT)
                || under.is(Blocks.ANDESITE) || under.is(Pyrion.FROST_SCREE.get());
    }

    // A short prostrate cedar or a broken limb with live needles sheltered at its tip.
    static boolean bough(WorldGenLevel world, ChunkPos chunk, BlockPos p, long key) {
        var d = (key & 8) == 0 ? Direction.EAST : Direction.NORTH;
        var side = (key & 16) == 0 ? d.getClockWise() : d.getCounterClockWise();
        boolean scrub = (key & 32) == 0;
        int length = scrub ? 1 : 2 + (int) (key >>> 6 & 1);
        var tip = p.relative(d, length);
        var flank = tip.relative(d.getOpposite()).relative(side);
        for (int i = 0; i <= length; i++) if (!open(world, chunk, p.relative(d, i))) return false;
        if (!open(world, chunk, flank) || !world.isEmptyBlock(tip.above(2))) return false;
        var log = SNOWCEDAR.log.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, scrub ? Direction.Axis.Y : d.getAxis());
        var leaf = SNOWCEDAR.leaves.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        for (int i = 0; i < length; i++) world.setBlock(p.relative(d, i), log, Block.UPDATE_CLIENTS);
        world.setBlock(flank, leaf, Block.UPDATE_CLIENTS);
        world.setBlock(tip, leaf, Block.UPDATE_CLIENTS);
        if (scrub) world.setBlock(p.above(), leaf, Block.UPDATE_CLIENTS);
        var cursor = new BlockPos.MutableBlockPos();
        SovaUplands.snow(world, cursor, tip.getX(), tip.getY(), tip.getZ(), 2);
        if (!scrub) SovaUplands.snow(world, cursor, p.getX(), p.getY(), p.getZ(), 1 + (int) (key >>> 7 & 3));
        return true;
    }
}
