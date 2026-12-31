package dev.kansamu.pyrion;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

abstract class WorkshopScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    static final int IVORY = JournalStyle.TEXT;
    static final int AMBER = JournalStyle.ACC;
    static final int GARNET = 0xff972820;
    static final int INK = 0xff542b18;
    private static final ResourceLocation DROP = Pyrion.id("textures/gui/pyrion_drop.png");
    private final PyrionGauge glass = new PyrionGauge();
    private final int output;

    WorkshopScreen(M menu, Inventory inventory, Component title, int outputSlot) {
        super(menu, inventory, title);
        output = outputSlot;
        boolean tank = menu.slots.isEmpty();
        imageWidth = 204;
        imageHeight = tank ? 124 : 218;
    }

    @Override public void render(GuiGraphics graphics, int x, int y, float tick) {
        super.render(graphics, x, y, tick);
        renderTooltip(graphics, x, y);
    }

    @Override protected void renderBg(GuiGraphics g, float tick, int x, int y) {
        WorkshopFrameArt.bench(g, leftPos, topPos, menu.slots.isEmpty());
        for (var slot : menu.slots) {
            if (!slot.isActive()) continue;
            int sx = leftPos + slot.x;
            int sy = topPos + slot.y;
            if (slot.container instanceof Inventory) WorkshopFrameArt.inventorySlot(g, sx, sy, slot.getContainerSlot() < 9);
            else JournalStyle.pocket(g, sx, sy, slot.index == output);
        }
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        centered(g, title, 102, 12, 151, IVORY);
        if (!menu.slots.isEmpty()) centered(g, playerInventoryTitle, 21 + Math.min(font.width(playerInventoryTitle), 68) / 2, 119, 68, INK);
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
        g.fill(x, 87, x + 1, 98, 0xffffefc7);
    }

    void drop(GuiGraphics g, int x, int y) {
        RenderSystem.enableBlend();
        g.blit(DROP, x, y, 0, 0, 16, 16, 16, 16);
        RenderSystem.disableBlend();
    }

    // Keep operating instructions off the panel. Inspect the arrow or gauge for details.
    @Override protected void renderTooltip(GuiGraphics g, int x, int y) {
        super.renderTooltip(g, x, y);
        if (menu.slots.isEmpty() || hoveredSlot != null || !menu.getCarried().isEmpty()) return;
        if (overProcess(x, y) || isHovering(22, 88, 77, 9, x, y)) {
            Component status = processStatus();
            if (status != null) g.renderTooltip(font, status, x, y);
        }
    }

    @javax.annotation.Nullable Component processStatus() { return null; }

    boolean overProcess(int x, int y) {
        return isHovering(103, 56, 44, 11, x, y);
    }

    void progress(GuiGraphics g, int x, int width, int done, int duration) {
        int percent = Math.clamp(done * 100 / Math.max(1, duration), 0, 100);
        centered(g, Component.literal(percent + "%"), x + width / 2, 36, width, IVORY);
        g.fill(x, 59, x + width, 63, 0xffa7653e);
        g.fill(x + 1, 60, x + width, 62, 0xffffd990);
        int end = x + (width - 1) * percent / 100;
        if (end > x) {
            g.fill(x, 59, end, 63, 0xffbc6638);
            g.fill(x, 60, end, 62, 0xffb54223);
            Folio.lozenge(g, end - 1, 60, 3, JournalStyle.DEEP);
            Folio.lozenge(g, end - 1, 60, 2, 0xffec626a);
            Folio.lozenge(g, end - 1, 59, 1, 0xffffdf97);
        }
        for (int i = 0; i < 5; i++) {
            g.fill(x + width + i, 56 + i, x + width + i + 2, 58 + i, AMBER);
            g.fill(x + width + i, 64 - i, x + width + i + 2, 66 - i, AMBER);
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
