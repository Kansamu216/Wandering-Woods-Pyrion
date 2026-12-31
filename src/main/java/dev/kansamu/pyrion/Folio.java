package dev.kansamu.pyrion;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Shared paper, chapter tabs and workshop frames, in scaled GUI pixels. */
final class Folio {
    static final int GOLD = 0xffedbe74, PALE = 0xffffedc1, NIGHT = 0xff2e4843, SHADOW = 0xff192c2b;
    static final int[] BAND = {0xff91462e, 0xff296251, 0xff765173, 0xff365773};
    static final int[] WASH = {0xfff5dbc1, 0xffd9e8d4, 0xffebdce2, 0xffdbe5e6};
    private static final ResourceLocation BOOK = Pyrion.id("textures/gui/field_journal.png");

    private Folio() {}

    static void title(GuiGraphics g, int x, int y, int w, int chapter) {
        cut(g, x - 2, y, w, 19, 1, WASH[chapter]);
        cut(g, x - 2, y, 20, 19, 1, BAND[chapter]);
    }

    static void lozenge(GuiGraphics g, int x, int y, int radius, int color) {
        for (int i = -radius; i <= radius; i++) {
            int half = radius - Math.abs(i);
            g.fill(x - half, y + i, x + half + 1, y + i + 1, color);
        }
    }

    static void cut(GuiGraphics g, int x, int y, int w, int h, int corner, int color) {
        g.fill(x, y + corner, x + w, y + h - corner, color);
        for (int i = 0; i < corner; i++) {
            int inset = corner - i;
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
    }

    static void edge(GuiGraphics g, int x, int y, int w, int h) {
        cut(g, x, y, w, h, 3, SHADOW);
        cut(g, x + 1, y + 1, w - 2, h - 2, 2, 0xff223c3b);
    }

    static void paper(GuiGraphics g, int x, int y, int w, int h) {
        RenderSystem.enableBlend();
        g.blit(BOOK, x, y, w, h, 171f, 20f, 126, 139, 320, 180);
        g.fill(x, y, x + w, y + h, 0xa6fffdf4);
    }

    static void page(GuiGraphics g, int x, int y, int w, int h, boolean split) {
        edge(g, x, y, w, h);
        g.fill(x + 9, y + 25, x + w - 11, y + h - 11, 0xffc4ac86);
        g.fill(x + 9, y + 25, x + w - 12, y + h - 12, 0xfff7e8c9);
        paper(g, x + 9, y + 25, w - 21, h - 37);
        if (split) {
            int mid = x + w / 2;
            g.fill(x + 9, y + 25, mid - 1, y + h - 11, NIGHT);
            g.fill(mid - 1, y + 25, mid + 1, y + h - 11, SHADOW);
        }
    }

    static void button(GuiGraphics g, int x, int y, int w, int h, boolean highlight) {
        cut(g, x, y, w, h, 2, highlight ? 0xff98462e : 0xff356456);
    }
}
