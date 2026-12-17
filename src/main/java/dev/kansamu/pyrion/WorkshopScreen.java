package dev.kansamu.pyrion;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

abstract class WorkshopScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    static final int IVORY = 0xffffedc4;
    static final int AMBER = 0xffffc56e;
    static final int GARNET = 0xffff9083;
    static final int INK = 0xff533221;
    private static final ResourceLocation DROP = Pyrion.id("textures/gui/pyrion_drop.png");
    private final ResourceLocation panel;
    private final PyrionGauge glass = new PyrionGauge();
    private final int output;

    WorkshopScreen(M menu, Inventory inventory, Component title, int outputSlot) {
        super(menu, inventory, title);
        output = outputSlot;
        boolean tank = menu.slots.isEmpty();
        imageWidth = 204;
        imageHeight = tank ? 124 : 218;
        panel = Pyrion.id(tank ? "textures/gui/vessel.png" : "textures/gui/workshop.png");
    }

    @Override public void render(GuiGraphics graphics, int x, int y, float tick) {
        super.render(graphics, x, y, tick);
        renderTooltip(graphics, x, y);
    }

    @Override protected void renderBg(GuiGraphics g, float tick, int x, int y) {
        RenderSystem.enableBlend();
        g.blit(panel, leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
        RenderSystem.disableBlend();
        for (var slot : menu.slots) {
            if (!slot.isActive() || slot.container instanceof Inventory) continue;
            int sx = leftPos + slot.x;
            int sy = topPos + slot.y;
            boolean product = slot.index == output;
            if (product) g.fill(sx - 3, sy - 3, sx + 19, sy + 19, 0xff783326);
            g.fill(sx - 1, sy - 1, sx + 17, sy + 17, product ? AMBER : 0xffb48753);
            g.fill(sx, sy, sx + 16, sy + 16, 0xff101719);
            g.fill(sx + 1, sy + 1, sx + 16, sy + 16, product ? 0xff4b2828 : 0xff192424);
        }
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        centered(g, title, 102, 12, 121, IVORY);
        if (!menu.slots.isEmpty()) centered(g, playerInventoryTitle, 52, 119, 68, INK);
    }

    void centered(GuiGraphics g, Component text, int center, int y, int maxWidth, int color) {
        int width = font.width(text);
        float scale = Math.min(1f, maxWidth / (float)Math.max(width, 1));
        g.pose().pushPose();
        g.pose().translate(center, y + (1 - scale) * 4, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, -width / 2, 0, color, false);
        g.pose().popPose();
    }

    void reservoir(GuiGraphics g, int amount, int capacity, Component label) {
        glass.draw(g, 22, 88, 77, 9, amount, capacity);
        centered(g, label, 146, 88, 83, IVORY);
    }

    void tank(GuiGraphics g, int amount, int capacity) {
        glass.draw(g, 27, 37, 44, 65, amount, capacity);
    }

    void requiredFluid(GuiGraphics g, int amount, int capacity, int cost) {
        if (cost <= 0 || capacity <= 0) return;
        int x = 22 + Math.clamp(Math.round(77f * cost / capacity), 1, 76);
        int color = amount < cost ? GARNET : IVORY;
        g.fill(x - 2, 85, x + 3, 86, color);
        g.fill(x - 1, 86, x + 2, 87, color);
        g.fill(x, 87, x + 1, 98, color);
    }

    void drop(GuiGraphics g, int x, int y) {
        RenderSystem.enableBlend();
        g.blit(DROP, x, y, 0, 0, 16, 16, 16, 16);
        RenderSystem.disableBlend();
    }

    void status(GuiGraphics g, Component text, boolean working) {
        centered(g, text, 102, 102, 171, working ? IVORY : AMBER);
    }

    void progress(GuiGraphics g, int x, int width, int done, int duration) {
        int percent = Math.clamp(done * 100 / Math.max(1, duration), 0, 100);
        centered(g, Component.literal(percent + "%"), x + width / 2, 36, width, IVORY);
        g.fill(x, 57, x + width, 65, 0xff15201e);
        g.fill(x + 1, 58, x + width - 1, 64, 0xff665236);
        int end = x + 1 + (width - 2) * percent / 100;
        if (end > x + 1) {
            g.fill(x + 1, 58, end, 64, 0xffce6c33);
            g.fill(x + 1, 59, end, 62, AMBER);
            g.fill(end - 1, 58, end, 64, IVORY);
        }
        for (int i = 0; i < 6; i++) {
            g.fill(x + width + i, 55 + i, x + width + i + 1, 67 - i, percent == 100 ? IVORY : 0xffcb9852);
        }
    }

    void furnace(GuiGraphics g, Component first, Component second, Component product, int done, int duration) {
        centered(g, first, 36, 36, 40, IVORY);
        centered(g, second, 78, 36, 40, IVORY);
        centered(g, product, 167, 36, 43, AMBER);
        centered(g, Component.literal("+"), 57, 57, 8, AMBER);
        progress(g, 103, 39, done, duration);
    }
}
