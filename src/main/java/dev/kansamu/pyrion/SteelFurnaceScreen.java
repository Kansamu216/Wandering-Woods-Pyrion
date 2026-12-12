package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class SteelFurnaceScreen extends WorkshopScreen<SteelFurnaceMenu> {
    SteelFurnaceScreen(SteelFurnaceMenu menu, Inventory player, Component title) {
        super(menu, player, title, 176);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        centered(g, Component.translatable("screen.pyrion.steel.iron"), 25, 24, 27, IVORY);
        centered(g, Component.translatable("screen.pyrion.steel.coal"), 55, 24, 27, IVORY);
        centered(g, Component.translatable("screen.pyrion.steel.output"), 151, 24, 27, IVORY);
        int progress = menu.progress();
        centered(g, Component.literal(progress * 100 / SteelFurnace.TICKS + "%"), 104, 25, 55, IVORY);
        meter(g, 74, 41, 60, progress, SteelFurnace.TICKS, GARNET);
        centered(g, Component.translatable("screen.pyrion.steel.status." + menu.status()),
                88, 58, 156, menu.status() == 3 ? IVORY : AMBER);
        centered(g, Component.translatable("screen.pyrion.steel.fluid", menu.fluid(), SteelFurnace.CAPACITY),
                88, 69, 156, GARNET);
    }
}
