package dev.kansamu.pyrion.forge.anvil;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge1201.audio.ForgeAudioEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraftforge.common.util.ForgeSoundType;

public final class BenchAnvil extends BaseEntityBlock {
    static final TagKey<Item> RAW_PYRION = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "raw_materials/pyrion"));
    private static final VoxelShape SHAPE = Shapes.or(box(2, 0, 2, 14, 10, 14), box(1, 10, 3, 15, 13, 13));

    public BenchAnvil() {
        super(Properties.of().strength(2.5f).sound(new ForgeSoundType(.85f, 1,
                ForgeAudioEvents.get("material.wood_break"), ForgeAudioEvents.get("material.wood_step"),
                ForgeAudioEvents.get("material.wood_place"), ForgeAudioEvents.get("material.wood_hit"),
                ForgeAudioEvents.get("material.wood_place"))).noOcclusion().pushReaction(PushReaction.BLOCK));
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Work(pos, state); }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                           InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof Work work) || !player.mayBuild()) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(PyrionForgeRegistries.SMITHING_HAMMER.get())) {
            return SmithingHammer.start(player, hand, work);
        }
        if (stack.isEmpty()) {
            if (hand != InteractionHand.MAIN_HAND || work.piece.isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide) {
                player.setItemInHand(hand, work.take());
                level.playSound(null, pos, ForgeAudioEvents.get("workshop.release").get(), SoundSource.BLOCKS, .5f, 1.1f);
            }
        } else {
            if (!work.piece.isEmpty() || Work.hits(stack) == 0) return InteractionResult.PASS;
            if (!level.isClientSide) {
                work.insert(player.getAbilities().instabuild ? stack.copyWithCount(1) : stack.split(1));
                level.playSound(null, pos, ForgeAudioEvents.get("workshop.fit").get(), SoundSource.BLOCKS, .5f, 1.15f);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!moving && !state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof Work work) {
            Block.popResource(level, pos, work.piece);
            work.piece = ItemStack.EMPTY;
        }
        super.onRemove(state, level, pos, next, moving);
    }

    enum Job {
        COPPER(Items.COPPER_INGOT, PyrionForgeRegistries.COPPER_PLATE.get(), 2),
        IRON(Items.IRON_INGOT, PyrionForgeRegistries.IRON_PLATE.get(), 3),
        POWDER(PyrionForgeContentCoverageRegistries.STREAK_HEART.get(), PyrionForgeContentCoverageRegistries.STREAK_POWDER.get(), 3),
        CRUSH(PyrionForgeRegistries.RAW_PYRION.get(), PyrionForgeRegistries.CRUSHED_RAW_PYRION.get(), 2);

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

    public static final class Work extends BlockEntity {
        private ItemStack piece = ItemStack.EMPTY;
        private int blows;
        private long lastHit = Long.MIN_VALUE;

        public Work(BlockPos pos, BlockState state) { super(PyrionForgeContentCoverageRegistries.ANVIL_WORK.get(), pos, state); }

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
                case CRUSH -> ForgeAudioEvents.get("material.ore_break").get();
                case POWDER -> ForgeAudioEvents.get("forge.powder").get();
                case COPPER, IRON -> ForgeAudioEvents.get(blows == 0 ? "forge.plateout" : "workshop.strike").get();
            };
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, .46f, pitch);
            sync();
            return true;
        }

        private void sync() {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.put("Piece", piece.save(new CompoundTag()));
            tag.putInt("Blows", blows);
        }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            piece = ItemStack.of(tag.getCompound("Piece"));
            blows = workable() ? Mth.clamp(tag.getInt("Blows"), 0, hits(piece) - 1) : 0;
        }

        @Override public CompoundTag getUpdateTag() {
            return saveWithoutMetadata();
        }

        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
