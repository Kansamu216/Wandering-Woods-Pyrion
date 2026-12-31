package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;

/** Rain collects in the crook of an upturned cloudcrown root. */
final class VeyraRootFan {
    private VeyraRootFan() {}

    static boolean place(WorldGenLevel world, ChunkPos chunk, SurfaceForage forage) {
        long seed = world.getSeed();
        long key = RootWalk.siteKey(seed ^ 0x753b1L, chunk.x, chunk.z);
        // Keep the original roll and search order intact. Extra sites need an open viewing lane.
        boolean extra = (key & 7) != 0;
        if ((key & 7) > 2) return false;
        int height = 3 + (int) (key >>> 19 & 1);
        // Visit the inner 8x8 once, leaving room for the whole fringe and its safety checks.
        for (int n = 0; n < 64; n++) {
            int index = ((int) (key >>> 8) + 37 * n) & 63;
            int x = chunk.getBlockX(4 + (index & 7)), z = chunk.getBlockZ(4 + (index >> 3));
            if (ForestFloor.bed(seed, x, z) + .55 * ForestFloor.noise(seed ^ 0x5af44L, x, z, 15) < .08) continue;
            var foot = FigSite.forestFloor(world, x, z);
            if (foot.getY() < 58 || foot.getY() > 134 || !allowed(forage, foot)
                    || !open(world, foot, height + 2)) continue;
            for (int turn = 0; turn < 4; turn++) {
                var arm = Direction.from2DDataValue(((int) (key >>> 16) + turn) & 3);
                var hollow = (key & 8) == 0 ? arm.getCounterClockWise() : arm.getClockWise();
                var knee = foot.relative(arm);
                var heel = knee.relative(hollow.getOpposite());
                var shelf = foot.relative(hollow);
                if (extra && !visible(world, foot, hollow)) continue;
                if (!allowed(forage, knee) || !allowed(forage, heel) || !allowed(forage, shelf)
                        || !allowed(forage, shelf.relative(hollow))) continue;
                if (!grow(world, foot, arm, hollow, height)) continue;
                spur(world, forage, foot, arm.getOpposite(), height, key);
                spur(world, forage, foot, hollow.getOpposite(), height, key >>> 3);
                dewFringe(world, forage, foot, arm, hollow);
                fringe(world, forage, foot, arm, hollow);
                return true;
            }
        }
        return false;
    }

    private static void spur(WorldGenLevel world, SurfaceForage forage, BlockPos foot, Direction side, int height, long key) {
        var p = foot.relative(side);
        int rise = 1 + (int) ((key >>> 25 & 3) % (height - 1));
        if (!allowed(forage, p) || !open(world, p, rise + 1)) return;
        var bark = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        for (int i = 0; i < rise; i++) {
            world.setBlock(p.above(i), i == rise - 1 ? bark.setValue(RotatedPillarBlock.AXIS, side.getAxis()) : bark,
                    Block.UPDATE_CLIENTS);
        }
        world.setBlock(p.above(rise), Blocks.MOSS_CARPET.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    static boolean visible(WorldGenLevel world, BlockPos foot, Direction face) {
        var chunk = new ChunkPos(foot);
        if (!chunk.equals(new ChunkPos(foot.relative(face, 4)))) return false;
        for (int i = 3; i <= 4; i++) {
            var p = foot.relative(face, i);
            if (!world.isEmptyBlock(p.above()) || !world.isEmptyBlock(p.above(2))) return false;
            var low = world.getBlockState(p);
            if (!low.isAir() && !low.is(Blocks.SHORT_GRASS) && !low.is(Blocks.FERN)
                    && !low.is(Blocks.MOSS_CARPET) && !low.is(WorkshopTrees.FAN_FERN.get())) return false;
            if (!WoodlandSkirt.soil(world.getBlockState(p.below()))
                    && !world.getBlockState(p.below()).is(Pyrion.LEAF_MOULD.get())) return false;
        }
        return true;
    }

    static boolean allowed(SurfaceForage forage, BlockPos p) {
        int x = p.getX(), z = p.getZ();
        return RegionMap.interior(x, z) >= 18 && !ForestSanctuary.near(x, z, 18)
                && !CrownStone.within(x, z, 42) && !HighwoodPlan.onRoad(x, z, 12)
                && (Math.abs(x - WoodlandArch.X) > 18 || Math.abs(z - WoodlandArch.Z) > 18)
                && !ArenaBoundary.contains(p) && forage.allowed(p);
    }

    private static boolean open(WorldGenLevel world, BlockPos p, int height) {
        var soil = world.getBlockState(p.below());
        var base = world.getBlockState(p.below(2));
        if (!(WoodlandSkirt.soil(soil) || soil.is(Pyrion.LEAF_MOULD.get()))
                || !(WoodlandSkirt.soil(base) || base.is(Blocks.STONE))
                || !world.ensureCanWrite(p.above(height - 1)) || RainUnderstory.resinAccess(world, p)) return false;
        for (int h = -1; h < height; h++) {
            var at = p.above(h);
            if (h >= 0 && !world.isEmptyBlock(at)) return false;
            for (var side : Direction.Plane.HORIZONTAL) {
                if (!WoodlandSkirt.natural(world.getBlockState(at.relative(side)))) return false;
            }
        }
        return true;
    }

    static boolean grow(WorldGenLevel world, BlockPos foot, Direction arm, Direction hollow, int height) {
        var knee = foot.relative(arm);
        var heel = knee.relative(hollow.getOpposite());
        var shelf = foot.relative(hollow);
        var approach = shelf.relative(hollow);
        var chunk = new ChunkPos(foot);
        if (!chunk.equals(new ChunkPos(heel)) || !chunk.equals(new ChunkPos(approach))
                || !open(world, foot, height + 2) || !open(world, knee, 3) || !open(world, heel, 2)
                || !open(world, shelf, 3) || !open(world, approach, 2)) return false;

        var bark = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        var log = WorkshopTrees.CLOUDCROWN.log.get().defaultBlockState();
        for (int h = 0; h < height; h++) {
            world.setBlock(foot.above(h), h == height - 1 ? log : bark, Block.UPDATE_CLIENTS);
        }
        world.setBlock(knee, bark.setValue(RotatedPillarBlock.AXIS, arm.getAxis()), Block.UPDATE_CLIENTS);
        world.setBlock(knee.above(), Blocks.MOSS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        world.setBlock(knee.above(2), ForestFlora.HONEY_CAP.block.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        world.setBlock(heel, log.setValue(RotatedPillarBlock.AXIS, hollow.getAxis()), Block.UPDATE_CLIENTS);
        world.setBlock(heel.above(), Blocks.MOSS_CARPET.defaultBlockState(), Block.UPDATE_CLIENTS);
        world.setBlock(shelf.below(), Pyrion.LEAF_MOULD.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        ApricotBracket.attach(world, foot.above(), hollow);
        return true;
    }

    private static void dewFringe(WorldGenLevel world, SurfaceForage forage, BlockPos foot, Direction arm, Direction hollow) {
        // Work outwards on the flanks. Leave the bracket and its approach clear on both sides.
        for (int side : new int[]{-1, 1}) {
            int left = 2;
            for (int i = 0; i < 9 && left > 0; i++) {
                var column = foot.relative(arm, side * (1 + i % 3)).relative(hollow, 2 - i / 3);
                var p = FigSite.forestFloor(world, column.getX(), column.getZ());
                if (Math.abs(p.getY() - foot.getY()) <= 1 && allowed(forage, p)
                        && VeyraLitter.dew(world, p)) left--;
            }
        }
    }

    private static void fringe(WorldGenLevel world, SurfaceForage forage, BlockPos foot, Direction arm, Direction hollow) {
        for (int a = -2; a <= 3; a++) for (int b = -3; b <= 2; b++) {
            if (a == 0 && b >= 0 || a * a + b * b > 12) continue;
            var column = foot.relative(arm, a).relative(hollow, b);
            int x = column.getX(), z = column.getZ();
            double wet = ForestFloor.noise(world.getSeed() ^ 0xb341L, x, z, 3.4);
            if (wet < -.45 + .09 * (a * a + b * b)) continue;
            var p = FigSite.forestFloor(world, x, z);
            if (Math.abs(p.getY() - foot.getY()) > 1 || !allowed(forage, p) || !open(world, p, 2)) continue;
            long key = RootWalk.siteKey(world.getSeed() ^ 0x4ed3L, x, z);
            if ((key & 3) == 0) {
                VeyraLitter.litter(world, p, wet > .4);
            } else {
                var plant = (wet > .32 ? WorkshopTrees.FAN_FERN.get() : Blocks.FERN).defaultBlockState();
                if (plant.canSurvive(world, p)) world.setBlock(p, plant, Block.UPDATE_CLIENTS);
            }
        }
    }
}
