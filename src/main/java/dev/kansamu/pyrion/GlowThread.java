package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

/** Trace only the shortest connected run to a guide lantern, including single steps. */
final class GlowThread extends CarpetBlock {
    private static final int SEARCH_LIMIT = 160;

    GlowThread() {
        super(Properties.ofFullCopy(Blocks.WHITE_CARPET).lightLevel(s -> s.getValue(LIT) ? 14 : 5));
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (player.isSpectator()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && !state.getValue(LIT) && illuminate(server, pos)) {
            level.playSound(null, pos, PyrionSounds.RESEARCH_BLOOM.get(), SoundSource.BLOCKS, .45f, 1.24f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private boolean illuminate(ServerLevel level, BlockPos start) {
        var queue = new ArrayDeque<BlockPos>();
        var previous = new HashMap<BlockPos, BlockPos>();
        queue.add(start);
        previous.put(start, start);
        while (!queue.isEmpty()) {
            var here = queue.removeFirst();
            for (var side : Direction.Plane.HORIZONTAL) {
                for (int step = -1; step <= 1; step++) {
                    var next = here.relative(side).above(step);
                    if (previous.containsKey(next) || !level.isLoaded(next)) continue;
                    var state = level.getBlockState(next);
                    if (state.is(Pyrion.LANTERN.get()) && state.getValue(PyrionLantern.MEMORY) == PyrionLantern.GUIDE) {
                        var path = new ArrayDeque<BlockPos>();
                        for (var cursor = here; !cursor.equals(start); cursor = previous.get(cursor)) {
                            path.addFirst(cursor);
                        }
                        path.addFirst(start);
                        int delay = 1;
                        for (var marker : path) {
                            level.scheduleTick(marker, this, delay);
                            delay += 3;
                        }
                        return true;
                    }
                    if (state.is(this) && previous.size() < SEARCH_LIMIT) {
                        previous.put(next, here);
                        queue.addLast(next);
                    }
                }
            }
        }
        return false;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean lit = !state.getValue(LIT);
        level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_CLIENTS);
        if (lit) level.scheduleTick(pos, this, 18);
    }
}
