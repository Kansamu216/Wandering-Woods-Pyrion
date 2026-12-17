package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

final class CaveLamp extends Block {
    private static final VoxelShape LANTERN = box(3, 1, 3, 13, 15, 13);

    CaveLamp() {
        super(Properties.of().strength(.35f).sound(PyrionSounds.BRONZE).noOcclusion().noCollission().lightLevel(state -> 15));
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return LANTERN; }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var state = defaultBlockState().setValue(FACING, ctx.getClickedFace());
        return state.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }
    @Override protected boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        var face = state.getValue(FACING);
        return Block.canSupportCenter(world, pos.relative(face.getOpposite()), face);
    }
    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                                BlockPos pos, BlockPos changed) {
        return side == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 8);
    }
    @Override protected void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        VeilMoths.guide(world, pos, 7);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.getMainHandItem().is(Pyrion.TOTEM.get()) || player.getOffhandItem().is(Pyrion.TOTEM.get())) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel world && !world.getBlockTicks().hasScheduledTick(pos, this)) {
            world.scheduleTick(pos, this, 12);
            world.playSound(null, pos, PyrionSounds.GROVE_LAMP.get(),
                    net.minecraft.sounds.SoundSource.BLOCKS, .65f, 1.35f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
