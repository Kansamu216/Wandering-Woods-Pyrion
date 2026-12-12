package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;

final class OutletBlock extends Block {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    OutletBlock() {
        super(Properties.of().strength(2).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(KilnBlock.WIDE, false).setValue(KilnBlock.LIT, false));
    }
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
            net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        if (!state.getValue(KilnBlock.WIDE)) return net.minecraft.world.phys.shapes.Shapes.block();
        return KilnShapes.shape(1, state.getValue(FACING).getOpposite());
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, KilnBlock.WIDE, KilnBlock.LIT); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, net.minecraft.world.level.Level level,
            net.minecraft.core.BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!state.is(Pyrion.HOOD.get())) return net.minecraft.world.InteractionResult.PASS;
        return KilnBlock.openMenu(level, pos.relative(KilnBlock.partnerDirection(state).getOpposite()), player);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (!state.is(Pyrion.HOOD.get())) return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        KilnBlock.openMenu(level, pos.relative(KilnBlock.partnerDirection(state).getOpposite()), player);
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && state.is(Pyrion.HOOD.get()) && !next.is(this)) {
            var facing = state.getValue(FACING);
            var core = pos.relative(KilnBlock.partnerDirection(state).getOpposite());
            var controller = level.getBlockState(core);
            if (!moving && controller.is(Pyrion.CORE.get()) && controller.getValue(KilnBlock.FACING) == facing && controller.getValue(KilnBlock.WIDE).equals(state.getValue(KilnBlock.WIDE))) {
                level.destroyBlock(core, true);
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
