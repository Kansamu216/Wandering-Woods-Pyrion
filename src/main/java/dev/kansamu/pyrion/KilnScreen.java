package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class KilnScreen extends WorkshopScreen<KilnMenu> {
    KilnScreen(KilnMenu menu, Inventory player, Component title) {
        super(menu, player, title, -1);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        furnace(g, Component.translatable("screen.pyrion.crystal"), Component.translatable("screen.pyrion.fuel"),
                Component.translatable("fluid_type.pyrion.pyrion"), menu.progress(), Kiln.DURATION);
        drop(g, 159, 53);
        reservoir(g, menu.buffered(), Kiln.BATCH, Component.translatable("screen.pyrion.buffer", menu.buffered(), Kiln.BATCH));
    }

    @Override Component processStatus() {
        return Component.translatable("screen.pyrion.kiln." + menu.status());
    }
}
