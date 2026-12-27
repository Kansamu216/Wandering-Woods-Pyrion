package dev.kansamu.pyrion.forge.tree;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;

import dev.kansamu.pyrion.forge.client.PyrionForgeParticleRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class LeafdropVine extends Block {
    static final BooleanProperty TIP = BooleanProperty.create("tip");
    static final BooleanProperty BLOOM = BooleanProperty.create("bloom");
    private static final VoxelShape SHAPE = box(4, 0, 4, 12, 16, 12);

    LeafdropVine() {
        super(Properties.copy(Blocks.HANGING_ROOTS).noCollission().noOcclusion()
                .lightLevel(state -> state.getValue(TIP) && state.getValue(BLOOM) ? 13 : 0));
        registerDefaultState(defaultBlockState().setValue(TIP, true).setValue(BLOOM, false));
    }

    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TIP, BLOOM);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var below = context.getLevel().getBlockState(context.getClickedPos().below());
        return defaultBlockState().setValue(TIP, !below.is(this));
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var anchor = pos.above();
        var support = level.getBlockState(anchor);
        return support.is(this) || support.is(BlockTags.LEAVES) || support.isFaceSturdy(level, anchor, Direction.DOWN);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos changed) {
        if (side == Direction.UP && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return side == Direction.DOWN ? state.setValue(TIP, !neighbor.is(this)) : state;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(TIP) || !state.getValue(BLOOM) || random.nextInt(3) != 0) return;
        level.addParticle(PyrionForgeParticleRegistries.GROVE_FIREFLY, pos.getX() + random.nextDouble(),
                pos.getY() + .1, pos.getZ() + random.nextDouble(), 0, 0, 0);
    }

    static void hang(WorldGenLevel world, BlockPos anchor, int length, boolean bloom) {
        var vine = LEAFDROP_VINE.get().defaultBlockState();
        int placed = 0;
        for (int i = 1; i <= length; i++) {
            var pos = anchor.below(i);
            if (world.isOutsideBuildHeight(pos) || !world.ensureCanWrite(pos) || !world.isEmptyBlock(pos)) break;
            if (!world.setBlock(pos, vine, Block.UPDATE_CLIENTS)) break;
            placed = i;
            if (i > 1) world.setBlock(pos.above(), vine.setValue(TIP, false), Block.UPDATE_CLIENTS);
        }
        if (bloom && placed >= 3) {
            world.setBlock(anchor.below(placed), vine.setValue(BLOOM, true), Block.UPDATE_CLIENTS);
        }
    }
}
