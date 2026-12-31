package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;

final class CrystalOrchid extends BushBlock {
    private static final MapCodec<CrystalOrchid> CODEC = simpleCodec(CrystalOrchid::new);
    private static final RegionalCraft.Gem[] GEMS = RegionalCraft.Gem.values();
    static final IntegerProperty SAMPLE = IntegerProperty.create("sample", 0, GEMS.length);
    static final BooleanProperty OPEN = BooleanProperty.create("open");
    static final int BLOOM_TICKS = 400;

    CrystalOrchid(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SAMPLE, 0).setValue(OPEN, false));
    }

    @Override public MapCodec<CrystalOrchid> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SAMPLE, OPEN);
    }

    @Override protected boolean mayPlaceOn(BlockState floor, BlockGetter world, BlockPos pos) {
        return floor.is(Blocks.SNOW_BLOCK) || super.mayPlaceOn(floor, world, pos);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        var sample = Alchemy.Essence.of(stack);
        if (sample == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (state.getValue(SAMPLE) != 0 || !player.mayBuild() || !level.mayInteract(player, pos)) {
            return ItemInteractionResult.FAIL;
        }
        for (var gem : GEMS) {
            if (gem.sample != sample) continue;
            if (level instanceof ServerLevel server) {
                var bud = state.setValue(SAMPLE, gem.ordinal() + 1).setValue(OPEN, false);
                if (server.getBlockState(pos) != state || !server.setBlockAndUpdate(pos, bud)) {
                    return ItemInteractionResult.FAIL;
                }
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Pyrion.VIAL.get())));
                }
                server.scheduleTick(pos, this, CanyonGreenhouse.bloomTicks(server, pos, BLOOM_TICKS));
                server.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
                server.playSound(null, pos, PyrionSounds.RESEARCH_BLOOM.get(), SoundSource.BLOCKS, .45f, .86f);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.FAIL;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SAMPLE) == 0 || state.getValue(OPEN)) return;
        if (level.setBlockAndUpdate(pos, state.setValue(OPEN, true)) && level.dimension() == GroveTravel.WOODS) {
            level.playSound(null, pos, AudioBank.get("grow.bloom"), SoundSource.BLOCKS, .45f, 1f);
        }
        level.sendParticles(Pyrion.GROVE_FIREFLY.get(), pos.getX() + .5, pos.getY() + .6,
                pos.getZ() + .5, 6, .09, .06, .09, .02);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
                                             BlockPos changed, boolean moving) {
        super.neighborChanged(state, level, pos, neighbor, changed, moving);
        if (level instanceof ServerLevel server && state.getValue(OPEN) && state.getValue(SAMPLE) != 0) {
            SovaIcehouse.release(server, pos, state, neighbor, changed, GEMS[state.getValue(SAMPLE) - 1]);
        }
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                                          BlockHitResult hit) {
        int type = state.getValue(SAMPLE);
        if (type == 0 || !state.getValue(OPEN)) return InteractionResult.PASS;
        if (!player.mayBuild() || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (level instanceof ServerLevel server) {
            if (server.getBlockState(pos) != state || !server.setBlockAndUpdate(pos, defaultBlockState())) {
                return InteractionResult.FAIL;
            }
            player.getInventory().placeItemBackInInventory(new ItemStack(GEMS[type - 1].item.get()));
            server.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            server.playSound(null, pos, PyrionSounds.GROVE_PLUCK.get(), SoundSource.BLOCKS, .58f, 1.27f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
