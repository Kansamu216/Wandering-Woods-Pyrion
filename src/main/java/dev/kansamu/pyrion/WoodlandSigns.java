package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Small, readable traces on the forest floor. The visible clue faces away from the find. */
final class WoodlandSigns {
    enum Sign { WINDFALL, NEST, MEAL }

    private WoodlandSigns() {}

    static boolean place(WorldGenLevel level, ChunkPos chunk) {
        if (level.getLevel().dimension() != GroveTravel.WOODS) return false;
        long key = RootWalk.siteKey(level.getSeed() ^ 0x51a9cL, chunk.x, chunk.z);
        if ((key & 255) >= 88) return false;
        int x = chunk.getBlockX(4 + (int) (key >>> 8 & 7));
        int z = chunk.getBlockZ(4 + (int) (key >>> 12 & 7));
        // Leave the new spring and the eastern arch independent of feature order.
        if (x >= -320 && x <= -256 && z >= 200 && z <= 224
                || Math.abs(x - WoodlandArch.X) <= 14 && Math.abs(z - WoodlandArch.Z) <= 14) return false;
        if (RegionMap.interior(x, z) < 12 || ForestSanctuary.near(x, z, 4)
                || CrownStone.within(x, z, 32) || HighwoodPlan.onRoad(x, z, 11)
                || ResinBend.near(x, z, 12) || QuarryTrail.near(x, z, 11)) return false;
        var forage = new SurfaceForage(level, chunk);
        var foot = FigSite.forestFloor(level, x, z);
        if (foot.getY() < 57 || foot.getY() > 136 || !forage.allowed(foot) || !clear(level, foot)) return false;
        double bed = ForestFloor.bed(level.getSeed(), x, z);
        var sign = bed > .18 ? Sign.WINDFALL : bed < -.18 ? Sign.NEST : Sign.MEAL;
        var along = Direction.from2DDataValue((int) (key >>> 16 & 3));
        // Rotate around a single anchor instead of scanning another patch or levelling a slope.
        for (int i = 0; i < 4; i++, along = along.getClockWise()) {
            if (build(level, foot, along, sign, forage::allowed)) return true;
        }
        return false;
    }

    // Include the shoulders and the steps up and down to a path. Rain caches have no block entity.
    static boolean clear(WorldGenLevel level, BlockPos foot) {
        int x = foot.getX() & 15, z = foot.getZ() & 15;
        if (x < 3 || z < 3 || x > 12 || z > 12 || !open(level.getBlockState(foot))) return false;
        for (var at : BlockPos.betweenClosed(foot.offset(-3, -2, -3), foot.offset(3, 1, 3))) {
            var state = level.getBlockState(at);
            if (state.isAir()) continue;
            if (state.hasBlockEntity() || state.getBlock() instanceof RainCache
                    || state.getBlock() instanceof TrailMarker || state.is(Pyrion.SAP_KNOT.get())
                    || state.is(Pyrion.ROOT_BLOOM.get()) || state.is(Pyrion.APRICOT_BRACKET.get())
                    || TrailVerge.isTread(state) || state.is(Blocks.DIRT_PATH)) return false;
        }
        return true;
    }

    private static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.MOSS_CARPET);
    }

    static boolean build(WorldGenLevel level, BlockPos foot, Direction along, Sign sign, Predicate<BlockPos> allowed) {
        var side = along.getClockWise();
        var end = foot.relative(along);
        var back = foot.relative(along.getOpposite());
        var hollow = foot.relative(side);
        var log = WorkshopTrees.CLOUDCROWN.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, along.getAxis());
        var moss = Blocks.MOSS_CARPET.defaultBlockState();
        var plan = new LinkedHashMap<BlockPos, BlockState>();
        plan.put(foot, log);
        switch (sign) {
            case WINDFALL -> {
                // A broken tip and a mossy heel. Leave a standing space opposite the shearable shelf.
                plan.put(back, log);
                plan.put(end, log);
                plan.put(end.relative(along), log);
                plan.put(back.above(), moss);
                plan.put(hollow, Pyrion.APRICOT_BRACKET.get().defaultBlockState().setValue(ClippablePlant.FACE, side));
                plan.put(end.relative(side), ForestFlora.HONEY_CAP.block.get().defaultBlockState());
                plan.put(back.relative(side), WorkshopTrees.FAN_FERN.get().defaultBlockState());
            }
            case NEST -> {
                // A low fork shelters a worn bed. A single patch of loose wool lies at its mouth.
                plan.put(back, log);
                plan.put(back.relative(side), log.setValue(RotatedPillarBlock.AXIS, side.getAxis()));
                plan.put(hollow, moss);
                plan.put(hollow.relative(side), Blocks.BROWN_CARPET.defaultBlockState());
                plan.put(end.relative(side), ForestFlora.RUST_FROND.block.get().defaultBlockState());
                plan.put(back.relative(side, 2), Blocks.FERN.defaultBlockState());
                plan.put(foot.relative(side.getOpposite()), ForestFlora.HONEY_CAP.block.get().defaultBlockState());
            }
            case MEAL -> {
                // Follow the gnawed shell past the snag to the intact fruit tucked under fronds.
                plan.put(back, log);
                plan.put(end, Pyrion.FRUIT_HUSK.get().defaultBlockState());
                plan.put(hollow, WorkshopTrees.FAN_FERN.get().defaultBlockState());
                plan.put(back.relative(side), Pyrion.STRANDED_FRUIT.get().defaultBlockState());
                plan.put(back.relative(side, 2), ForestFlora.RUST_FROND.block.get().defaultBlockState());
            }
        }

        // Check every column first. Only the carpet and bracket depend on a new support.
        for (var at : plan.keySet()) {
            if (!allowed.test(at)) return false;
            if (at.getY() > foot.getY()) {
                if (!level.isEmptyBlock(at)) return false;
            } else if (!open(level.getBlockState(at)) || !TrailGrade.soil(level, at.below())
                    || !level.isEmptyBlock(at.above())) return false;
        }
        if (sign == Sign.WINDFALL) {
            var front = hollow.relative(side);
            if (!allowed.test(front) || !TrailGrade.soil(level, front.below())
                    || !open(level.getBlockState(front)) || !level.isEmptyBlock(front.above())) return false;
        }
        plan.forEach((at, state) -> level.setBlock(at, state, Block.UPDATE_CLIENTS));
        return true;
    }
}
