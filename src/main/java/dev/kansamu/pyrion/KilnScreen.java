package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class KilnScreen extends WorkshopScreen<KilnMenu> {
    KilnScreen(KilnMenu menu, Inventory player, Component title) {
        super(menu, player, title, 176);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        centered(g, Component.translatable("screen.pyrion.crystal"), 32, 24, 27, IVORY);
        centered(g, Component.translatable("screen.pyrion.fuel"), 60, 24, 27, IVORY);
        int progress = menu.progress();
        centered(g, Component.literal(progress * 100 / Kiln.DURATION + "%"), 120, 25, 55, IVORY);
        meter(g, 80, 43, 80, progress, Kiln.DURATION, AMBER);
        centered(g, Component.translatable("screen.pyrion.kiln." + menu.status()),
                88, 58, 156, menu.status() == 1 ? IVORY : AMBER);
        centered(g, Component.translatable("screen.pyrion.buffer", menu.buffered(), Kiln.BATCH),
                88, 69, 156, GARNET);
    }
}
