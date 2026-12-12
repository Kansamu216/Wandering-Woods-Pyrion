package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;

/** An old tapping ledge on one side of a mature fig. All pieces belong to its own chunk. */
final class ResinDeck {
    private ResinDeck() {}

    static void tryPlace(WorldGenLevel world, BlockPos foot, long seed) {
        if (Math.floorMod(seed, 3) != 0) return;
        Direction face = Direction.from2DDataValue((int) (seed >>> 32) & 3);
        var origin = foot.above(12 + (int) ((seed >>> 36) & 1));
        for (int n = 0; n < 4; n++, face = face.getClockWise()) {
            var anchor = origin.relative(face, 2);
            var side = (seed & 1) == 0 ? face.getClockWise() : face.getCounterClockWise();
            if (!fits(world, origin, anchor, face, side)) continue;
            build(world, anchor, face, side);
            return;
        }
    }

    private static boolean fits(WorldGenLevel world, BlockPos origin, BlockPos anchor, Direction face, Direction side) {
        var owner = new ChunkPos(origin);
        if (!owner.equals(new ChunkPos(anchor.relative(face, 4).relative(side, 2)))
                || !owner.equals(new ChunkPos(anchor.relative(side, -2)))) return false;
        var log = WorkshopTrees.BANNERFIG.log.get();
        for (int h = -1; h <= 2; h++) {
            if (!world.getBlockState(anchor.above(h)).is(log)) return false;
        }
        // Check the supports, lamp and standing room together before touching the tree.
        for (int d = 1; d <= 4; d++) {
            for (int s = -2; s <= 2; s++) {
                var p = anchor.relative(face, d).relative(side, s);
                for (int h = -2; h <= 2; h++) {
                    var cell = p.above(h);
                    if (!world.ensureCanWrite(cell) || !world.isEmptyBlock(cell)) return false;
                }
            }
        }
        return true;
    }

    private static void build(WorldGenLevel world, BlockPos anchor, Direction face, Direction side) {
        var fig = WorkshopTrees.BANNERFIG;
        var beam = fig.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, face.getAxis());
        var board = fig.planks.get().defaultBlockState();
        for (int d = 1; d <= 4; d++) {
            var middle = anchor.relative(face, d);
            world.setBlock(middle.below(), beam, 2);
            if (d == 4) break;
            for (int s = -2; s <= 2; s++) {
                if (d == 3 && s < -1) continue;
                world.setBlock(middle.relative(side, s), board, 2);
            }
        }
        var crossbeam = anchor.relative(face, 2).below();
        for (int s = -2; s <= 2; s++) {
            if (s != 0) world.setBlock(crossbeam.relative(side, s),
                    beam.setValue(RotatedPillarBlock.AXIS, side.getAxis()), 2);
        }
        var tip = anchor.relative(face, 4).below();
        world.setBlock(tip.below(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
        world.setBlock(anchor.relative(face, 2).relative(side, 2).above(), Blocks.ORANGE_CARPET.defaultBlockState(), 2);
        world.setBlock(anchor.relative(face, 3).relative(side, 2).above(), Blocks.RED_CARPET.defaultBlockState(), 2);
        SapKnot.attach(world, anchor.relative(face).above(2), face);
    }
}
