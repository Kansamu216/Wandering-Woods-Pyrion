package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Last pass over bare soil after paths and landmarks. Litter keeps the original ground height. */
final class WoodlandSkirt {
    private WoodlandSkirt() {}

    static boolean place(WorldGenLevel level, ChunkPos chunk) {
        if (!(level instanceof WorldGenRegion region) || level.getLevel().dimension() != GroveTravel.WOODS
                || !chunk.equals(region.getCenter()) || RegionMap.interior(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()) < -18
                || region.getChunk(chunk.x, chunk.z).getPersistedStatus() == ChunkStatus.FULL) return false;

        long seed = level.getSeed();
        var forage = new SurfaceForage(level, chunk);
        boolean changed = false;
        for (int i = 0; i < 256; i++) {
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            long key = RootWalk.siteKey(seed ^ 0x66ad1L, x, z);
            double roll = (key & 65535) * 0x1.0p-16;
            if (roll >= .62 || RegionMap.interior(x, z) < 10
                    || Math.abs(x - WoodlandArch.X) <= 14 && Math.abs(z - WoodlandArch.Z) <= 14) continue;
            double bed = ForestFloor.noise(seed ^ 0xd164L, x, z, 5.6)
                    + .55 * ForestFloor.noise(seed ^ 0xba71L, x, z, 2.3);
            double patch = WoodlandAtlas.fade(bed, -.63, .72);
            if (roll >= .29 + .33 * patch && patch < .35) continue;

            var foot = FigSite.forestFloor(level, x, z);
            if (foot.getY() < 57 || foot.getY() > 136 || !level.isEmptyBlock(foot)
                    || ArenaBoundary.contains(foot)) continue;
            // Reserved fig plots frequently fail their slope check. Even in a neighbour's plot,
            // TrailGrade can clear tufts later, while shrubs or stone would veto the entire fork.
            boolean court = FigSite.protectedColumn(level, x, z);
            if (court ? WoodlandClearance.reserved(level, foot) : !forage.allowed(foot)) continue;
            changed |= dress(level, foot, roll, patch, (int) (key >>> 20 & 31), court, forage);
        }
        changed |= VeyraRootFan.place(level, chunk, forage);
        return VeyraLitter.dewBeds(level, chunk, forage) || changed;
    }

    static boolean dress(WorldGenLevel level, BlockPos foot, double roll, double patch, int pick, boolean court) {
        return dress(level, foot, roll, patch, pick, court, null);
    }

    private static boolean dress(WorldGenLevel level, BlockPos foot, double roll, double patch, int pick,
                                 boolean court, SurfaceForage forage) {
        if (!level.ensureCanWrite(foot) || !level.isEmptyBlock(foot) || !level.isEmptyBlock(foot.above())
                || !soil(level.getBlockState(foot.below()))) return false;
        boolean step = false;
        BlockState root = null;
        var cursor = new BlockPos.MutableBlockPos();
        // A one-block breathing space around paths, supplies, water and constructed blocks.
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) continue;
            int x = foot.getX() + dx, z = foot.getZ() + dz;
            int y = foot.getY();
            var side = level.getBlockState(cursor.set(x, y, z));
            var above = level.getBlockState(cursor.set(x, y + 1, z));
            if (!natural(side) || !natural(above) || !natural(level.getBlockState(cursor.set(x, y - 1, z)))) return false;
            // Check the far side of a seam for hazards, but never anchor a root to another chunk.
            if ((x >> 4) != (foot.getX() >> 4) || (z >> 4) != (foot.getZ() >> 4)) continue;
            if (dx * dz != 0) continue;
            step |= soil(side);
            if (trunk(side) && above.is(side.getBlock()) && side.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y
                    && above.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y) {
                root = side.setValue(RotatedPillarBlock.AXIS, dx == 0 ? Direction.Axis.Z : Direction.Axis.X);
            }
        }

        if (!court && forage != null && VeyraLitter.place(level, forage, foot, step, root != null, roll, pick)) {
            return true;
        }
        BlockState cover;
        if (court) {
            cover = (pick < 18 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState();
        } else if (root != null && pick < 19) {
            cover = root;
        } else {
            if (!step && root == null && roll >= .035 + .32 * patch) return false;
            Block plant;
            if (step && pick < 7) plant = patch > .56 ? Blocks.MOSS_BLOCK : Blocks.MOSSY_COBBLESTONE_SLAB;
            else if (step && pick < 15) plant = Blocks.AZALEA;
            else if (patch > .57 && pick < 12) plant = Blocks.AZALEA;
            else if (pick < 16) plant = Blocks.MOSS_CARPET;
            else if (pick < 21) plant = WorkshopTrees.FAN_FERN.get();
            else plant = patch > .36 ? Blocks.FERN : Blocks.SHORT_GRASS;
            cover = plant.defaultBlockState();
        }
        return cover.canSurvive(level, foot) && level.setBlock(foot, cover, Block.UPDATE_CLIENTS);
    }

    static boolean soil(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.MOSS_BLOCK);
    }

    private static boolean trunk(BlockState state) {
        return state.is(WorkshopTrees.CLOUDCROWN.log.get()) || state.is(WorkshopTrees.CLOUDCROWN_WOOD.get())
                || state.is(WorkshopTrees.BANNERFIG.log.get());
    }

    static boolean natural(BlockState state) {
        if (state.isAir()) return true;
        if (!state.getFluidState().isEmpty() || state.hasBlockEntity()) return false;
        return soil(state) || state.is(Pyrion.LEAF_MOULD.get()) || trunk(state) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)
                || state.is(Blocks.TALL_GRASS) || state.is(Blocks.LARGE_FERN) || state.is(Blocks.AZALEA)
                || state.is(Blocks.MOSS_CARPET) || state.is(WorkshopTrees.FAN_FERN.get())
                || state.is(HorizonMaterials.DEW_FERN.get()) || state.is(Blocks.MOSSY_COBBLESTONE_SLAB);
    }
}
