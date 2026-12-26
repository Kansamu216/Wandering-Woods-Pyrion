package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A grounded or floating shell. It occupies the air cell, never the water source. */
final class ShoreFruit extends Block {
    private static final VoxelShape SHAPE = box(1, 0, 2, 15, 7, 14);

    ShoreFruit() {
        super(Properties.of().noCollission().noOcclusion().instabreak().sound(PyrionSounds.LEAF));
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (this != Pyrion.STRANDED_FRUIT.get() || level.dimension() != GroveTravel.WOODS
                || pos.getY() != Underwood.WATER + 1 || random.nextInt(9) != 0
                || !level.getBlockState(pos.below()).is(Blocks.WATER)) return;
        var scan = pos.mutable();
        for (int height = 1; height <= 92; height++) {
            var above = level.getBlockState(scan.move(Direction.UP));
            if (above.isAir()) continue;
            if (height >= 6 && (CanopyGlider.branch(above) || above.is(Pyrion.DRIFTFRUIT.get())
                    || above.is(Pyrion.HANGING_SHOOT.get()) || above.is(WorkshopTrees.LEAFDROP.get()))) {
                level.addParticle(Pyrion.RISING_FRUIT.get(), pos.getX() + .5, pos.getY() + .38, pos.getZ() + .5,
                        0, height - .9, 0);
            }
            break;
        }
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    // Seagrass from adjacent patches can arrive before or after the bank is decorated.
    static boolean openWater(BlockState state) {
        return (state.is(Blocks.WATER) || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS))
                && state.getFluidState().isSource();
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var support = pos.below();
        var below = level.getBlockState(support);
        return openWater(below) || Block.canSupportCenter(level, support, Direction.UP);
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                                BlockPos pos, BlockPos changed) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (!player.mayBuild() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockState(pos) == state && level.removeBlock(pos, false)) {
            player.getInventory().placeItemBackInInventory(new ItemStack(this));
            level.playSound(null, pos, PyrionSounds.GROVE_FRUIT.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, .45f, 1.15f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
