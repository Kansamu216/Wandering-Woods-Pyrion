package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class TankScreen extends WorkshopScreen<TankMenu> {
    TankScreen(TankMenu menu, Inventory player, Component title) {
        super(menu, player, title, -1);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        int capacity = menu.capacity();
        int amount = menu.amount();
        int percent = amount * 100 / Math.max(1, capacity);
        tank(g, amount, capacity);
        centered(g, Component.translatable("screen.pyrion.tank.fill", percent), 133, 56, 106, AMBER);
        centered(g, Component.literal(amount + " / " + capacity + " mB"), 133, 73, 106, IVORY);
    }
}
