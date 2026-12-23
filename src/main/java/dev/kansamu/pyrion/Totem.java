package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class Totem extends Item {
    Totem() { super(new Properties().stacksTo(1)); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        text.add(Component.translatable("pyrion.lens.clues"));
        text.add(Component.translatable("journal.pyrion.travel"));
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) return InteractionResult.PASS;
        var state = context.getLevel().getBlockState(context.getClickedPos());
        var study = FieldStudy.at(state);
        // Challenge seals own the interaction, including occupancy and difficulty checks.
        if (study == null || state.getBlock() instanceof CrownStone) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) TotemTrace.inspect(server, context, study);
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        var pos = GroveFrame.threshold(level, context.getClickedPos());
        if (pos == null && level instanceof ServerLevel woods && woods.dimension() == GroveTravel.WOODS) {
            pos = GroveTravel.missingSill(woods, GroveLanding.get(woods).exit(), context.getClickedPos(), context.getClickedFace());
        }
        if (pos == null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            if (level.dimension() == GroveTravel.WOODS) GroveTravel.home(serverPlayer, pos);
            else if (level.dimension() == Level.OVERWORLD) GroveTravel.enter(serverPlayer, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var item = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) return InteractionResultHolder.pass(item);
        if (level instanceof ServerLevel server) {
            FieldJournal.observe(player, FieldStudy.AIR);
            int reading = PyrionConcentration.at(server, player.blockPosition());
            server.playSound(null, player.blockPosition(), PyrionSounds.GROVE_TOTEM.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, .57f, .72f + reading * .003f);
            WorkshopReading.note(player, Pyrion.TOTEM.get(), player.blockPosition(), Component.translatable("item.pyrion.pyrion_totem.concentration", reading));
        }
        return InteractionResultHolder.sidedSuccess(item, level.isClientSide);
    }
}
