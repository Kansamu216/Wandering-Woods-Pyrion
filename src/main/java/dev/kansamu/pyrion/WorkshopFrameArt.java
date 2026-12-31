package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;

/** Machine-specific layout on the journal's apricot wood frame. */
final class WorkshopFrameArt {
    private WorkshopFrameArt() {}

    static void bench(GuiGraphics g, int x, int y, boolean tank) {
        JournalStyle.timber(g, x, y, 204, tank ? 124 : 218);
        JournalStyle.cut(g, x + 10, y + 26, 184, tank ? 86 : 58, 3, JournalStyle.NIGHT);
    }

    static void inventorySlot(GuiGraphics g, int x, int y, boolean hotbar) {
        JournalStyle.cut(g, x - 1, y - 1, 18, 18, 1, hotbar ? 0xffffdc97 : 0xffffe2aa);
        JournalStyle.cut(g, x - 1, y - 1, 17, 17, 1, hotbar ? 0xffb76837 : 0xffcc8752);
        g.fill(x, y, x + 16, y + 16, hotbar ? 0xffe2a166 : 0xffeeba83);
    }

    static void action(GuiGraphics g, int x, int y, int w, int h, float hover) {
        JournalStyle.cut(g, x, y, w, h, 3, JournalStyle.BARK);
        JournalStyle.cut(g, x + 1, y + 1, w - 2, h - 2, 2, 0xff75321c);
        JournalStyle.cut(g, x + 1, y + 1, w - 2, h - 4, 2, JournalMotion.blend(0xffe79249, 0xffffdf91, hover));
        JournalStyle.cut(g, x + 2, y + 2, w - 4, h - 5, 1, JournalMotion.blend(JournalStyle.SEL, JournalStyle.HOVER, hover));
    }
}
