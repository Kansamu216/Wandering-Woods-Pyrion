package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;

/** Short lateral limbs grow inside the crown. A root needs a sturdy underside. */
final class FigBough {
    private FigBough() {}

    static void extend(WorldGenLevel level, BlockPos start, Direction side, int length) {
        var tree = WorkshopTrees.BANNERFIG;
        if (!level.getBlockState(start).is(tree.log.get())) return;
        var tip = start.relative(side, length);
        if (!new ChunkPos(start).equals(new ChunkPos(tip))) return;
        if (!level.ensureCanWrite(tip.below()) || !level.isEmptyBlock(tip.below())) return;
        for (int i = 1; i <= length; i++) {
            var p = start.relative(side, i);
            if (!level.ensureCanWrite(p) || !level.getBlockState(p).is(tree.leaves.get())) return;
        }
        var wood = tree.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getAxis());
        for (int i = 1; i <= length; i++) level.setBlock(start.relative(side, i), wood, 2);
        var root = Blocks.HANGING_ROOTS.defaultBlockState();
        if (root.canSurvive(level, tip.below())) level.setBlock(tip.below(), root, 2);
    }
}
