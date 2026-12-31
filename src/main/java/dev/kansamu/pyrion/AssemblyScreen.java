package dev.kansamu.pyrion;

import static dev.kansamu.pyrion.EquipmentAssembly.CAPACITY;
import static dev.kansamu.pyrion.EquipmentAssembly.WORK;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class AssemblyScreen extends WorkshopScreen<AssemblyMenu> {
    private static final String KEY = "screen.pyrion.assembly.";
    private Button start;

    AssemblyScreen(AssemblyMenu menu, Inventory player, Component title) {
        super(menu, player, title, AssemblyMenu.OUTPUT);
    }

    @Override protected void init() {
        super.init();
        start = addRenderableWidget(new StartButton(leftPos + 111, topPos + 66));
    }

    private final class StartButton extends Button {
        StartButton(int x, int y) {
            super(x, y, 72, 15, Component.translatable(KEY + "start"),
                    button -> AssemblyScreen.this.begin(), DEFAULT_NARRATION);
        }

        private final JournalMotion touch = new JournalMotion();

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
            int x = getX();
            int y = getY();
            boolean lit = active && isHoveredOrFocused();
            if (active) WorkshopFrameArt.action(g, x, y, width, height, touch.hover(lit));
            else Folio.cut(g, x, y, width, height, 2, 0xffe6a963);
            if (menu.state() == 4 || menu.state() == 3) {
                int fill = (width - 4) * menu.reading(2) / WORK;
                g.fill(x + 2, y + height - 3, x + 2 + fill, y + height - 1, 0xffb54223);
            }
            centered(g, getMessage(), x + width / 2, y + 3, width - 6, active ? 0xfffff2da : INK);
        }
    }

    private void begin() {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.operation().ordinal());
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float tick) {
        start.active = menu.state() == 2 && !minecraft.player.isSpectator();
        start.setMessage(Component.translatable(KEY + switch (menu.operation()) {
            case INSTALL -> "install";
            case REMOVE -> "remove";
            case SWAP -> "swap";
            case ASSEMBLE -> "start";
        }));
        super.render(g, mouseX, mouseY, tick);
    }

    private ItemStack preview() {
        return menu.getSlot(AssemblyMenu.OUTPUT).hasItem() ? ItemStack.EMPTY : menu.getSlot(AssemblyMenu.PREVIEW).getItem();
    }

    @Override protected void renderBg(GuiGraphics g, float tick, int x, int y) {
        super.renderBg(g, tick, x, y);
        ItemStack sample = preview();
        if (sample.isEmpty()) return;
        var output = menu.getSlot(AssemblyMenu.OUTPUT);
        int left = leftPos + output.x;
        int top = topPos + output.y;
        g.renderFakeItem(sample, left, top);
        g.fill(left, top, left + 16, top + 16, 200, 0x66181724);
    }

    @Override protected void renderTooltip(GuiGraphics g, int x, int y) {
        super.renderTooltip(g, x, y);
        if (hoveredSlot != menu.getSlot(AssemblyMenu.OUTPUT) || !menu.getCarried().isEmpty()) return;
        ItemStack sample = preview();
        if (!sample.isEmpty()) g.renderTooltip(font, sample, x, y);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        centered(g, Component.translatable(KEY + "gear"), 28, 33, 30, IVORY);
        boolean finished = menu.getSlot(AssemblyMenu.OUTPUT).hasItem();
        centered(g, Component.translatable(KEY + (finished ? "output" : "preview")), 126, 32, 37, AMBER);
        centered(g, Component.translatable(KEY + "return"), 167, 32, 38, AMBER);
        int amount = menu.reading(0);
        int cost = menu.reading(1);
        int state = menu.state();
        reservoir(g, amount, CAPACITY, Component.literal(amount + " / " + CAPACITY + " mB"));
        boolean showCost = state >= 1 && state <= 4;
        if (showCost) {
            requiredFluid(g, amount, CAPACITY, cost);
        }
        int progress = finished ? WORK : menu.reading(2);
        centered(g, Component.literal(menu.reading(4) + " RPM  ·  " + progress * 100 / WORK + "%"), 141, 119, 78, INK);
    }

    @Override boolean overProcess(int x, int y) {
        return isHovering(111, 66, 72, 15, x, y);
    }

    @Override Component processStatus() {
        int cost = menu.reading(1);
        var status = Component.translatable(KEY + menu.state(), Math.max(0, cost - menu.reading(0)));
        if (menu.state() >= 1 && menu.state() <= 4) status.append(" · ").append(Component.translatable(KEY + "cost", cost));
        return status;
    }
}
