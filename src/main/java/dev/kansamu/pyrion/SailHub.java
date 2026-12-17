package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;

class SailHub extends Block implements EntityBlock {
    static boolean bearing(BlockState state) {
        return state.is(Pyrion.HUB.get()) || state.is(Pyrion.PRECISION_HUB.get());
    }

    static final int DROP = 1;

    @Override public boolean triggerEvent(BlockState state, Level world, BlockPos pos, int id, int data) {
        if (id != DROP || !state.is(Pyrion.STILL.get())) return super.triggerEvent(state, world, pos, id, data);
        if (!(world.getBlockEntity(pos) instanceof SailRotor pot)) return false;
        if (world.isClientSide && pot.dropTicks == 0) {
            pot.dropTicks = SailRotor.DROP_TIME;
            WorkshopAudio.accent(world, pos, PyrionSounds.WORKSHOP_DROP.get(), .48f, 15);
        }
        return true;
    }

    static final DirectionProperty FRONT = BlockStateProperties.FACING;
    static final BooleanProperty TOP = BooleanProperty.create("top");

    SailHub() {
        super(Properties.of().strength(2).sound(PyrionSounds.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(TOP, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FRONT, TOP);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FRONT, context.getClickedFace());
    }

    @Override public void setPlacedBy(Level world, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        if (this == Pyrion.STILL.get()) world.setBlockAndUpdate(pos.above(), state.setValue(TOP, true));
    }

    @Override protected BlockState updateShape(BlockState state, net.minecraft.core.Direction side, BlockState adjacent,
            net.minecraft.world.level.LevelAccessor world, BlockPos pos, BlockPos neighbor) {
        if (this == Pyrion.STILL.get() && side == (state.getValue(TOP) ? net.minecraft.core.Direction.DOWN : net.minecraft.core.Direction.UP)
                && (!adjacent.is(this) || adjacent.getValue(TOP) == state.getValue(TOP))) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, side, adjacent, world, pos, neighbor);
    }

    @Override public BlockState playerWillDestroy(Level world, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        if (state.getValue(TOP) && player.isCreative() && world.getBlockState(pos.below()).is(this)
                && world.getBlockState(pos.below()).getValue(CondenserBlock.CELL) == 0) {
            world.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
        }
        return super.playerWillDestroy(world, pos, state, player);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(TOP) ? null : new SailRotor(pos, state);
    }

    @Override protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return net.minecraft.world.InteractionResult.PASS;
        if (world instanceof net.minecraft.server.level.ServerLevel server
                && world.getBlockEntity(this instanceof CondenserBlock ? CondenserBlock.root(pos, state) : pos) instanceof SailRotor rotor) {
            WorkshopReading.note(player, Pyrion.WRENCH.get(), pos, rotor.inspect(server));
            PyrionSounds.gauge(player, rotor.step == 0 ? .94f : 1.15f);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(world.isClientSide);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == Pyrion.ROTOR.get() ? (world, pos, block, entity) -> ((SailRotor) entity).tick() : null;
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!moving && !level.isClientSide && !next.is(this) && level.getBlockEntity(pos) instanceof SailRotor rotor && rotor.assembly != null) {
            var saved = rotor.assembly;
            rotor.assembly = null;
            for (var part : saved.parts().values()) popResource(level, pos, new ItemStack(part.getBlock()));
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
