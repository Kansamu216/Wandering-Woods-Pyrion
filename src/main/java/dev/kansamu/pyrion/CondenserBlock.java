package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Cell 0 is the old two-block column. New machines start at the front right foot. */
final class CondenserBlock extends SailHub {
    static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 12);

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    static BlockPos location(BlockPos root, Direction front, int index) {
        // The shared bearing property includes vertical states in the shape cache.
        if (front.getAxis().isVertical()) front = Direction.NORTH;
        int i = index - 1;
        return root.relative(front.getClockWise(), i % 2).relative(front.getOpposite(), i / 2 % 2).above(i / 4);
    }

    static BlockPos root(BlockPos pos, BlockState state) {
        int index = state.getValue(CELL);
        if (index == 0) return state.getValue(TOP) ? pos.below() : pos;
        return pos.subtract(location(BlockPos.ZERO, state.getValue(FRONT), index));
    }

    static boolean inlet(BlockState state) {
        int index = state.getValue(CELL);
        return index == 0 || index > 4;
    }

    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter world,
            BlockPos pos, CollisionContext context) {
        int index = state.getValue(CELL);
        if (index == 0) return super.getShape(state, world, pos, context);
        var offset = location(BlockPos.ZERO, state.getValue(FRONT), index);
        var opposite = location(BlockPos.ZERO, state.getValue(FRONT), 4);
        int x = opposite.getX() - 2*offset.getX();
        int z = opposite.getZ() - 2*offset.getZ();
        int trim = offset.getY() == 0 ? 1 : 2;
        return box(x>0 ? trim : 0, 0, z>0 ? trim : 0, x>0 ? 16 : 16-trim, offset.getY()==2 ? 14 : 16, z>0 ? 16 : 16-trim);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level = context.getLevel();
        var root = context.getClickedPos();
        var front = context.getHorizontalDirection().getOpposite();
        var base = defaultBlockState().setValue(FRONT, front).setValue(CELL, 1);
        for (int i = 1; i <= 12; i++) {
            var pos = location(root, front, i);
            if (!level.isLoaded(pos) || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getBlockState(pos).canBeReplaced(context)
                    || context.getPlayer() != null && !level.mayInteract(context.getPlayer(), pos)
                    || !level.isUnobstructed(base.setValue(CELL, i), pos, CollisionContext.empty())) return null;
        }
        return base;
    }

    @Override public void setPlacedBy(Level level, BlockPos root, BlockState state, LivingEntity placer, ItemStack stack) {
        if (state.getValue(CELL) == 0) {
            super.setPlacedBy(level, root, state, placer, stack);
            return;
        }
        if (level.isClientSide || state.getValue(CELL) != 1) return;
        for (int i = 2; i <= 12; i++) {
            level.setBlockAndUpdate(location(root, state.getValue(FRONT), i), state.setValue(CELL, i));
        }
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CELL) > 1 ? null : super.newBlockEntity(pos, state);
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState adjacent,
            LevelAccessor level, BlockPos pos, BlockPos neighbor) {
        if (state.getValue(CELL) != 0) return state;
        if (adjacent.is(this) && adjacent.getValue(CELL) != 0) adjacent = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        return super.updateShape(state, side, adjacent, level, pos, neighbor);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        int cell = state.getValue(CELL);
        if (!moving && !level.isClientSide && cell != 0 && !next.is(this)) {
            var root = root(pos, state);
            var front = state.getValue(FRONT);
            for (int i = 1; i <= (cell == 1 ? 12 : 1); i++) {
                if (i == cell) continue;
                var part = location(root, front, i);
                if (level.getBlockState(part) == state.setValue(CELL, i)) level.removeBlock(part, false);
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
