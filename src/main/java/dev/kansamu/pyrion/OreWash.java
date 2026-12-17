package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

record OreWash(Item input, Item result, int bonusPercent) implements CauldronInteraction {
    static final OreWash PYRION = new OreWash(Pyrion.CRUSHED.get(), Pyrion.CRYSTAL.get(), 25);

    static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            CauldronInteraction.WATER.map().put(PYRION.input(), PYRION);
        });
    }

    @Override public ItemInteractionResult interact(BlockState state, Level level, BlockPos pos, Player player,
                                                     InteractionHand hand, ItemStack stack) {
        if (!player.mayBuild() || !level.mayInteract(player, pos)) return ItemInteractionResult.FAIL;
        if (level instanceof ServerLevel server) {
            int count = server.random.nextInt(100) < bonusPercent ? 2 : 1;
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(result, count)));
            if (!player.hasInfiniteMaterials()) LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            double surface = pos.getY() + (6 + 3 * state.getValue(LayeredCauldronBlock.LEVEL)) / 16.0;
            server.sendParticles(ParticleTypes.SPLASH, pos.getX() + .5, surface, pos.getZ() + .5, 6, .12, .02, .12, .03);
            server.playSound(null, pos, PyrionSounds.WORKSHOP_POUR.get(), SoundSource.BLOCKS, .42f, 1.3f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
