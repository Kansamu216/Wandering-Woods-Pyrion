package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.items.IItemHandler;

/** A single cluster. Only occupied racks schedule work, and only the dried batch can be pulled. */
final class FruitRack extends BaseEntityBlock {
    private static final MapCodec<FruitRack> CODEC = simpleCodec(p -> new FruitRack());
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    static final int INTERVAL = 20, SECONDS = 60;
    private static final VoxelShape X = box(1, 0, 3, 15, 16, 13);
    private static final VoxelShape Z = box(3, 0, 1, 13, 16, 15);

    FruitRack() {
        super(Properties.ofFullCopy(Blocks.OAK_PLANKS).strength(1.2f).sound(PyrionSounds.WOOD).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(STAGE, 0));
    }

    @Override protected MapCodec<FruitRack> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Batch(pos, state); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STAGE);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? X : Z;
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Pyrion.DRIFTFRUIT.get().asItem())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!player.mayBuild() || state.getValue(STAGE) != 0) return ItemInteractionResult.FAIL;
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof Batch rack) {
            if (!rack.insertItem(0, stack.copyWithCount(1), false).isEmpty()) return ItemInteractionResult.FAIL;
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, .6f, .9f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                                          BlockHitResult hit) {
        if (!player.mayBuild() || !player.getMainHandItem().isEmpty() || state.getValue(STAGE) == 0)
            return InteractionResult.PASS;
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof Batch rack && !rack.fruit.isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, rack.take());
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, .55f, 1f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof Batch rack) {
            popResource(level, pos, rack.fruit);
            rack.fruit = ItemStack.EMPTY;
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof Batch rack && rack.fresh()) {
            var above = pos.above();
            // Height updates synchronously, even on the tick a player puts up a roof.
            if (level.isDay() && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= above.getY()
                    && level.canSeeSky(above) && !(level.isRaining()
                    && level.getBiome(above).value().hasPrecipitation())) rack.dry();
            rack.schedule();
        }
    }

    static final class Batch extends BlockEntity implements IItemHandler {
        private ItemStack fruit = ItemStack.EMPTY;
        private int seconds;

        Batch(BlockPos pos, BlockState state) {
            super(Pyrion.RACK_BATCH.get(), pos, state);
        }

        private boolean fresh() { return fruit.is(Pyrion.DRIFTFRUIT.get().asItem()); }

        @Override public void onLoad() {
            super.onLoad();
            if (level instanceof ServerLevel) {
                syncStage();
                schedule();
            }
        }

        private void schedule() {
            if (fresh() && level instanceof ServerLevel server
                    && !server.getBlockTicks().hasScheduledTick(worldPosition, Pyrion.FRUIT_RACK.get()))
                server.scheduleTick(worldPosition, Pyrion.FRUIT_RACK.get(), INTERVAL);
        }

        private void syncStage() {
            int stage = fruit.isEmpty() ? 0 : !fresh() ? 3 : seconds >= SECONDS / 2 ? 2 : 1;
            var state = getBlockState();
            if (level instanceof ServerLevel && state.getValue(STAGE) != stage)
                level.setBlockAndUpdate(worldPosition, state.setValue(STAGE, stage));
        }

        void dry() {
            if (!fresh()) return;
            if (++seconds >= SECONDS) {
                fruit = new ItemStack(Pyrion.DRIED_DRIFTFRUIT.get());
                seconds = 0;
            }
            syncStage();
            setChanged();
        }

        private ItemStack take() {
            var result = fruit;
            fruit = ItemStack.EMPTY;
            seconds = 0;
            syncStage();
            setChanged();
            return result;
        }

        @Override public int getSlots() { return 1; }
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return slot == 0 ? fruit : ItemStack.EMPTY; }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && stack.is(Pyrion.DRIFTFRUIT.get().asItem());
        }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (isRemoved() || !fruit.isEmpty() || !isItemValid(slot, stack)) return stack;
            if (!simulate) {
                fruit = stack.copyWithCount(1);
                seconds = 0;
                syncStage();
                setChanged();
                schedule();
            }
            return stack.copyWithCount(stack.getCount() - 1);
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (isRemoved() || slot != 0 || amount <= 0 || !fruit.is(Pyrion.DRIED_DRIFTFRUIT.get()))
                return ItemStack.EMPTY;
            return simulate ? fruit.copy() : take();
        }

        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            if (!fruit.isEmpty()) tag.put("Fruit", fruit.save(registries));
            tag.putInt("Sun", seconds);
        }

        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            fruit = ItemStack.parseOptional(registries, tag.getCompound("Fruit"));
            seconds = fresh() ? Math.clamp(tag.getInt("Sun"), 0, SECONDS - 1) : 0;
        }
    }
}
