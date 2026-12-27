package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.forge.TankMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Procedural tank screen with no texture dependency. */
public final class PyrionTankScreen extends AbstractContainerScreen<TankMenu> {
    public PyrionTankScreen(TankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 196;
        imageHeight = 104;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int left = leftPos;
        int top = topPos;
        graphics.fill(left, top, left + imageWidth, top + imageHeight, 0xE0121A1D);
        graphics.fill(left, top, left + imageWidth, top + 2, 0xFF9EC9BE);
        graphics.fill(left, top + imageHeight - 2, left + imageWidth, top + imageHeight, 0xFF9EC9BE);
        graphics.fill(left, top, left + 2, top + imageHeight, 0xFF9EC9BE);
        graphics.fill(left + imageWidth - 2, top, left + imageWidth, top + imageHeight, 0xFF9EC9BE);
        graphics.fill(left + 12, top + 40, left + imageWidth - 12, top + 41, 0xFF385C5A);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 12, 10, 0xFFF0E7C7, false);
        BlockPos position = menu.getTankPos();
        graphics.drawString(font, Component.translatable("screen.pyrion.tank.position",
                position.getX(), position.getY(), position.getZ()), 12, 28, 0xFFB6C9C4, false);
        graphics.drawString(font, Component.translatable("screen.pyrion.tank.placeholder"),
                12, 50, 0xFFB6C9C4, false);
        graphics.drawString(font, Component.literal("Forge 1.20.1"), 12, 76, 0xFF739A8F, false);
    }
}
