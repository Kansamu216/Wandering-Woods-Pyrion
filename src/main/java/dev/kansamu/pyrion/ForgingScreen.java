package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class ForgingScreen extends WorkshopScreen<ForgingMenu> {
    private static final String ORDER = "screen.pyrion.forging.order.";

    ForgingScreen(ForgingMenu menu, Inventory player, Component title) { super(menu, player, title, ForgingTable.OUTPUT); }

    @Override protected void init() {
        super.init();
        int x = leftPos + 91;
        for (int limit : ForgingTable.LIMITS) {
            var button = addRenderableWidget(new OrderButton(x, topPos + 115, limit));
            button.active = !minecraft.player.isSpectator();
            button.setTooltip(Tooltip.create(limit == 0 ? Component.translatable(ORDER + "continuous")
                    : Component.translatable(ORDER + "start", limit)));
            x += 24;
        }
    }

    private void selectLimit(int limit) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, limit);
    }

    private final class OrderButton extends Button {
        private final int limit;

        OrderButton(int x, int y, int limit) {
            super(x, y, 22, 15, Component.literal(limit == 0 ? "∞" : Integer.toString(limit)),
                    button -> ForgingScreen.this.selectLimit(limit), DEFAULT_NARRATION);
            this.limit = limit;
        }

        private final JournalMotion touch = new JournalMotion();

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
            int x = getX(), y = getY();
            boolean selected = menu.reading(ForgingTable.LIMIT) == limit;
            if (selected) WorkshopFrameArt.action(g, x, y, width, height, touch.hover(isHoveredOrFocused()));
            else Folio.cut(g, x, y, width, height, 2, isHoveredOrFocused() ? 0xffffedbb : 0xffe6a963);
            centered(g, getMessage(), x + width / 2, y + 3, width - 4, selected ? JournalStyle.SELINK : INK);
        }
    }

    @Override protected void renderBg(GuiGraphics g, float tick, int x, int y) {
        super.renderBg(g, tick, x, y);
        ForgingPlan plan = menu.preview(minecraft.level);
        if (plan == null) return;
        for (int i = 0; i <= ForgingTable.OUTPUT; i++) {
            var slot = menu.getSlot(i);
            var expected = i == ForgingTable.OUTPUT ? plan.result() : plan.ingredient(i);
            var held = slot.getItem();
            int left = leftPos + slot.x;
            int top = topPos + slot.y;
            if (held.isEmpty() && !expected.isEmpty()) {
                g.renderFakeItem(expected, left, top);
                g.fill(left, top, left + 16, top + 16, 200, 0x99ffdb99);
            }
            if (i == ForgingTable.OUTPUT) continue;
            if (!held.isEmpty() && (expected.isEmpty() || !plan.allows(i, held))) {
                g.fill(left, top + 17, left + 16, top + 19, GARNET);
            } else if (expected.getCount() > held.getCount()) {
                g.drawString(font, String.valueOf(expected.getCount()), left + 10, top - 8, AMBER, true);
            }
        }
    }

    @Override protected void renderTooltip(GuiGraphics graphics, int x, int y) {
        super.renderTooltip(graphics, x, y);
        if (hoveredSlot == null || hoveredSlot.hasItem() || !menu.getCarried().isEmpty()
                || hoveredSlot.index > ForgingTable.OUTPUT) return;
        var plan = menu.preview(minecraft.level);
        if (plan == null) return;
        var sample = hoveredSlot.index == ForgingTable.OUTPUT ? plan.result() : plan.ingredient(hoveredSlot.index);
        if (!sample.isEmpty()) graphics.renderTooltip(font, sample, x, y);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        centered(g, title, 102, 12, 151, IVORY);
        int limit = menu.reading(ForgingTable.LIMIT);
        if (limit > 0) centered(g, Component.literal(menu.reading(ForgingTable.COMPLETED) + "/" + limit), 52, 119, 68, INK);
        centered(g, Component.translatable("screen.pyrion.materials"), 62, 34, 82, IVORY);
        centered(g, Component.translatable("screen.pyrion.assembly.output"), 172, 34, 33, AMBER);
        progress(g, 113, 36, menu.reading(1), menu.reading(2));
        int amount = menu.reading(0);
        reservoir(g, amount, ForgingTable.CAPACITY, Component.literal(amount + " / " + ForgingTable.CAPACITY + " mB"));
        requiredFluid(g, amount, ForgingTable.CAPACITY, menu.reading(3));
    }

    @Override boolean overProcess(int x, int y) {
        return isHovering(113, 56, 41, 11, x, y);
    }

    @Override Component processStatus() {
        int state = menu.reading(4);
        if (state == 5) return null;
        return Component.translatable("screen.pyrion.forging." + state, menu.reading(3));
    }
}
