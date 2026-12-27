package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.forge.machine.WorkshopMachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Minimal procedural screen for the shared three-slot workshop menu. */
public final class PyrionWorkshopMachineScreen extends AbstractContainerScreen<WorkshopMachineMenu> {
    private static final int BACKGROUND = 0xE013181B;
    private static final int BORDER = 0xFF76968F;
    private static final int SLOT = 0xFF252F31;
    private static final int SLOT_BORDER = 0xFF536E6B;
    private static final int PROGRESS = 0xFFD88942;
    private static final int WATER = 0xFF4EA8D8;
    private static final int TEXT = 0xFFF0E7C7;
    private static final int MUTED = 0xFFB6C9C4;

    public PyrionWorkshopMachineScreen(WorkshopMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 150;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int left = leftPos;
        int top = topPos;
        graphics.fill(left, top, left + imageWidth, top + imageHeight, BACKGROUND);
        graphics.fill(left, top, left + imageWidth, top + 2, BORDER);
        graphics.fill(left, top + imageHeight - 2, left + imageWidth, top + imageHeight, BORDER);
        graphics.fill(left, top, left + 2, top + imageHeight, BORDER);
        graphics.fill(left + imageWidth - 2, top, left + imageWidth, top + imageHeight, BORDER);

        for (int slotX : new int[]{44, 80, 116}) {
            drawSlot(graphics, left + slotX, top + 20);
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                drawSlot(graphics, left + 8 + column * 18, top + 72 + row * 18);
            }
        }
        for (int column = 0; column < 9; column++) {
            drawSlot(graphics, left + 8 + column * 18, top + 130);
        }

        int progressWidth = 70;
        int duration = Math.max(1, menu.getDuration());
        int progress = Math.max(0, Math.min(duration, menu.getProgress()));
        int filled = progressWidth * progress / duration;
        graphics.fill(left + 44, top + 48, left + 44 + progressWidth, top + 52, SLOT_BORDER);
        graphics.fill(left + 44, top + 48, left + 44 + filled, top + 52, PROGRESS);

        if (menu.isBrewPot()) {
            int waterHeight = 32 * menu.getWaterAmount() / Math.max(1, menu.getWaterCapacity());
            graphics.fill(left + 148, top + 20, left + 156, top + 52, SLOT_BORDER);
            graphics.fill(left + 148, top + 52 - waterHeight, left + 156, top + 52, WATER);
        }
    }

    private void drawSlot(GuiGraphics graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, SLOT_BORDER);
        graphics.fill(x, y, x + 16, y + 16, SLOT);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 8, TEXT, false);
        graphics.drawString(
                font,
                Component.literal(menu.getProgress() + " / " + menu.getDuration()),
                44,
                56,
                MUTED,
                false);
        graphics.drawString(font, menu.getStatus(), 8, 62, MUTED, false);
        if (menu.isBrewPot()) {
            graphics.drawString(
                    font,
                    Component.literal(menu.getWaterAmount() + " / " + menu.getWaterCapacity() + " mB"),
                    105,
                    56,
                    MUTED,
                    false);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (minecraft != null && minecraft.player != null && !menu.stillValid(minecraft.player)) {
            minecraft.player.closeContainer();
        }
    }
}
