package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;

/** Damp hollows retain leaf litter. The drier fringe keeps the original grass and ferns. */
final class VeyraLitter {
    private VeyraLitter() {}

    // Run after root selection. No new plant can displace an existing fan or its fungus.
    static boolean dewBeds(WorldGenLevel world, ChunkPos chunk, SurfaceForage forage) {
        long seed = world.getSeed();
        boolean changed = false;
        for (int i = 0; i < 256; i++) {
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            long key = RootWalk.siteKey(seed ^ 0x457caL, x, z);
            if ((key & 7) > 2 || RegionMap.interior(x, z) < 18) continue;
            var p = FigSite.forestFloor(world, x, z);
            if (p.getY() < 58 || p.getY() > 134 || !world.isEmptyBlock(p)) continue;
            double moisture = .8 * ForestFloor.bed(seed, x, z) + .5 * ForestFloor.drift(seed, x, z);
            double patch = ForestFloor.noise(seed ^ 0xa811L, x, z, 3.7);
            boolean damp = moisture > .28 && patch + .6 * moisture > .68;
            if (!damp && !sheltered(world, chunk, p)) continue;
            if (VeyraRootFan.allowed(forage, p)) changed |= dew(world, p);
        }
        return changed;
    }

    private static boolean sheltered(WorldGenLevel world, ChunkPos chunk, BlockPos p) {
        for (var side : Direction.Plane.HORIZONTAL) {
            for (int i = 1; i <= 2; i++) {
                var q = p.relative(side, i);
                if ((q.getX() >> 4) != chunk.x || (q.getZ() >> 4) != chunk.z) break;
                var log = world.getBlockState(q);
                if ((log.is(WorkshopTrees.CLOUDCROWN_WOOD.get()) || log.is(WorkshopTrees.CLOUDCROWN.log.get())
                        || log.is(WorkshopTrees.BANNERFIG.log.get()))
                        && log.getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y) return true;
                if (world.getBlockState(q.below()).is(Blocks.WATER)) return true;
            }
        }
        return false;
    }

    static boolean dew(WorldGenLevel world, BlockPos p) {
        if (!world.ensureCanWrite(p) || !world.isEmptyBlock(p) || !world.isEmptyBlock(p.above())
                || ArenaBoundary.contains(p) || RainUnderstory.resinAccess(world, p)) return false;
        var floor = world.getBlockState(p.below());
        if (!(WoodlandSkirt.soil(floor) || floor.is(Pyrion.LEAF_MOULD.get())) || !backed(world, p)) return false;
        for (var side : Direction.Plane.HORIZONTAL) {
            var q = p.relative(side);
            for (int y = -1; y <= 1; y++) {
                var state = world.getBlockState(q.above(y));
                if (!WoodlandSkirt.natural(state) && !state.is(Blocks.WATER)) return false;
            }
        }
        var fern = HorizonMaterials.DEW_FERN.get().defaultBlockState();
        return fern.canSurvive(world, p) && world.setBlock(p, fern, Block.UPDATE_CLIENTS);
    }

    static boolean place(WorldGenLevel world, SurfaceForage forage, BlockPos foot, boolean step,
                         boolean root, double roll, int pick) {
        int x = foot.getX(), z = foot.getZ();
        long seed = world.getSeed();
        double wet = .75 * ForestFloor.bed(seed, x, z) + .55 * ForestFloor.drift(seed, x, z);
        double edge = WoodlandAtlas.fade(RegionMap.interior(x, z), 10, 34);
        double pocket = wet + (root ? .38 : step ? .21 : 0) - .48 * (1 - edge);
        if (pocket < .24 + .42 * roll || RainUnderstory.resinAccess(world, foot)
                || !world.ensureCanWrite(foot.below()) || !backed(world, foot)) return false;

        // Only a whole level fragment fits. Never bridge a drop or trim the far end at a seam.
        if (!root && pick < 5 && pocket > .46 && !ForestSanctuary.near(x, z, 14)) {
            long key = RootWalk.siteKey(seed ^ 0xb61dL, x, z);
            Direction along = Direction.from2DDataValue((int) key & 3);
            int length = 2 + (int) ((key >>> 3) & 1);
            boolean clear = true;
            for (int i = 1; i < length; i++) {
                var next = foot.relative(along, i);
                int nx = next.getX(), nz = next.getZ();
                if (!forage.allowed(next) || ArenaBoundary.contains(next) || RegionMap.interior(nx, nz) < 10
                        || Math.abs(nx - WoodlandArch.X) <= 14 && Math.abs(nz - WoodlandArch.Z) <= 14
                        || ForestSanctuary.near(nx, nz, 14)) {
                    clear = false;
                    break;
                }
            }
            if (clear && fragment(world, foot, along, length)) return true;
        }
        if (pick < 13 || pocket < .38) {
            var fern = (pick < 5 ? WorkshopTrees.FAN_FERN.get() : Blocks.FERN).defaultBlockState();
            return fern.canSurvive(world, foot) && world.setBlock(foot, fern, Block.UPDATE_CLIENTS);
        }
        return litter(world, foot, pick >= 28);
    }

    static boolean litter(WorldGenLevel world, BlockPos foot, boolean moss) {
        if (!world.ensureCanWrite(foot) || !world.ensureCanWrite(foot.below()) || !world.isEmptyBlock(foot)
                || !WoodlandSkirt.soil(world.getBlockState(foot.below())) || !backed(world, foot)) return false;
        // Keep the litter visible between fern clusters.
        if (!world.setBlock(foot.below(), Pyrion.LEAF_MOULD.get().defaultBlockState(), Block.UPDATE_CLIENTS)) return false;
        if (moss) world.setBlock(foot, Blocks.MOSS_CARPET.defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    private static boolean backed(WorldGenLevel world, BlockPos foot) {
        var base = world.getBlockState(foot.below(2));
        return WoodlandSkirt.soil(base) || base.is(Blocks.STONE);
    }

    static boolean fragment(WorldGenLevel world, BlockPos start, Direction along, int length) {
        var chunk = new ChunkPos(start);
        if (!chunk.equals(new ChunkPos(start.relative(along, length - 1)))) return false;
        for (int i = 0; i < length; i++) {
            var pos = start.relative(along, i);
            if (!world.ensureCanWrite(pos) || !world.ensureCanWrite(pos.above()) || !world.isEmptyBlock(pos)
                    || !world.isEmptyBlock(pos.above()) || !WoodlandSkirt.soil(world.getBlockState(pos.below()))
                    || !backed(world, pos) || RainUnderstory.resinAccess(world, pos)) return false;
            for (var p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                if (!WoodlandSkirt.natural(world.getBlockState(p))) return false;
            }
        }
        var bark = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, along.getAxis());
        var end = WorkshopTrees.CLOUDCROWN.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, along.getAxis());
        for (int i = 0; i < length; i++) {
            world.setBlock(start.relative(along, i), i == length - 1 ? end : bark, Block.UPDATE_CLIENTS);
        }
        world.setBlock(start.above(), Blocks.MOSS_CARPET.defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }
}
