package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/** The same bindings and page tabs are used in the journal and on loose research notes. */
final class JournalButton extends Button {
    private static final int GOLD = 0xffffd384;
    private final int direction;
    private final boolean darkPage;

    JournalButton(int x, int y, int width, Component label, OnPress action) {
        this(x, y, width, label, action, 0, false);
    }

    private JournalButton(int x, int y, int width, Component label, OnPress action, int direction, boolean darkPage) {
        super(x, y, width, 17, label, action, DEFAULT_NARRATION);
        this.direction = direction;
        this.darkPage = darkPage;
    }

    static JournalButton page(int x, int y, boolean forward, boolean darkPage, OnPress action) {
        var title = Component.translatable(forward ? "pyrion.note.next" : "pyrion.note.previous");
        return new JournalButton(x, y, darkPage ? 24 : 16, title, action, forward ? 1 : -1, darkPage);
    }

    @Override public void playDownSound(SoundManager manager) {
        // The journal's regular page turn already plays its own sound.
        if (direction == 0 || darkPage) {
            manager.play(SimpleSoundInstance.forUI(PyrionSounds.GUIDE_PAGE.get(), direction == 0 ? .92f : 1f));
        }
    }

    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
        int x = getX(), y = getY();
        boolean highlight = isHoveredOrFocused();
        if (direction != 0) {
            int center = x + width / 2 + (highlight ? direction : 0);
            int color = darkPage ? (highlight ? 0xfffff1c4 : 0xffd9ac62) : (highlight ? 0xffae4728 : 0xff633c23);
            g.fill(center - 5, y + 8, center + 6, y + 10, color);
            for (int i = 0; i < 5; i++) {
                int edge = center + direction * (5 - i);
                g.fill(edge - 1, y + 7 - i, edge + 1, y + 9 - i, color);
                g.fill(edge - 1, y + 9 + i, edge + 1, y + 11 + i, color);
            }
            if (highlight) g.hLine(x + 2, x + width - 3, y + 15, color);
            return;
        }
        var font = Minecraft.getInstance().font;
        g.fill(x + 2, y, x + width - 2, y + height, 0xff774522);
        g.fill(x, y + 2, x + width, y + height - 2, 0xff774522);
        g.fill(x + 1, y + 2, x + width - 1, y + height - 2, highlight ? 0xff833824 : 0xff1f473d);
        g.hLine(x + 2, x + width - 3, y + 1, 0xffdca661);
        g.hLine(x + 2, x + width - 3, y + height - 2, 0xffc89652);
        if (width > font.width(getMessage()) + 24) {
            JournalArt.star(g, x + 7, y + 8, 2, GOLD);
            JournalArt.star(g, x + width - 8, y + 8, 2, GOLD);
        }
        label(g, font, getMessage(), x + 2, y + 4, width - 4, highlight ? GOLD : 0xfff4e7c9);
    }

    static void label(GuiGraphics g, Font font, Component label, int x, int y, int width, int color) {
        int length = font.width(label);
        float scale = Math.min(1f, (width - 2f) / Math.max(1, length));
        g.pose().pushPose();
        g.pose().translate(x + (width - length * scale) / 2, y + (1 - scale) * 4, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, label, 0, 0, color, false);
        g.pose().popPose();
    }
}
