package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class ForgingScreen extends WorkshopScreen<ForgingMenu> {
    ForgingScreen(ForgingMenu menu, Inventory player, Component title) { super(menu, player, title, ForgingTable.OUTPUT); }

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
                g.fill(left, top, left + 16, top + 16, 200, 0x99181724);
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
        super.renderLabels(g, x, y);
        centered(g, Component.translatable("screen.pyrion.materials"), 62, 34, 82, IVORY);
        centered(g, Component.translatable("screen.pyrion.assembly.output"), 172, 34, 33, AMBER);
        progress(g, 113, 36, menu.reading(1), menu.reading(2));
        int amount = menu.reading(0);
        reservoir(g, amount, ForgingTable.CAPACITY, Component.literal(amount + " / " + ForgingTable.CAPACITY + " mB"));
        requiredFluid(g, amount, ForgingTable.CAPACITY, menu.reading(3));
        status(g, Component.translatable("screen.pyrion.forging." + menu.reading(4), menu.reading(3)), menu.reading(4) == 4);
    }
}
