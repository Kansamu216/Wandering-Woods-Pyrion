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
    static final BooleanProperty WIDE = BooleanProperty.create("wide");

    static net.minecraft.core.Direction partnerDirection(BlockState state) {
        var direction = state.getValue(FACING);
        return state.getValue(WIDE) ? direction.getCounterClockWise() : direction;
    }

    KilnBlock() {
        super(Properties.of().strength(3).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).lightLevel(state -> state.getValue(LIT) ? 12 : 0));
        registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(WIDE, false));
    }
    @Override protected MapCodec<KilnBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
            net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        if (!state.getValue(KilnBlock.WIDE)) return net.minecraft.world.phys.shapes.Shapes.block();
        return KilnShapes.shape(0, state.getValue(FACING).getOpposite());
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT, WIDE); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) { var facing = ctx.getHorizontalDirection();
        var next = ctx.getClickedPos().relative(facing.getCounterClockWise());
        if (!ctx.getLevel().isLoaded(next) || !ctx.getLevel().getWorldBorder().isWithinBounds(next)
                || !ctx.getLevel().getBlockState(next).canBeReplaced()) return null;
        return defaultBlockState().setValue(FACING, facing).setValue(WIDE, true); }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide) {
            var facing = state.getValue(FACING);
            level.setBlock(pos.relative(partnerDirection(state)), Pyrion.HOOD.get().defaultBlockState().setValue(OutletBlock.FACING, facing).setValue(WIDE, state.getValue(WIDE)), Block.UPDATE_ALL);
        }
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Kiln(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Pyrion.KILN_BE.get(), Kiln::tick);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && !state.is(next.getBlock())) {
            var facing = state.getValue(FACING);
            var hood = pos.relative(partnerDirection(state));
            var part = level.getBlockState(hood);
            if (part.is(Pyrion.HOOD.get()) && part.getValue(OutletBlock.FACING) == facing && part.getValue(WIDE).equals(state.getValue(WIDE))) level.removeBlock(hood, false);
            if (level.getBlockEntity(pos) instanceof Kiln kiln) kiln.removeContents();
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
        if (level.getBlockState(pos.relative(partnerDirection(state))).is(Pyrion.HOOD.get())) return openMenu(level, pos, player);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Kiln kiln) player.displayClientMessage(kiln.status(), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockState(pos.relative(partnerDirection(state))).is(Pyrion.HOOD.get())) {
            openMenu(level, pos, player);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!stack.is(Pyrion.TOTEM.get()) && !stack.is(Pyrion.CRYSTAL.get()) && Kiln.burnTime(stack) <= 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Kiln kiln) {
            if (stack.is(Pyrion.TOTEM.get())) kiln.activate(player);
            else kiln.insert(player, stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        if (state.getValue(WIDE)) {
            var pot = pos.relative(partnerDirection(state));
            if (random.nextInt(3) == 0 && level.getBlockState(pot.above()).isAir()) {
                level.addParticle(ParticleTypes.SMOKE, pot.getX() + .5, pot.getY() + 1.02, pot.getZ() + .5, 0, .04, 0);
            }
            return;
        }
        var front = state.getValue(FACING).getOpposite();
        var mouth = net.minecraft.world.phys.Vec3.atCenterOf(pos).add(front.getStepX()*0.51, -0.17, front.getStepZ()*0.51);

        level.addParticle(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 0, 0.015, 0);
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, pos.getX()+0.5, pos.getY()+1.05, pos.getZ()+0.5, 0, 0.04, 0);
    }
}