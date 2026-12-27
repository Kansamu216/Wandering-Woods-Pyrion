package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

final class CaveLamp extends Block {
    private static final VoxelShape LANTERN = box(3, 1, 3, 13, 15, 13);

    CaveLamp() {
        super(Properties.of().strength(.35f).sound(SoundType.METAL).noOcclusion().noCollission().lightLevel(state -> 15));
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN));
    }
    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return LANTERN; }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var state = defaultBlockState().setValue(FACING, ctx.getClickedFace());
        return state.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }
    @Override public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        var face = state.getValue(FACING);
        return Block.canSupportCenter(world, pos.relative(face.getOpposite()), face);
    }
    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                                BlockPos pos, BlockPos changed) {
        return side == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }
    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 8);
    }
    @Override public void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        PlantBlocks.guide(world, pos, 7);
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getMainHandItem().is(PyrionForgeExtendedRegistries.PYRION_TOTEM.get()) || player.getOffhandItem().is(PyrionForgeExtendedRegistries.PYRION_TOTEM.get())) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel world && !world.getBlockTicks().hasScheduledTick(pos, this)) {
            world.scheduleTick(pos, this, 12);
            world.playSound(null, pos, PlantBlocks.sound("grove.lamp"),
                    net.minecraft.sounds.SoundSource.BLOCKS, .65f, 1.35f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
