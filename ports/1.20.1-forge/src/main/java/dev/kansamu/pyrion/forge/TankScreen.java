package dev.kansamu.pyrion.forge;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class TankScreen extends AbstractContainerScreen<TankMenu> {
    private static final int BACKGROUND_COLOR = 0xE0101418;
    private static final int BORDER_COLOR = 0xFF66747A;
    private static final int TEXT_COLOR = 0xFFE8F0F2;
    private static final int MUTED_TEXT_COLOR = 0xFFB5C0C4;

    public TankScreen(TankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 90;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, BACKGROUND_COLOR);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + 1, BORDER_COLOR);
        graphics.fill(leftPos, topPos + imageHeight - 1, leftPos + imageWidth, topPos + imageHeight, BORDER_COLOR);
        graphics.fill(leftPos, topPos, leftPos + 1, topPos + imageHeight, BORDER_COLOR);
        graphics.fill(leftPos + imageWidth - 1, topPos, leftPos + imageWidth, topPos + imageHeight, BORDER_COLOR);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 8, TEXT_COLOR, false);
        BlockPos position = menu.getTankPos();
        graphics.drawString(
                font,
                Component.translatable(
                        "screen.pyrion.tank.position",
                        position.getX(),
                        position.getY(),
                        position.getZ()),
                8,
                32,
                MUTED_TEXT_COLOR,
                false);
        graphics.drawString(
                font,
                Component.translatable("screen.pyrion.tank.placeholder"),
                8,
                52,
                MUTED_TEXT_COLOR,
                false);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (minecraft != null && minecraft.player != null && !menu.stillValid(minecraft.player)) {
            minecraft.player.closeContainer();
        }
    }
}
