package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class TankScreen extends WorkshopScreen<TankMenu> {
    TankScreen(TankMenu menu, Inventory player, Component title) {
        super(menu, player, title, 96);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        int capacity = menu.capacity();
        int amount = menu.amount();
        int percent = amount * 100 / Math.max(1, capacity);
        centered(g, Component.translatable("screen.pyrion.tank.fill", percent), 88, 27, 156, IVORY);
        meter(g, 13, 41, 150, amount, capacity, GARNET);
        centered(g, Component.literal(amount + " / " + capacity + " mB"), 88, 55, 156, GARNET);
        centered(g, Component.translatable("screen.pyrion.tank.transfer"), 88, 74, 156, IVORY);
    }
}
