package dev.kansamu.pyrion;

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
        super(Properties.ofFullCopy(Blocks.OAK_LEAVES));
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
        int rim = Math.floorMod(RootWalk.siteKey(key, pos.getX(), pos.getZ()), 3);
        return offset >= 1 + rim / 2 ? state.setValue(FLUSH, true) : state;
    }
}
