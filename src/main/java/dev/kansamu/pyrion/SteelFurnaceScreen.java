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
        var metal = menu.getSlot(SteelFurnace.IRON).getItem();
        var additive = menu.getSlot(SteelFurnace.COAL).getItem();
        var red = SteelFurnace.Recipe.RED;
        boolean refining = metal.is(red.metal()) || additive.is(red.additive())
                || metal.isEmpty() && additive.isEmpty() && menu.getSlot(SteelFurnace.OUTPUT).getItem().is(red.product());
        furnace(g, refining ? red.metal().getDescription() : Component.translatable("screen.pyrion.steel.iron"),
                refining ? red.additive().getDescription() : Component.translatable("screen.pyrion.steel.coal"),
                refining ? red.product().getDescription() : Component.translatable("screen.pyrion.steel.output"),
                menu.progress(), SteelFurnace.TICKS);
        reservoir(g, menu.fluid(), SteelFurnace.CAPACITY, Component.literal(menu.fluid() + " / " + SteelFurnace.CAPACITY + " mB"));
    }

    @Override Component processStatus() {
        if (menu.status() == 4) return null;
        return Component.translatable("screen.pyrion.steel.status." + menu.status());
    }
}
