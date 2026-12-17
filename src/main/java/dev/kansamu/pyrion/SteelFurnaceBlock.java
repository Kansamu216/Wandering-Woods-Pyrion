package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;

class SteelFurnaceBlock extends BaseEntityBlock {
    static final MapCodec<SteelFurnaceBlock> CODEC = simpleCodec(SteelFurnaceBlock::new);
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty LIT = BlockStateProperties.LIT;

    static final int CELLS = 3 * 2 * 3, CORE = 1, PORT = 5;
    static final IntegerProperty CELL = IntegerProperty.create("cell", 0, CELLS - 1);

    SteelFurnaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(CELL, CORE));
    }

    static Properties settings() {
        return Properties.ofFullCopy(Blocks.BLAST_FURNACE).sound(PyrionSounds.BRONZE).noOcclusion().pushReaction(PushReaction.BLOCK)
                .lightLevel(state -> state.getValue(LIT) ? 11 : 0);
    }

    @Override protected MapCodec<SteelFurnaceBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT, CELL); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction front = context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        for (int i = 0; i < CELLS; i++) {
            BlockPos cell = location(origin, front, i);
            if (!level.isLoaded(cell) || level.isOutsideBuildHeight(cell) || !level.getWorldBorder().isWithinBounds(cell)
                    || !level.getBlockState(cell).canBeReplaced(context)) return null;
            BlockState part = defaultBlockState().setValue(FACING, front).setValue(CELL, i);
            if (!level.isUnobstructed(part, cell, net.minecraft.world.phys.shapes.CollisionContext.empty())) return null;
        }
        return defaultBlockState().setValue(FACING, front).setValue(CELL, CORE);
    }
    static BlockPos location(BlockPos origin, Direction front, int cell) {
        return origin.relative(front.getClockWise(), cell % 3 - 1).relative(front.getOpposite(), cell / 3 % 2).above(cell / 6);
    }

    static BlockPos controller(BlockPos pos, BlockState state) {
        int cell = state.getValue(CELL);
        return pos.subtract(location(BlockPos.ZERO, state.getValue(FACING), cell));
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity entity, ItemStack stack) {
        if (level.isClientSide || state.getValue(CELL) != CORE) return;
        for (int i = 0; i < CELLS; i++) {
            if (i != CORE) level.setBlock(location(pos, state.getValue(FACING), i), state.setValue(CELL, i), Block.UPDATE_ALL);
        }
    }

    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return ForgeShapes.shape(state.getValue(CELL), state.getValue(FACING));
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(CELL) == CORE ? new SteelFurnace(pos, state) : WorkshopPort.create(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Pyrion.STEEL_FURNACE_BE.get(), SteelFurnace::tick);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (FluidUtil.getFluidHandler(stack).isPresent()) {
            if (!level.isClientSide && level.isLoaded(controller(pos, state))
                && level.getBlockEntity(controller(pos, state)) instanceof SteelFurnace furnace) {
                FluidUtil.interactWithFluidHandler(player, hand, furnace.inlet());
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.isLoaded(controller(pos, state))
                && level.getBlockEntity(controller(pos, state)) instanceof SteelFurnace furnace) {
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new SteelFurnaceMenu(id, inventory, furnace.inventory, furnace.data),
                    Component.translatable("block.pyrion.pyrion_blast_furnace")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!moving && !level.isClientSide && !state.is(next.getBlock())) {
            BlockPos root = controller(pos, state);
            BlockState core = level.getBlockState(root);
            if (pos.equals(root)) {
                for (int i = 0; i < CELLS; i++) {
                    if (i == CORE) continue;
                    BlockPos part = location(root, state.getValue(FACING), i);
                    BlockState other = level.getBlockState(part);
                    if (other.is(this) && other.getValue(CELL) == i && other.getValue(FACING) == state.getValue(FACING)) level.removeBlock(part, false);
                }
            } else if (core.is(this) && core.getValue(CELL) == CORE && core.getValue(FACING) == state.getValue(FACING)) level.removeBlock(root, false);
        }
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof SteelFurnace furnace) {
            Containers.dropContents(level, pos, furnace.inventory);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || state.getValue(CELL) != CORE) return;
        if (state.getValue(CELL) == CORE) {
            Direction rear = state.getValue(FACING).getOpposite();
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX()+.5+rear.getStepX()*.5,
                    pos.getY()+1.05, pos.getZ()+.5+rear.getStepZ()*.5, 0, .025, 0);
            return;
        }
        Direction front = state.getValue(FACING);
        double x = pos.getX() + .5 + front.getStepX() * .53;
        double z = pos.getZ() + .5 + front.getStepZ() * .53;
        level.addParticle(ParticleTypes.SMALL_FLAME, x, pos.getY() + .3, z, 0, .01, 0);
    }
}
