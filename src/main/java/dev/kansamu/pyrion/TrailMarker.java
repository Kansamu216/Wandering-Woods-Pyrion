package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class TrailMarker extends Block {
    private static final VoxelShape SHAPE = Shapes.or(box(2,0,2,14,4,14),
            box(4,4,4,12,14,12), box(3,14,3,13,16,13));

    TrailMarker() {
        super(Properties.ofFullCopy(Blocks.TERRACOTTA).noOcclusion());
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
