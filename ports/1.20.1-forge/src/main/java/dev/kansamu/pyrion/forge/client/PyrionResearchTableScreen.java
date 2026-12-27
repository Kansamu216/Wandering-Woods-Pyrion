package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.forge.research.ResearchTableMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Procedural research table screen with no texture dependency. */
public final class PyrionResearchTableScreen extends AbstractContainerScreen<ResearchTableMenu> {
    private static final int BACKGROUND = 0xE013181B;
    private static final int BORDER = 0xFF76968F;
    private static final int TRACK = 0xFF283B3B;
    private static final int PROGRESS = 0xFFD88942;
    private static final int TEXT = 0xFFF0E7C7;
    private static final int MUTED = 0xFFB6C9C4;

    public PyrionResearchTableScreen(ResearchTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 260;
        imageHeight = 142;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, BACKGROUND);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + 2, BORDER);
        graphics.fill(leftPos, topPos + imageHeight - 2, leftPos + imageWidth, topPos + imageHeight, BORDER);
        graphics.fill(leftPos, topPos, leftPos + 2, topPos + imageHeight, BORDER);
        graphics.fill(leftPos + imageWidth - 2, topPos, leftPos + imageWidth, topPos + imageHeight, BORDER);

        int progressWidth = imageWidth - 32;
        int duration = menu.getDuration();
        int progress = Math.min(duration, Math.max(0, menu.getProgress()));
        int filled = progressWidth * progress / duration;
        graphics.fill(leftPos + 16, topPos + 66, leftPos + 16 + progressWidth, topPos + 72, TRACK);
        graphics.fill(leftPos + 16, topPos + 66, leftPos + 16 + filled, topPos + 72, PROGRESS);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 16, 12, TEXT, false);
        BlockPos position = menu.getTablePos();
        graphics.drawString(font, Component.literal("Position: " + position.toShortString()), 16, 31, MUTED, false);
        graphics.drawString(font, menu.getStatus(), 16, 48, TEXT, false);
        graphics.drawString(font, Component.literal(menu.getProgress() + " / " + menu.getDuration()),
                16, 77, MUTED, false);
        graphics.drawString(font, Component.literal("Right-click the table with a research sample."),
                16, 101, MUTED, false);
    }
}
