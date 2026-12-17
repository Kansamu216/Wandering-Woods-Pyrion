package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class FanFern extends BushBlock {
    private static final MapCodec<FanFern> CODEC = simpleCodec(FanFern::new);
    private static final VoxelShape FRONDS = box(2, 0, 2, 14, 15, 14);

    FanFern(Properties properties) { super(properties); }

    @Override public MapCodec<FanFern> codec() { return CODEC; }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var offset = state.getOffset(level, pos);
        return FRONDS.move(offset.x, offset.y, offset.z);
    }
}
