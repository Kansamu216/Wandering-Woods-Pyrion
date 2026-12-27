package dev.kansamu.pyrion.forge.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

final class CrownLeaves extends LeavesBlock {
    static final BooleanProperty FLUSH = BooleanProperty.create("flush");

    CrownLeaves() {
        super(Properties.copy(Blocks.OAK_LEAVES));
        registerDefaultState(defaultBlockState().setValue(FLUSH, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FLUSH);
    }

    static BlockState tint(BlockState state, BlockPos base, BlockPos pos, long key) {
        if (!(state.getBlock() instanceof CrownLeaves) || Math.floorMod(key, 4) != 0) return state;
        int side = (int)(key >>> 4) & 3;
        int offset = side < 2 ? pos.getX() - base.getX() : pos.getZ() - base.getZ();
        if ((side & 1) != 0) offset = -offset;
        int rim = Math.floorMod(siteKey(key, pos.getX(), pos.getZ()), 3);
        return offset >= 1 + rim / 2 ? state.setValue(FLUSH, true) : state;
    }

    static long siteKey(long seed, int patchX, int patchZ) {
        long address = ((long) patchX << 32) | (patchZ & 0xFFFFFFFFL);
        return mix(seed ^ address);
    }

    private static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
