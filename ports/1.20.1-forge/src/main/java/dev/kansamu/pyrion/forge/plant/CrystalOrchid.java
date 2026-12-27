package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.client.PyrionForgeParticleRegistries;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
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
import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;

final class CrystalOrchid extends BushBlock {
    private enum Gem {
        JADE(ESSENCE_ECHO, PyrionForgeContentCoverageRegistries.JADE),
        AQUAMARINE(ESSENCE_TIDE, PyrionForgeContentCoverageRegistries.AQUAMARINE),
        WIND(ESSENCE_WIND, WIND_EYE),
        ICE(ESSENCE_WARMTH, ICE_GEM),
        GARNET(ESSENCE_WARD, PyrionForgeContentCoverageRegistries.GARNET);

        final Supplier<Item> sample;
        final Supplier<Item> item;

        Gem(Supplier<Item> sample, Supplier<Item> item) {
            this.sample = sample;
            this.item = item;
        }
    }

    private static final Gem[] GEMS = Gem.values();
    static final IntegerProperty SAMPLE = IntegerProperty.create("sample", 0, GEMS.length);
    static final BooleanProperty OPEN = BooleanProperty.create("open");
    static final int BLOOM_TICKS = 400;

    CrystalOrchid(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SAMPLE, 0).setValue(OPEN, false));
    }


    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SAMPLE, OPEN);
    }

    @Override public boolean mayPlaceOn(BlockState floor, BlockGetter world, BlockPos pos) {
        return floor.is(Blocks.SNOW_BLOCK) || super.mayPlaceOn(floor, world, pos);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        for (var gem : GEMS) {
            if (!stack.is(gem.sample.get())) continue;
            if (state.getValue(SAMPLE) != 0 || !player.mayBuild() || !level.mayInteract(player, pos)) {
                return InteractionResult.FAIL;
            }
            if (level instanceof ServerLevel server) {
                var bud = state.setValue(SAMPLE, gem.ordinal() + 1).setValue(OPEN, false);
                if (server.getBlockState(pos) != state || !server.setBlockAndUpdate(pos, bud)) {
                    return InteractionResult.FAIL;
                }
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(PyrionForgeRegistries.SEALED_VIAL.get())));
                }
                server.scheduleTick(pos, this, BLOOM_TICKS);
                server.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
                server.playSound(null, pos, PlantBlocks.sound("research.bloom"), SoundSource.BLOCKS, .45f, .86f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key != null && key.getNamespace().equals("pyrion") && key.getPath().startsWith("essence_")) return InteractionResult.FAIL;
        return harvest(state, level, pos, player, hit);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SAMPLE) == 0 || state.getValue(OPEN)) return;
        if (level.setBlockAndUpdate(pos, state.setValue(OPEN, true)) && level.dimension() == PlantBlocks.WOODS) {
            level.playSound(null, pos, PlantBlocks.sound("grow.bloom"), SoundSource.BLOCKS, .45f, 1f);
        }
        level.sendParticles(PyrionForgeParticleRegistries.GROVE_FIREFLY, pos.getX() + .5, pos.getY() + .6,
                pos.getZ() + .5, 6, .09, .06, .09, .02);
    }

    private InteractionResult harvest(BlockState state, Level level, BlockPos pos, Player player,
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
            server.playSound(null, pos, PlantBlocks.sound("grove.pluck"), SoundSource.BLOCKS, .58f, 1.27f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
