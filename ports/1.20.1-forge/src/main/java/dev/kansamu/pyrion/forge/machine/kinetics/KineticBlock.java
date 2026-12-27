package dev.kansamu.pyrion.forge.machine.kinetics;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Loader-local kinetic block used by the Forge 1.20.1 workshop slice.
 * The block deliberately keeps the existing resource model and stores motion
 * in its block entity so it can be upgraded to a renderer-backed implementation
 * without changing the survival behavior.
 */
public final class KineticBlock extends BaseEntityBlock {
    public enum Kind {
        DRIVE_SHAFT,
        GEARBOX,
        WATER_WHEEL,
        HAND_CRANK,
        SAIL_HUB
    }

    private final Kind kind;

    public KineticBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KineticBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, PyrionForgeMachineRegistries.KINETIC_BLOCK_ENTITY,
                        KineticBlockEntity::serverTick);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (kind) {
            case DRIVE_SHAFT -> Block.box(0, 5, 5, 16, 11, 11);
            case HAND_CRANK -> Block.box(2, 2, 2, 14, 14, 14);
            default -> Block.box(0, 0, 0, 16, 16, 16);
        };
    }

    @Override
    public InteractionResult use(
            BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof KineticBlockEntity kinetic)) {
            return InteractionResult.PASS;
        }
        if (kind == Kind.HAND_CRANK && !player.isSpectator()) {
            if (!level.isClientSide) {
                kinetic.crank();
                player.causeFoodExhaustion(.15F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable(
                    "block.%s.kinetic_status".formatted(PyrionIds.MOD_ID),
                    kinetic.speed(), kinetic.work()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

}
