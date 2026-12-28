package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class SteelFurnaceBlock extends WorkshopFrame {
    public SteelFurnaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected net.minecraft.world.level.block.entity.BlockEntityType<? extends WorkshopMachine> machineType() {
        return PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY;
    }

    @Override
    protected net.minecraft.world.level.block.entity.BlockEntityType<? extends WorkshopMachine> machineType(
            net.minecraft.world.level.block.state.BlockState state) {
        return state.is(PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE)
                ? PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE_BLOCK_ENTITY
                : PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY;
    }

    @Override
    protected WorkshopMachine createMachine(
            net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        return new SteelFurnaceBlockEntity(pos, state);
    }

    // The registered blast furnace uses WorkshopStateBlocks.Furnace, which declares the same property.
    static final int CELLS = 3 * 2 * 3, CORE = 1, PORT = 5;
    static final IntegerProperty CELL = IntegerProperty.create("cell", 0, CELLS - 1);

    static boolean framed(BlockState state) {
        return state.is(PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE);
    }

    static BlockState placement(BlockState base, BlockPlaceContext context) {
        Direction front = context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        for (int i = 0; i < CELLS; i++) {
            BlockPos cell = location(origin, front, i);
            if (!level.isLoaded(cell) || level.isOutsideBuildHeight(cell) || !level.getWorldBorder().isWithinBounds(cell)
                    || !level.getBlockState(cell).canBeReplaced(context)) return null;
            BlockState part = base.setValue(FACING, front).setValue(CELL, i);
            if (!level.isUnobstructed(part, cell, net.minecraft.world.phys.shapes.CollisionContext.empty())) return null;
        }
        return base.setValue(FACING, front).setValue(CELL, CORE);
    }

    static BlockPos location(BlockPos origin, Direction front, int cell) {
        return origin.relative(front.getClockWise(), cell % 3 - 1).relative(front.getOpposite(), cell / 3 % 2).above(cell / 6);
    }

    static BlockPos controller(BlockPos pos, BlockState state) {
        int cell = state.getValue(CELL);
        return pos.subtract(location(BlockPos.ZERO, state.getValue(FACING), cell));
    }

    static void placeShell(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide || state.getValue(CELL) != CORE) return;
        for (int i = 0; i < CELLS; i++) {
            if (i != CORE) level.setBlock(location(pos, state.getValue(FACING), i), state.setValue(CELL, i), Block.UPDATE_ALL);
        }
    }

    static boolean matches(BlockState part, Direction front, int cell) {
        return framed(part) && part.getValue(FACING) == front && part.getValue(CELL) == cell;
    }

    static SteelFurnaceBlockEntity machine(Level level, BlockPos pos, BlockState state) {
        var root = controller(pos, state);
        if (!level.isLoaded(root) || !matches(level.getBlockState(root), state.getValue(FACING), CORE)) return null;
        return level.getBlockEntity(root) instanceof SteelFurnaceBlockEntity furnace && !furnace.isRemoved()
                ? furnace : null;
    }

    static void removeFrame(Level level, BlockPos pos, BlockState state) {
        var front = state.getValue(FACING);
        var root = controller(pos, state);
        if (!pos.equals(root)) {
            if (matches(level.getBlockState(root), front, CORE)) level.removeBlock(root, false);
            return;
        }
        for (int i = 0; i < CELLS; i++) {
            if (i == CORE) continue;
            var part = location(root, front, i);
            if (matches(level.getBlockState(part), front, i)) level.removeBlock(part, false);
        }
    }
}
