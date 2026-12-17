package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

final class KilnBlock extends BaseEntityBlock {
    static final MapCodec<KilnBlock> CODEC = simpleCodec(properties -> new KilnBlock());
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty LIT = BlockStateProperties.LIT;

    static final IntegerProperty CELL = SteelFurnaceBlock.CELL;
    static final int CORE = SteelFurnaceBlock.CORE;

    static BlockPos root(BlockPos pos, BlockState state) {
        return SteelFurnaceBlock.controller(pos, state);
    }

    static Kiln machine(Level level, BlockPos pos, BlockState state) {
        var root = root(pos, state);
        if (!level.isLoaded(root) || !(level.getBlockEntity(root) instanceof Kiln kiln)) return null;
        var core = kiln.getBlockState();
        return core.getValue(CELL) == CORE && core.getValue(FACING) == state.getValue(FACING) ? kiln : null;
    }

    KilnBlock() {
        super(Properties.of().strength(3).sound(PyrionSounds.CLAY).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).lightLevel(state -> state.getValue(LIT) ? 12 : 0));
        registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(CELL, CORE));
    }
    @Override protected MapCodec<KilnBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
            net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return RetortShapes.shape(state.getValue(CELL), state.getValue(FACING));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT, CELL); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var front = context.getHorizontalDirection().getOpposite();
        var level = context.getLevel();
        var core = defaultBlockState().setValue(FACING, front).setValue(CELL, CORE);
        for (int i = 0; i < SteelFurnaceBlock.CELLS; i++) {
            var pos = SteelFurnaceBlock.location(context.getClickedPos(), front, i);
            if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getBlockState(pos).canBeReplaced(context)
                    || !level.isUnobstructed(core.setValue(CELL, i), pos, net.minecraft.world.phys.shapes.CollisionContext.empty())) return null;
        }
        return core;
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && state.getValue(CELL) == CORE) {
            for (int i = 0; i < SteelFurnaceBlock.CELLS; i++) {
                if (i == CORE) continue;
                var part = SteelFurnaceBlock.location(pos, state.getValue(FACING), i);
                level.setBlock(part, state.setValue(CELL, i), Block.UPDATE_ALL);
            }
        }
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(CELL) == CORE ? new Kiln(pos, state) : WorkshopPort.create(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Pyrion.KILN_BE.get(), Kiln::tick);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!moving && !level.isClientSide && !state.is(next.getBlock())) {
            var center = root(pos, state);
            var front = state.getValue(FACING);
            if (center.equals(pos)) {
                if (level.getBlockEntity(pos) instanceof Kiln kiln) kiln.removeContents();
                for (int i = 0; i < SteelFurnaceBlock.CELLS; i++) {
                    if (i == CORE) continue;
                    var part = SteelFurnaceBlock.location(pos, front, i);
                    var other = level.getBlockState(part);
                    if (other.is(this) && other.getValue(CELL) == i && other.getValue(FACING) == front) level.removeBlock(part, false);
                }
            } else if (machine(level, pos, state) != null) level.removeBlock(center, false);
        }
        super.onRemove(state, level, pos, next, moving);
    }
    static InteractionResult openMenu(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Kiln kiln) {
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new KilnMenu(id, inventory, kiln,
                    new net.minecraft.world.inventory.ContainerData() {
                        @Override public int get(int index) { return kiln.menuValue(index); }
                        @Override public void set(int index, int value) { }
                        @Override public int getCount() { return 3; }
                    }), Component.translatable("block.pyrion.kiln_core")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return openMenu(level, root(pos, state), player);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        if (state.getValue(CELL) == CORE && random.nextInt(3) == 0) {
            var front = state.getValue(FACING);
            var vent = pos.getCenter().relative(front.getCounterClockWise(), .75).relative(front.getOpposite(), .875);
            level.addParticle(ParticleTypes.SMOKE, vent.x, pos.getY()+3, vent.z, 0, .055, 0);
        }
    }
}
