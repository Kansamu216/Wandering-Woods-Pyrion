package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class SteelFurnaceScreen extends WorkshopScreen<SteelFurnaceMenu> {
    SteelFurnaceScreen(SteelFurnaceMenu menu, Inventory player, Component title) {
        super(menu, player, title, SteelFurnace.OUTPUT);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        furnace(g, Component.translatable("screen.pyrion.steel.iron"), Component.translatable("screen.pyrion.steel.coal"),
                Component.translatable("screen.pyrion.steel.output"), menu.progress(), SteelFurnace.TICKS);
        reservoir(g, menu.fluid(), SteelFurnace.CAPACITY, Component.literal(menu.fluid() + " / " + SteelFurnace.CAPACITY + " mB"));
        status(g, Component.translatable("screen.pyrion.steel.status." + menu.status()), menu.status() == 3);
    }
}
