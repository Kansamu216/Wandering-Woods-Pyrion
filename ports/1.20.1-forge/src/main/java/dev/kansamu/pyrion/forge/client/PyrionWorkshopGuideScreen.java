package dev.kansamu.pyrion.forge.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Small procedural field journal used by the Forge guide item. */
public final class PyrionWorkshopGuideScreen extends Screen {
    private static final int PANEL = 0xF0E8D5B8;
    private static final int INK = 0xFF40291E;
    private static final int MUTED = 0xFF765645;
    private static final String[] SECTION_LABELS = {"Basics", "Exploration", "Alchemy", "Mechanics"};
    private static final String[] SECTION_BODY = {
            "Gather materials, follow the workshop recipes, and keep the journal nearby.",
            "Explore each region and record the samples that unlock new research routes.",
            "Research samples at the table to turn discoveries into useful workshop results.",
            "Use the wrench on workshop machines to rotate their working direction."
    };
    private int section;

    public PyrionWorkshopGuideScreen() {
        super(Component.translatable("item.pyrion.workshop_guide"));
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(420, width - 32);
        int left = (width - panelWidth) / 2;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(left + panelWidth - 74, height / 2 + 104, 64, 20)
                .build());
        int tabWidth = Math.max(76, (panelWidth - 24) / SECTION_LABELS.length);
        for (int index = 0; index < SECTION_LABELS.length; index++) {
            int selected = index;
            addRenderableWidget(Button.builder(Component.literal(SECTION_LABELS[index]),
                            button -> section = selected)
                    .bounds(left + 12 + index * tabWidth, height / 2 - 104, tabWidth - 4, 20)
                    .build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int panelWidth = Math.min(420, width - 32);
        int panelHeight = 236;
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        graphics.fill(left, top, left + panelWidth, top + panelHeight, PANEL);
        graphics.fill(left, top, left + panelWidth, top + 3, INK);
        graphics.fill(left, top + panelHeight - 3, left + panelWidth, top + panelHeight, INK);
        graphics.drawString(font, title, left + 16, top + 18, INK, false);
        graphics.drawString(font,
                Component.literal("Section " + (section + 1) + " / " + SECTION_LABELS.length),
                left + 16, top + 42, MUTED, false);
        graphics.drawWordWrap(font, Component.literal(SECTION_BODY[section]),
                left + 16, top + 66, panelWidth - 32, INK);
        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
