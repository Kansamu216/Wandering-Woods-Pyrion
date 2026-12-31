package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

final class GroveThreshold extends Block implements EntityBlock {
    private static final MapCodec<GroveThreshold> CODEC = simpleCodec(GroveThreshold::new);

    GroveThreshold() {
        this(Properties.ofFullCopy(Blocks.OAK_PLANKS).lightLevel(state -> 5));
    }

    private GroveThreshold(Properties properties) { super(properties); }
    @Override protected MapCodec<GroveThreshold> codec() { return CODEC; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Gate(pos, state); }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        return bind(stack, level, pos, player, hand);
    }

    static final class Board extends Block {
        private static final MapCodec<Board> CODEC = simpleCodec(Board::new);

        Board(Properties properties) { super(properties); }
        @Override protected MapCodec<Board> codec() { return CODEC; }

        @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                            Player player, InteractionHand hand, BlockHitResult hit) {
            return bind(stack, level, pos, player, hand);
        }
    }

    private static ItemInteractionResult bind(ItemStack stack, Level level, BlockPos clicked, Player player,
                                               InteractionHand hand) {
        if (!stack.is(Items.COMPASS) || stack.has(DataComponents.LODESTONE_TRACKER)
                || (level.dimension() != Level.OVERWORLD && level.dimension() != GroveTravel.WOODS)
                || player.isSpectator()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        var pos = GroveFrame.threshold(level, clicked);
        if (pos == null || (pos.equals(clicked) && !GroveFrame.matches(level, pos))) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server) {
            if (!server.mayInteract(player, clicked) || !server.mayInteract(player, pos)
                    || player.getItemInHand(hand) != stack) return ItemInteractionResult.FAIL;
            var bound = stack.copyWithCount(1);
            // A wooden threshold isn't a lodestone POI. Keep the recorded position while unloaded.
            bound.set(DataComponents.LODESTONE_TRACKER,
                    new LodestoneTracker(Optional.of(GlobalPos.of(level.dimension(), pos.immutable())), false));
            bound.set(DataComponents.ITEM_NAME, Pyrion.GROVE_SILL.get().getName().copy()
                    .append(" · ").append(Items.COMPASS.getDescription()));
            var inventory = player.getInventory();
            if ((stack.getCount() > 1 || player.hasInfiniteMaterials())
                    && inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(bound) < 0) {
                return ItemInteractionResult.FAIL;
            }
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, bound));
            server.playSound(null, pos, PyrionSounds.GROVE_CACHE.get(), SoundSource.BLOCKS, .4f, 1.15f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(8) != 0 || !(level.getBlockEntity(pos) instanceof Gate gate)) return;
        var across = gate.visibleFrame(level.getGameTime());
        if (across == null) return;
        var normal = across.getClockWise();
        double x = random.nextBoolean() ? -.26 : 1.26;
        double z = random.nextDouble() * 1.4 - .7;
        level.addParticle(Pyrion.GROVE_FIREFLY.get(),
                pos.getX() + .5 + x * across.getStepX() + z * normal.getStepX(),
                pos.getY() + 1.1 + random.nextDouble() * .55,
                pos.getZ() + .5 + x * across.getStepZ() + z * normal.getStepZ(), 0, 0, 0);
    }

    // No server ticker or saved state. The server always checks the actual frame on use.
    static final class Gate extends BlockEntity {
        private long nextCheck;
        private long assembledAt;
        private Direction across;

        Gate(BlockPos pos, BlockState state) { super(Pyrion.GROVE_GATE.get(), pos, state); }

        Direction visibleFrame(long now) {
            if (level == null) return null;
            if (now >= nextCheck || now < nextCheck - 4) {
                var frame = GroveFrame.orientation(level, worldPosition);
                if (frame != null && (frame != across || now < assembledAt)) assembledAt = now;
                across = frame;
                nextCheck = now + 4;
            }
            return across;
        }

        float opening(long now, float partial) {
            float t = Mth.clamp((now - assembledAt + partial) / 24f, 0, 1);
            return t * t * (3 - 2 * t);
        }
    }
}
