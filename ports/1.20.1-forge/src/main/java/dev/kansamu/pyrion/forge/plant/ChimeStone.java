package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

final class ChimeStone extends Block {
    @Override public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
        PlantBlocks.rest(world, pos, random);
    }

    private static final int REACH = 4;

    ChimeStone() {
        super(Properties.copy(Blocks.CALCITE).lightLevel(state -> state.getValue(LIT) ? 10 : 0));
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    static boolean resonates(ServerLevel level, BlockPos pos) {
        for (var sample : BlockPos.betweenClosed(pos.offset(-REACH, -REACH, -REACH), pos.offset(REACH, REACH, REACH))) {
            if (pos.distSqr(sample) <= REACH * REACH && level.hasChunkAt(sample)
                    && level.getBlockState(sample).is(PyrionForgeRegistries.RING_IRON_ORE.get())) return true;
        }
        return false;
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                                         Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && !state.getValue(LIT)) {
            boolean echo = resonates(server, pos);
            server.playSound(null, pos, echo ? PlantBlocks.sound("grove.echo") : PlantBlocks.sound("grove.tap"),
                    SoundSource.BLOCKS, .85f, echo ? 1.15f : .72f);
            if (echo) {
                server.setBlockAndUpdate(pos, state.setValue(LIT, true));
                server.scheduleTick(pos, this, 18);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlockAndUpdate(pos, state.setValue(LIT, false));
    }
}
