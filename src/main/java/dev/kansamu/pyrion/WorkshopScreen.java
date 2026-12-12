package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;

abstract class WorkshopScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    private static final int EDGE = 0xff181724;
    private static final int BRONZE = 0xffbd7049;
    private static final int STEEL = 0xff343447;
    static final int IVORY = 0xffffe5bd;
    static final int GARNET = 0xffefa09a;
    static final int AMBER = 0xffffb15e;

    WorkshopScreen(M menu, Inventory inventory, Component title, int height) {
        super(menu, inventory, title);
        imageHeight = height;
    }

    @Override public void render(GuiGraphics graphics, int x, int y, float tick) {
        super.render(graphics, x, y, tick);
        renderTooltip(graphics, x, y);
    }

    @Override protected void renderBg(GuiGraphics g, float tick, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(leftPos, topPos, 0);
        g.fill(0, 0, imageWidth, imageHeight, EDGE);
        g.fill(1, 1, imageWidth - 1, imageHeight - 1, BRONZE);
        g.fill(3, 3, imageWidth - 3, imageHeight - 3, STEEL);
        g.fill(3, 3, 173, 18, 0xff73352e);
        g.fill(3, 18, 173, 19, BRONZE);
        if (!menu.slots.isEmpty()) g.fill(7, 80, 169, 81, 0xff81707b);
        for (var slot : menu.slots) {
            int border = slot.y < 80 ? BRONZE : 0xff64657e;
            g.fill(slot.x-1, slot.y-1, slot.x+17, slot.y+17, border);
            g.fill(slot.x, slot.y, slot.x+16, slot.y+16, EDGE);
        }
        g.pose().popPose();
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        centered(g, title, 88, 6, 156, IVORY);
        if (!menu.slots.isEmpty()) g.drawString(font, playerInventoryTitle, 8, 83, IVORY, false);
    }

    void centered(GuiGraphics g, Component text, int center, int y, int maxWidth, int color) {
        int width = font.width(text);
        float scale = Math.min(1f, maxWidth / (float)Math.max(width, 1));
        g.pose().pushPose();
        g.pose().translate(center, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, -width / 2, 0, color, false);
        g.pose().popPose();
    }

    void meter(GuiGraphics g, int x, int y, int width, int value, int max, int color) {
        g.fill(x, y, x+width, y+8, EDGE);
        int fill = (width - 2) * Math.clamp(value, 0, max) / Math.max(1, max);
        if (fill > 0) {
            g.fill(x+1, y+1, x+1+fill, y+7, color);
            g.fill(x+1, y+5, x+1+fill, y+7, 0x44000000);
        }
    }
}
