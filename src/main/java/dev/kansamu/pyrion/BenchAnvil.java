package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class BenchAnvil extends BaseEntityBlock {
    static final TagKey<Item> RAW_PYRION = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "raw_materials/pyrion"));
    private static final MapCodec<BenchAnvil> CODEC = MapCodec.unit(BenchAnvil::new);
    private static final VoxelShape SHAPE = Shapes.or(box(2, 0, 2, 14, 10, 14), box(1, 10, 3, 15, 13, 13));

    BenchAnvil() {
        super(Properties.of().strength(2.5f).sound(PyrionSounds.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
    }

    @Override protected MapCodec<BenchAnvil> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Work(pos, state); }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (Work.hits(stack) == 0 || !(level.getBlockEntity(pos) instanceof Work work) || !work.piece.isEmpty()) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && player.mayBuild()) {
            work.insert(stack.consumeAndReturn(1, player));
            level.playSound(null, pos, PyrionSounds.WORKSHOP_FIT.get(), SoundSource.BLOCKS, .5f, 1.15f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                                          BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof Work work) || work.piece.isEmpty()
                || !player.getMainHandItem().isEmpty() || !player.mayBuild()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            player.setItemInHand(InteractionHand.MAIN_HAND, work.take());
            level.playSound(null, pos, PyrionSounds.WORKSHOP_RELEASE.get(), SoundSource.BLOCKS, .5f, 1.1f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!moving && !state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof Work work) {
            Block.popResource(level, pos, work.piece);
            work.piece = ItemStack.EMPTY;
        }
        super.onRemove(state, level, pos, next, moving);
    }

    enum Job {
        COPPER(Items.COPPER_INGOT, Pyrion.COPPER_PLATE.get(), 2),
        IRON(Items.IRON_INGOT, Pyrion.IRON_PLATE.get(), 3),
        POWDER(RegionalCraft.HEART.get(), RegionalCraft.POWDER.get(), 3),
        CRUSH(Pyrion.RAW.get(), Pyrion.CRUSHED.get(), 2);

        private final Item input;
        final Item result;
        final int hits;

        Job(Item input, Item result, int hits) {
            this.input = input;
            this.result = result;
            this.hits = hits;
        }

        Ingredient ingredient() {
            return this == CRUSH ? Ingredient.of(RAW_PYRION) : Ingredient.of(input);
        }

        static Job match(ItemStack stack) {
            if (stack.is(COPPER.input)) return COPPER;
            if (stack.is(IRON.input)) return IRON;
            if (stack.is(POWDER.input)) return POWDER;
            if (stack.is(RAW_PYRION) && !stack.is(CRUSH.result)) return CRUSH;
            return null;
        }
    }

    static final class Work extends BlockEntity {
        private ItemStack piece = ItemStack.EMPTY;
        private int blows;
        private long lastHit = Long.MIN_VALUE;

        Work(BlockPos pos, BlockState state) { super(Pyrion.ANVIL_WORK.get(), pos, state); }

        static int hits(ItemStack item) {
            var job = Job.match(item);
            return job == null ? 0 : job.hits;
        }

        ItemStack piece() { return piece; }
        boolean workable() { return hits(piece) > 0; }
        float fraction() { return workable() ? (float) blows / hits(piece) : 1f; }

        private void insert(ItemStack input) {
            piece = input;
            blows = 0;
            sync();
        }

        private ItemStack take() {
            var result = piece;
            insert(ItemStack.EMPTY);
            return result;
        }

        boolean strike() {
            var job = Job.match(piece);
            if (job == null || level == null || level.isClientSide || lastHit == level.getGameTime()) return false;
            lastHit = level.getGameTime();
            blows++;
            float pitch = (job == Job.COPPER ? 1.15f : .85f) + .22f * blows / job.hits;
            if (blows == job.hits) {
                piece = new ItemStack(job.result);
                blows = 0;
            }
            var sound = switch (job) {
                case CRUSH -> PyrionSounds.MATERIAL_ORE_BREAK.get();
                case POWDER -> AudioBank.get("forge.powder");
                case COPPER, IRON -> blows == 0 ? AudioBank.get("forge.plateout") : PyrionSounds.WORKSHOP_STRIKE.get();
            };
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, .46f, pitch);
            sync();
            return true;
        }

        private void sync() {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.put("Piece", piece.saveOptional(registries));
            tag.putInt("Blows", blows);
        }

        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            piece = ItemStack.parseOptional(registries, tag.getCompound("Piece"));
            blows = workable() ? Math.clamp(tag.getInt("Blows"), 0, hits(piece) - 1) : 0;
        }

        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }

        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
