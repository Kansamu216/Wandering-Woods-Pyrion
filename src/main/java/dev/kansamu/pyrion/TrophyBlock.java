package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class TrophyBlock extends BaseEntityBlock {
    private static final MapCodec<TrophyBlock> CODEC = simpleCodec(TrophyBlock::new);
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 15, 15);
    static final int DURATION = 56;

    TrophyBlock() {
        this(Properties.of().strength(.8f, 12).sound(SoundType.DECORATED_POT)
                .noOcclusion().pushReaction(PushReaction.BLOCK));
    }

    private TrophyBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH));
    }

    @Override protected MapCodec<TrophyBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Display(pos, state); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                       Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Display display && display.ready()) {
            level.blockEvent(pos, this, 1, 0);
            boolean stag = state.is(Pyrion.STAG_TROPHY.get());
            var sound = stag ? PyrionSounds.STAG_BLOOM : PyrionSounds.GOLEM_LOCK;
            level.playSound(null, pos, sound.get(), SoundSource.BLOCKS, .35f, stag ? 1.25f : 1.1f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var mark = stack.get(Pyrion.HUNT_MARK.get());
        if (mark != null) {
            lines.add(Component.translatable(mark.first() ? "pyrion.trophy.first" : "pyrion.trophy.day", mark.day())
                    .withStyle(mark.first() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("pyrion.trophy.play").withStyle(ChatFormatting.DARK_GRAY));
    }

    static final class Display extends BlockEntity {
        private long started = -DURATION;

        Display(BlockPos pos, BlockState state) {
            super(Pyrion.TROPHY_DISPLAY.get(), pos, state);
        }

        float elapsed(float partial) {
            if (level == null) return DURATION;
            return Math.min(DURATION, level.getGameTime() - started + partial);
        }

        boolean ready() { return elapsed(0) >= DURATION; }

        @Override public boolean triggerEvent(int id, int data) {
            if (id != 1 || level == null) return false;
            started = level.getGameTime();
            return true;
        }

        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }

        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
