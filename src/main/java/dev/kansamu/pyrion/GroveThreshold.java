package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class GroveThreshold extends Block implements EntityBlock {
    private static final MapCodec<GroveThreshold> CODEC = simpleCodec(GroveThreshold::new);

    GroveThreshold() {
        this(Properties.ofFullCopy(Blocks.OAK_PLANKS).lightLevel(state -> 5));
    }

    private GroveThreshold(Properties properties) { super(properties); }
    @Override protected MapCodec<GroveThreshold> codec() { return CODEC; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Gate(pos, state); }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof Gate gate)) return;
        var across = gate.visibleFrame(level.getGameTime());
        if (across == null) return;
        var normal = across.getClockWise();
        double x = random.nextDouble() * 1.8 - .4;
        double z = random.nextDouble() * 1.4 - .7;
        level.addParticle(Pyrion.GROVE_FIREFLY.get(),
                pos.getX() + .5 + x * across.getStepX() + z * normal.getStepX(),
                pos.getY() + 1.1 + random.nextDouble() * 2.6,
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
