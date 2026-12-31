package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;

/** The outline and actual placement share the block's own layout and collision shapes. */
record WorkshopPlacement(BlockState core, IntegerProperty cell, Direction front, int size) {
    static WorkshopPlacement of(Block block, Direction front) {
        if (block instanceof WorkshopFrame frame) {
            return new WorkshopPlacement(block.defaultBlockState().setValue(WorkshopFrame.FACING, front),
                    frame.cellProperty(), front, frame.count());
        }
        if (block instanceof CondenserBlock) {
            // Cell 0 is reserved for legacy two-block condensers.
            var base = block.defaultBlockState().setValue(SailHub.FRONT, front).setValue(CondenserBlock.CELL, 1);
            return new WorkshopPlacement(base, CondenserBlock.CELL, front, 12);
        }
        if (block instanceof SteelFurnaceBlock || block instanceof KilnBlock) {
            var base = block.defaultBlockState().setValue(SteelFurnaceBlock.FACING, front);
            return new WorkshopPlacement(base, SteelFurnaceBlock.CELL, front, SteelFurnaceBlock.CELLS);
        }
        return null;
    }

    static BlockState state(BlockPlaceContext context, Block block) {
        var layout = of(block, context.getHorizontalDirection().getOpposite());
        return layout != null && layout.obstructions(context) == 0 ? layout.core : null;
    }

    BlockPos location(BlockPos root, int index) {
        if (core.getBlock() instanceof WorkshopFrame frame) return frame.location(root, front, index);
        if (core.getBlock() instanceof CondenserBlock) return CondenserBlock.location(root, front, index + 1);
        return SteelFurnaceBlock.location(root, front, index);
    }

    int obstructions(BlockPlaceContext context) {
        var level = context.getLevel();
        var root = context.getClickedPos();
        boolean still = core.getBlock() instanceof CondenserBlock;
        int mask = 0;
        for (int i = 0; i < size; i++) {
            var pos = location(root, i);
            if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced(context)
                    || still && context.getPlayer() != null && !level.mayInteract(context.getPlayer(), pos)
                    || !level.isUnobstructed(core.setValue(cell, still ? i + 1 : i), pos, CollisionContext.empty())) {
                mask |= 1 << i;
            }
        }
        return mask;
    }
}
