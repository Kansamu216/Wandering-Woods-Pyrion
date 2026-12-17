package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** North-facing layout. The front middle cell anchors the bowl between the two stations. */
class MechanicalBrewPot extends WorkshopFrame {
    static final int WATER_CELL = 2;
    static final int HOPPER = 6;
    private static final IntegerProperty SECTION = IntegerProperty.create("cell", 0, 11);
    private static final VoxelShape[][] SHAPES = WorkshopShapes.build(3, 2, 2, new int[][] {
            {2,0,3,46,4,29}, {16,4,7,32,19,23}, {13,7,10,35,18,20}, {19,7,4,29,18,26},
            {0,5,5,13,11,11}, {35,5,5,48,11,11}, {21,5,24,27,11,32},
            {35,4,2,45,7,13}, {38,12,6,42,18,10}, {34,16,7,41,21,19},
            {5,4,7,11,24,14}, {2,25,2,14,32,14}, {6,21,5,17,26,13},
            {5,4,17,11,27,23}, {7,24,18,24,28,23}, {21,22,13,27,28,21},
            {23,17,14,25,23,16}, {36,4,17,44,22,25}, {30,18,18,39,22,23}
    });

    MechanicalBrewPot() { super(settings(), 3, 2, 2); }

    @Override protected MapCodec<MechanicalBrewPot> codec() { return MapCodec.unit(() -> this); }
    @Override IntegerProperty cellProperty() { return SECTION; }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SECTION)][state.getValue(FACING).get2DDataValue()];
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        int cell = state.getValue(SECTION);
        if (cell == anchor) return new Apothecary.Contents(pos, state);
        if (cell == WATER_CELL || cell == backPort() || cell == HOPPER) return new WorkshopPort(pos, state);
        return null;
    }

    WorkshopFace contact(BlockState state, Direction side) {
        var front = state.getValue(FACING);
        int cell = state.getValue(SECTION);
        if (cell == 0 && side == front.getCounterClockWise()) return WorkshopFace.POWER;
        if (cell == WATER_CELL) {
            if (side == front.getClockWise()) return WorkshopFace.WATER_IN;
            if (side == front) return WorkshopFace.FEED;
            if (side == Direction.DOWN) return WorkshopFace.PRODUCT;
        }
        if (cell == HOPPER && side == Direction.UP) return WorkshopFace.FEED;
        if (cell == backPort() && side == front.getOpposite()) return WorkshopFace.FLUID_IN;
        return null;
    }

    static IItemHandler items(Level level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
        WorkshopFace face = side == null ? null : WorkshopFace.at(state, side);
        if (side == null && state.getValue(SECTION) != ((MechanicalBrewPot) state.getBlock()).anchor) return null;
        if (side != null && face != WorkshopFace.FEED && face != WorkshopFace.PRODUCT) return null;
        return machine(level, pos) instanceof Apothecary.Contents pot ? pot.port(face, side) : null;
    }

    static IFluidHandler fluids(Level level, BlockPos pos, BlockState state, BlockEntity entity, Direction side) {
        if (side == null || !(entity instanceof WorkshopPort)) return null;
        var face = WorkshopFace.at(state, side);
        if (face != WorkshopFace.WATER_IN && face != WorkshopFace.FLUID_IN) return null;
        if (!(machine(level, pos) instanceof Apothecary.Contents pot)) return null;
        return WorkshopPort.bind(entity, pot, pot.inlet(face));
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                         Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(machine(level, pos) instanceof Apothecary.Contents pot)) return ItemInteractionResult.FAIL;
        return Apothecary.place(stack, state, level, pot.getBlockPos(), player, hand, hit);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                                          BlockHitResult hit) {
        if (!(machine(level, pos) instanceof Apothecary.Contents pot)) return InteractionResult.PASS;
        return Apothecary.lift(state, level, pot.getBlockPos(), player, hit);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof Apothecary.Contents pot) pot.mix();
    }
}
