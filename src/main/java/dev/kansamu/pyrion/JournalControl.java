package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

final class JournalControl extends Button {
    private final JournalMotion touch=new JournalMotion();
    private final int direction;
    private final boolean darkPage;

    JournalControl(int x, int y, int width, Component label, OnPress action) {
        this(x, y, width, label, action, 0, false);
    }

    private JournalControl(int x, int y, int width, Component label, OnPress action, int direction, boolean darkPage) {
        super(x, y, width, 17, label, action, DEFAULT_NARRATION);
        this.direction = direction;
        this.darkPage = darkPage;
    }

    static JournalControl page(int x, int y, boolean forward, boolean darkPage, OnPress action) {
        var title = Component.translatable(forward ? "pyrion.note.next" : "pyrion.note.previous");
        return new JournalControl(x, y, darkPage ? 24 : 16, title, action, forward ? 1 : -1, darkPage);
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
        float a=touch.hover(highlight);
        if (direction != 0) {
            int center = x + width / 2 + Math.round(2*direction*a);
            int color = darkPage ? (highlight ? JournalStyle.TEXT : JournalStyle.ACC) : (highlight ? 0xffae4728 : JournalStyle.INK);
            g.fill(center - 5, y + 8, center + 6, y + 10, color);
            for (int i = 0; i < 5; i++) {
                int edge = center + direction * (5 - i);
                g.fill(edge - 1, y + 7 - i, edge + 1, y + 9 - i, color);
                g.fill(edge - 1, y + 9 + i, edge + 1, y + 11 + i, color);
            }
            return;
        }
        var font = Minecraft.getInstance().font;

        int ink = highlight ? JournalStyle.SELINK : JournalStyle.ACC;
        JournalStyle.cut(g, x, y, width, height, 2, highlight ? JournalStyle.SEL : 0xfff7d499);
        JournalButton.label(g, font, getMessage(), x + 2, y + 4, width - 4, ink);
    }
}
