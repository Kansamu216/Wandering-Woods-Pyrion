package dev.kansamu.pyrion.forge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import java.util.function.Function;
import net.minecraft.world.phys.shapes.*;

final class SailCloth extends RotatedPillarBlock {
    static final IntegerProperty JOIN = IntegerProperty.create("join", 0, 15);
    static final IntegerProperty MOUNT = IntegerProperty.create("mount", 0, 3);
    // Local left, right, bottom, top after the model's blockstate rotation.
    private static final Direction[] XY = {Direction.WEST, Direction.EAST, Direction.DOWN, Direction.UP};
    private static final Direction[] ZY = {Direction.SOUTH, Direction.NORTH, Direction.DOWN, Direction.UP};
    private static final Direction[] XZ = {Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH};

    SailCloth() {
        super(Properties.copy(Blocks.WHITE_WOOL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(JOIN, 0).setValue(MOUNT, 0));
    }

    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(JOIN, MOUNT);
    }

    static BlockState joined(BlockState state, BlockPos pos, Function<BlockPos, BlockState> lookup) {
        var axis = state.getValue(AXIS);
        var sides = switch (axis) {
            case X -> ZY;
            case Y -> XZ;
            case Z -> XY;
        };
        int mask = 0;
        for (int i = 0; i < sides.length; i++) {
            var other = lookup.apply(pos.relative(sides[i]));
            if (other != null && other.is(state.getBlock()) && other.getValue(AXIS) == axis) mask |= 1 << i;
        }
        var positive = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        var back = lookup.apply(pos.relative(positive.getOpposite()));
        var front = lookup.apply(pos.relative(positive));
        int mounts = back != null && back.is(PyrionForgeExtendedRegistries.SAIL_SPAR.get()) ? 1 : 0;
        if (front != null && front.is(PyrionForgeExtendedRegistries.SAIL_SPAR.get())) mounts |= 2;
        return state.setValue(JOIN, mask).setValue(MOUNT, mounts);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return joined(super.getStateForPlacement(context), context.getClickedPos(), context.getLevel()::getBlockState);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState adjacent,
            LevelAccessor level, BlockPos pos, BlockPos neighbor) {
        return joined(state, pos, level::getBlockState);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }

    static VoxelShape shape(BlockState state) {
        var sheet = switch (state.getValue(AXIS)) {
            case X -> box(7,0,0,9,16,16);
            case Y -> box(0,7,0,16,9,16);
            case Z -> box(0,0,7,16,16,9);
        };
        int mounts = state.getValue(MOUNT);
        if (mounts == 0) return sheet;
        int low = (mounts & 1) != 0 ? 0 : 7;
        int high = (mounts & 2) != 0 ? 16 : 9;
        var joint = switch (state.getValue(AXIS)) {
            case X -> box(low,6,6,high,10,10);
            case Y -> box(6,low,6,10,high,10);
            case Z -> box(6,6,low,10,10,high);
        };
        return Shapes.or(sheet, joint);
    }
}
