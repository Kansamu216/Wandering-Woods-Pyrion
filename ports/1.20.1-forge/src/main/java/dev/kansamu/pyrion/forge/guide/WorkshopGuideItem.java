package dev.kansamu.pyrion.forge.guide;

import dev.kansamu.pyrion.forge.starter.SurvivalProgressionRuntime;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Forge-side fallback for the mainline journal. */
public final class WorkshopGuideItem extends Item {
    public WorkshopGuideItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.pyrion.workshop_guide.use"));
        lines.add(Component.translatable("item.pyrion.workshop_guide.hint"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            SurvivalProgressionRuntime.markGuideOpened(player);
            player.displayClientMessage(Component.translatable("message.pyrion.workshop_guide.title"), false);
            player.displayClientMessage(Component.translatable("message.pyrion.workshop_guide.explore"), false);
            player.displayClientMessage(Component.translatable("message.pyrion.workshop_guide.workshop"), false);
            player.displayClientMessage(Component.translatable("message.pyrion.workshop_guide.boss"), false);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
