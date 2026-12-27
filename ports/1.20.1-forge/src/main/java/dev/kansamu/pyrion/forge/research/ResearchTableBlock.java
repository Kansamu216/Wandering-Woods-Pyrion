package dev.kansamu.pyrion.forge.research;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST;

public final class ResearchTableBlock extends Block {
    private static final VoxelShape SLAB = box(0, 13, 0, 16, 16, 16);

    public static RegistryObject<Block> register(DeferredRegister<Block> blocks, DeferredRegister<Item> items) {
        RegistryObject<Block> table = blocks.register("research_table", ResearchTableBlock::new);
        items.register("research_table", () -> new BlockItem(table.get(), new Item.Properties()));
        return table;
    }

    private ResearchTableBlock() {
        super(Properties.of().strength(1.5F).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(NORTH, false).setValue(EAST, false)
                .setValue(SOUTH, false).setValue(WEST, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = defaultBlockState();
        for (var side : Direction.Plane.HORIZONTAL) {
            var neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), neighbor.is(this));
        }
        return state;
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                                LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side.getAxis().isHorizontal()
                ? state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), neighbor.is(this)) : state;
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        var rotated = state;
        for (var side : Direction.Plane.HORIZONTAL) {
            rotated = rotated.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(rotation.rotate(side)),
                    state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side)));
        }
        return rotated;
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case LEFT_RIGHT -> state.setValue(NORTH, state.getValue(SOUTH)).setValue(SOUTH, state.getValue(NORTH));
            case FRONT_BACK -> state.setValue(WEST, state.getValue(EAST)).setValue(EAST, state.getValue(WEST));
            case NONE -> state;
        };
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = SLAB;
        if (!state.getValue(NORTH)) shape = Shapes.or(shape, box(1, 10, 1, 15, 13, 4));
        if (!state.getValue(SOUTH)) shape = Shapes.or(shape, box(1, 10, 12, 15, 13, 15));
        if (!state.getValue(WEST)) shape = Shapes.or(shape, box(1, 10, 1, 4, 13, 15));
        if (!state.getValue(EAST)) shape = Shapes.or(shape, box(12, 10, 1, 15, 13, 15));
        if (!state.getValue(NORTH)) {
            if (!state.getValue(WEST)) shape = Shapes.or(shape, box(1, 0, 1, 4, 11, 4));
            if (!state.getValue(EAST)) shape = Shapes.or(shape, box(12, 0, 1, 15, 11, 4));
        }
        if (!state.getValue(SOUTH)) {
            if (!state.getValue(WEST)) shape = Shapes.or(shape, box(1, 0, 12, 4, 11, 15));
            if (!state.getValue(EAST)) shape = Shapes.or(shape, box(12, 0, 12, 15, 11, 15));
        }
        return shape;
    }
}
