package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Shearing mature growth leaves a living stock. Mining lifts the whole stock. */
final class GroveCutting extends Block {
    static final IntegerProperty AGE = BlockStateProperties.AGE_2;
    private static final VoxelShape BED = box(1, 0, 1, 15, 10, 15);
    private static final VoxelShape SHOOT = box(3, 1, 3, 13, 16, 13);
    private final boolean hanging;

    GroveCutting(boolean hanging) {
        super(Properties.of().sound(PyrionSounds.LEAF)
                .strength(.15f).noOcclusion().noCollission().randomTicks()
                .lightLevel(state -> hanging ? 2 + 2 * state.getValue(AGE) : 5 + 4 * state.getValue(AGE)));
        this.hanging = hanging;
        registerDefaultState(defaultBlockState().setValue(AGE, 0));
    }

    static BlockState ripe(GroveCutting plant) { return plant.defaultBlockState().setValue(AGE, 2); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return hanging ? SHOOT : BED;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        var anchor = hanging ? pos.above() : pos.below();
        var host = world.getBlockState(anchor);
        if (hanging) return host.is(this) || host.is(BlockTags.LEAVES) || host.isFaceSturdy(world, anchor, Direction.DOWN);
        return host.is(BlockTags.DIRT) || host.isFaceSturdy(world, anchor, Direction.UP);
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                               LevelAccessor level, BlockPos pos, BlockPos changed) {
        if (side == (hanging ? Direction.UP : Direction.DOWN) && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override protected boolean isRandomlyTicking(BlockState state) { return state.getValue(AGE) < 2; }

    @Override protected void randomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0 || !isRandomlyTicking(state)) return;
        if (hanging) {
            if (!world.isEmptyBlock(pos.below()) && !world.getBlockState(pos.below()).is(this)) return;
        } else if (!moist(world, pos.below())) return;
        if (world.setBlockAndUpdate(pos, state.cycle(AGE)) && !hanging && state.getValue(AGE) == 1
                && world.dimension() == GroveTravel.WOODS) {
            world.playSound(null, pos, AudioBank.get("grow.mature"), SoundSource.BLOCKS, .38f, 1f);
        }
    }

    private boolean moist(ServerLevel world, BlockPos anchor) {
        var floor = world.getBlockState(anchor);
        if (floor.is(Blocks.MOSS_BLOCK) || floor.is(Blocks.MUD)) return true;
        for (var side : Direction.Plane.HORIZONTAL) {
            var neighbor = anchor.relative(side);
            if (world.isLoaded(neighbor) && world.getFluidState(neighbor).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                         Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.SHEARS) || !player.mayBuild() || state.getValue(AGE) < 2) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server && server.getBlockState(pos) == state) {
            if (!server.setBlockAndUpdate(pos, defaultBlockState())) return ItemInteractionResult.FAIL;
            player.getInventory().placeItemBackInInventory(new ItemStack(this));
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            var sound = server.dimension() == GroveTravel.WOODS
                    ? (hanging ? AudioBank.get("grow.twig") : AudioBank.get("grow.cut"))
                    : PyrionSounds.GROVE_PLUCK.get();
            server.playSound(null, pos, sound, SoundSource.BLOCKS, .6f, .95f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
