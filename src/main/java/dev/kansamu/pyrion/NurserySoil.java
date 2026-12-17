package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;

final class NurserySoil extends Block {
    NurserySoil() {
        super(Properties.ofFullCopy(Blocks.DIRT).randomTicks());
    }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        var top = pos.above();
        var plant = level.getBlockState(top);
        if (plant.getBlock() instanceof SaplingBlock sapling && level.getMaxLocalRawBrightness(top.above()) >= 9
                && random.nextInt(5) == 0 && level.isAreaLoaded(top, 1)) {
            sapling.advanceTree(level, top, plant, random);
        }
    }
}
