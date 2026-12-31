package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;

/** These world-generated caches always contain seawater. Their seal belongs to the site. */
final class LossaCache extends RainCache {
    static final BooleanProperty ACTIVE = BlockStateProperties.LIT;

    LossaCache() {
        super(Properties.of().strength(-1, 3600000).noOcclusion().sound(PyrionSounds.WOOD)
                .pushReaction(PushReaction.BLOCK).lightLevel(s -> s.getValue(ACTIVE) || s.getValue(STAGE) == 1 ? 15 :
                        s.getValue(STAGE) == 2 ? (s.getValue(RICH) ? 12 : 2) : 10));
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override protected FluidState getFluidState(BlockState state) {
        return Fluids.WATER.getSource(false);
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
                                               LevelAccessor level, BlockPos pos, BlockPos adjacent) {
        level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, direction, neighbour, level, pos, adjacent);
    }

    @Override String sealedHint() { return "pyrion.lossa_cache.sealed"; }

    @Override ResourceKey<LootTable> lootAt(BlockPos pos, boolean rich) {
        if (rich) {
            var trial = LossaTrials.at(pos);
            return trial == null ? null : trial.loot;
        }
        for (var site : LossaSalvage.values()) if (site.pos.equals(pos)) return site.loot;
        return null;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (state.getValue(RICH) && state.getValue(STAGE) == 2 && !state.getValue(ACTIVE)
                && player.getMainHandItem().isEmpty() && level instanceof ServerLevel server
                && LossaSeals.embark(server, pos, player)) return InteractionResult.CONSUME;
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && !player.isSpectator()) FieldJournal.remember(player, "lossa");
        if (!state.getValue(RICH) && state.getValue(STAGE) == 2) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!state.getValue(RICH) || state.getValue(STAGE) == 1) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (state.getValue(ACTIVE)) {
            // Restore the watchdog if an older save retained only the active block state.
            if (level instanceof ServerLevel server && !server.getBlockTicks().hasScheduledTick(pos, this))
                server.scheduleTick(pos, this, 1);
            return ItemInteractionResult.CONSUME;
        }
        if (stack.isEmpty() && state.getValue(STAGE) == 2) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server && !player.isSpectator()) {
            var site = LossaTrials.at(pos);
            if (site != null && stack.is(Pyrion.TOTEM.get())) {
                if (site.duo() && state.getValue(STAGE) == 0 && !LossaSeals.visit(server).duetReady()) {
                    WorkshopReading.note(player, Component.translatable("pyrion.lossa_cache.finale"));
                } else if (!site.start(server)) WorkshopReading.note(player, Component.translatable("pyrion.lossa_cache.blocked"));
            } else {
                WorkshopReading.note(player, Component.translatable(sealedHint()));
            }
        }
        return level.isClientSide ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE)) return;
        var trial = LossaTrials.at(pos);
        if (trial != null && (trial.occupied(level) || !trial.arenaLoaded(level))) level.scheduleTick(pos, this, 40);
        else level.setBlockAndUpdate(pos, state.setValue(ACTIVE, false));
    }
}
