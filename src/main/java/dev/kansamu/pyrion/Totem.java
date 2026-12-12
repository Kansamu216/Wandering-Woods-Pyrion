package dev.kansamu.pyrion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class Totem extends Item {
    Totem() { super(new Properties().stacksTo(1)); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (level.dimension() == GroveTravel.WOODS && player.isShiftKeyDown()) {
            return use(level, player, context.getHand()).getResult();
        }
        var pos = context.getClickedPos();
        if (level.dimension() != Level.OVERWORLD || !level.getBlockState(pos).is(Pyrion.GROVE_SILL.get())) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) GroveTravel.enter(serverPlayer, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var item = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (level.dimension() != GroveTravel.WOODS) return InteractionResultHolder.pass(item);
            if (player instanceof ServerPlayer serverPlayer) GroveTravel.home(serverPlayer);
        } else if (level instanceof ServerLevel server) {
            int reading = PyrionConcentration.at(server, player.blockPosition());
            player.displayClientMessage(Component.translatable("item.pyrion.pyrion_totem.concentration", reading), true);
        }
        return InteractionResultHolder.sidedSuccess(item, level.isClientSide);
    }
}
