package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundOpenBookPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;

final class WorkshopGuide extends Item {
    private static final List<String> CHAPTERS = List.of("ore", "kiln", "ports", "steel", "gear", "tank", "trouble",
            "gate", "walk", "gather", "cache");

    WorkshopGuide() {
        super(new Properties().stacksTo(1).component(DataComponents.WRITTEN_BOOK_CONTENT, content()));
    }

    private static WrittenBookContent content() {
        var pages = new ArrayList<Filterable<Component>>();
        var index = Component.translatable("manual.pyrion.index").withStyle(ChatFormatting.BOLD);
        MutableComponent contents = Component.empty().append(index).append("\n");
        for (int i = 0; i < CHAPTERS.size(); i++) {
            String key = "manual.pyrion." + CHAPTERS.get(i);
            contents.append("\n").append(link(key, i + 2));
        }
        pages.add(Filterable.passThrough(contents));
        for (String chapter : CHAPTERS) {
            String key = "manual.pyrion." + chapter;
            var page = Component.empty().append(link("manual.pyrion.index", 1)).append("\n\n")
                    .append(Component.translatable(key).withStyle(ChatFormatting.BOLD)).append("\n")
                    .append(Component.translatable(key + ".body"));
            pages.add(Filterable.passThrough(page));
        }
        return new WrittenBookContent(Filterable.passThrough("Pyrion Field Guide"), "Kansamu", 0, pages, true);
    }

    private static Component link(String key, int page) {
        return Component.translatable(key).withStyle(style -> style.withColor(ChatFormatting.DARK_RED)
                .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, Integer.toString(page))));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer reader) reader.connection.send(new ClientboundOpenBookPacket(hand));
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
