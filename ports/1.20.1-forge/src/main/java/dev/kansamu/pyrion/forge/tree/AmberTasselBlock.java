package dev.kansamu.pyrion.forge.tree;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;

import dev.kansamu.pyrion.forge.client.PyrionForgeParticleRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class AmberTasselBlock extends Block {
    enum Stage implements StringRepresentable {
        STEM("stem", 0, 10), GREEN("green", 3, 6), RIPE("ripe", 10, 1), HUNG("hung", 10, 1);

        final String name;
        final int light;
        final VoxelShape shape;

        Stage(String name, int light, int bottom) {
            this.name = name;
            this.light = light;
            this.shape = box(4, bottom, 4, 12, 16, 12);
        }

        @Override public String getSerializedName() { return name; }
    }

    static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);

    AmberTasselBlock() {
        super(Properties.copy(Blocks.HANGING_ROOTS).noCollission().noOcclusion().randomTicks()
                .lightLevel(state -> state.getValue(STAGE).light));
        registerDefaultState(defaultBlockState().setValue(STAGE, Stage.RIPE));
    }

    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    // Only the fruit stalks generated with a tree can bear another crop.
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(STAGE, Stage.HUNG);
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var anchor = pos.above();
        var host = level.getBlockState(anchor);
        return state.getValue(STAGE) == Stage.HUNG ? host.isFaceSturdy(level, anchor, Direction.DOWN)
                : host.is(JADEVEIN_LOG.get());
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos changed) {
        return side == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STAGE).shape;
    }

    @Override public boolean isRandomlyTicking(BlockState state) {
        return state.getValue(STAGE) == Stage.STEM || state.getValue(STAGE) == Stage.GREEN;
    }

    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!isRandomlyTicking(state) || !canSurvive(state, level, pos)) return;
        Stage next = state.getValue(STAGE) == Stage.STEM ? Stage.GREEN : Stage.RIPE;
        level.setBlockAndUpdate(pos, state.setValue(STAGE, next));
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                                          net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(STAGE) != Stage.RIPE) return InteractionResult.PASS;
        if (!player.mayBuild() || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (level instanceof ServerLevel server) {
            if (server.getBlockState(pos) != state || !server.setBlockAndUpdate(pos, state.setValue(STAGE, Stage.STEM))) {
                return InteractionResult.FAIL;
            }
            player.getInventory().placeItemBackInInventory(new ItemStack(this));
            server.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            var sound = net.minecraftforge.registries.ForgeRegistries.SOUND_EVENTS.getValue(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("pyrion", "grove.pluck"));
            if (sound != null) server.playSound(null, pos, sound, net.minecraft.sounds.SoundSource.BLOCKS, .53f, 1.14f);
            server.sendParticles(PyrionForgeParticleRegistries.GROVE_FIREFLY, pos.getX() + .5, pos.getY() + .56, pos.getZ() + .5,
                    5, .08, .05, .08, .037);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) != Stage.RIPE || random.nextInt(5) != 0 || !level.isEmptyBlock(pos.below())) return;
        level.addParticle(PyrionForgeParticleRegistries.GROVE_FIREFLY, pos.getX() + .5, pos.getY() + .065, pos.getZ() + .5, 0, 0, 0);
    }
}
