package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Ribbon geometry is in screen pixels so the rim and type shadows stay thin at every GUI scale. */
final class BossRibbon {
    record Life(float health, float trail) {}

    private static final int MILK = 0xfffffaf0;
    private final GuiGraphics gui;
    private final Font font = Minecraft.getInstance().font;
    private final int z, center, side, top, y, height;
    private int bottom;

    BossRibbon(GuiGraphics gui, int eventY) {
        this.gui = gui;
        z = Math.max(1, (int)Minecraft.getInstance().getWindow().getGuiScale());
        center = gui.guiWidth() * z / 2;
        side = Math.min(center - 34 * z, Math.round(center * (.25f + .04f * z)));
        // Vanilla's first bar starts at GUI y=12. Preserve every later bar's accumulated offset.
        top = (eventY - 12) * z;
        y = top + 27 * z + 19;
        height = 4 * z;
        bottom = y + height + 2 * z;
    }

    int bottom() {
        return Math.ceilDiv(bottom, z);
    }

    @SuppressWarnings("deprecation")
    private void batch(Runnable draw) {
        var pose = gui.pose();
        pose.pushPose();
        try {
            pose.scale(1f / z, 1f / z, 1);
            gui.drawManaged(draw);
        } finally {
            pose.popPose();
        }
    }

    private void titles(Component title, Component subtitle) {
        line(title, center, top + 6 * z + 3, z + 1, 2 * side, MILK, true, 1);
        line(subtitle, center, top + 17 * z + 10, z, 2 * side, 0xffe1dfd6, z >= 3, 1);
    }

    private static int fade(int color, float alpha) {
        return (color & 0xffffff) | Math.round((color >>> 24) * alpha) << 24;
    }

    private void glyph(Component text, int x, int y, float size, int color) {
        if ((color >>> 24) < 4) return;
        var pose = gui.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(size, size, 1);
        gui.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    private void line(Component text, int mid, int y, float size, int maxWidth, int color, boolean heavy, float alpha) {
        int width = font.width(text);
        size = Math.min(size, maxWidth / (float)Math.max(1, width));
        int x = mid - Math.round(width * size / 2);
        Component plain = Component.literal(text.getString());
        int shade = fade(0xbe151520, alpha);
        glyph(plain, x, y + 2, size, shade);
        glyph(plain, x + (heavy ? 2 : 1), y + 1, size, shade);
        glyph(plain, x - 1, y + 1, size, fade(0xa4131723, alpha));
        glyph(plain, x, y - 1, size, fade(0x97141720, alpha));
        if (heavy) glyph(plain, x + 2, y - 1, size, fade(0x92141720, alpha));
        glyph(text, x, y, size, fade(color, alpha));
        if (heavy) {
            glyph(text, x + 1, y, size, fade(color, alpha));
            if (size >= 4) glyph(text, x, y + 1, size, fade(color, alpha * .9f));
        }
    }

    private void shape(int left, int top, int width, int h, int tip, int color) {
        for (int row = 0; row < h; row++) {
            int inset = Math.max(0, tip - Math.min(row, h - 1 - row));
            if (width > 2 * inset) gui.fill(left + inset, top + row, left + width - inset, top + row + 1, color);
        }
    }

    // Clip the fill against the outer bevel, keeping the moving edge vertical.
    private void inside(int left, int top, int width, int h, int length, int color) {
        for (int row = 0; row < h; row++) {
            int inset = Math.max(0, h / 2 - 1 - Math.min(row, h - 1 - row));
            int end = Math.min(width - inset, length);
            if (end > inset) gui.fill(left + inset, top + row, left + end, top + row + 1, color);
        }
    }

    private void track(int left, int width, Life life) {
        int rim = Mth.clamp(z - 1, 1, 2);
        shape(left - 2 * rim, y - rim, width + 4 * rim, height + 3 * rim, height / 2 + rim, 0x53101929);
        shape(left - rim, y - rim, width + 2 * rim, height + 2 * rim, height / 2 - 1 + rim, 0xb6191421);
        shape(left, y, width, height, height / 2 - 1, life == null ? 0xff433d4e : 0x9e542d36);
        if (life == null) return;
        int fill = life.health() > 0 ? Math.max(2, Math.round(width * life.health())) : 0;
        int trail = Math.round(width * life.trail());
        if (trail > fill) inside(left, y, width, height, trail, 0xffffc564);
        inside(left, y, width, height, fill, 0xffff5956);
    }

    void single(Component title, Component subtitle, Life life, float ward, int marked) {
        batch(() -> {
            titles(title, subtitle);
            track(center - side, 2 * side, life);
            int percent = Math.max(life.health() > 0 ? 1 : 0, Math.round(100 * life.health()));
            String value = percent + "%";
            digits(value, center - side - 5 * z - numberWidth(value), y + height / 2, MILK);
            if (ward > 0) shield(ward, marked);
        });
    }

    private void shield(float ward, int marked) {
        int left = center - side + 3 * z, width = 2 * (side - 3 * z);
        int start = y + height + 2 * z, h = 2 * z + 2;
        bottom = start + h + 1;
        int color = marked < 0 ? 0xffc8f6ff : marked == 1 ? 0xffffdf78 : 0xff71e8f4;
        int count = marked < 0 ? 1 : 9;
        int fill = Math.max(1, Math.round(width * ward));
        for (int i = 0; i < count; i++) {
            int x = i * width / count;
            int len = (i + 1) * width / count - x - (i + 1 == count ? 0 : 2);
            shape(left + x - 1, start - 1, len + 2, h + 2, h / 2, 0x9c171828);
            shape(left + x, start, len, h, h / 2 - 1, 0x9560535c);
            if (fill > x) inside(left + x, start, len, h, fill - x, color);
        }
    }

    void pair(Component title, Component subtitle, Life left, Life right, int down, int ticks) {
        batch(() -> {
            titles(title, subtitle);
            int gap = 4 * z;
            for (int slot = 0; slot < 2; slot++) {
                Life life = slot == 0 ? left : right;
                if (life == null && slot != down) continue;
                track(slot == 0 ? center - side : center + gap, side - gap, life);
                Component name = LossaTrials.duoName(slot);
                int space = center - side - 6 * z;
                int offset = side + 5 * z + Math.min(space, font.width(name) * z) / 2;
                line(name, center + (slot == 0 ? -offset : offset), y - 2 * z, z, space,
                        slot == 0 ? 0xffffd277 : 0xff8fefff, true, 1);
            }
            if (down >= 0 && ticks > 0) timer(Math.ceilDiv(ticks, 20));
        });
    }

    private void timer(int seconds) {
        String value = seconds < 10 ? "00:0" + seconds : "00:" + seconds;
        int mid = y + height + 12 * z;
        bottom = mid + 7 * z;
        shape(center - 25 * z, mid - 7 * z, 50 * z, 14 * z, 6 * z, 0x94141722);
        int color = seconds <= 3 ? 0xffffa278 : MILK;
        digits(value, center + 6 * z - numberWidth(value) / 2, mid, color);
        int unit = Math.max(1, z - 1);
        for (int row = 0; row < CLOCK.length; row++) {
            for (int col = 0; col < 9; col++) {
                if (CLOCK[row].charAt(col) != '#') continue;
                int x = center - 14 * z + unit * (col - 4), py = mid + unit * (row - 4);
                gui.fill(x, py, x + unit, py + unit, color);
            }
        }
    }

    void hint(Component text, float alpha, int stackBottom) {
        int mid = Math.max((int)(gui.guiHeight() * z * .207f), (stackBottom + 14) * z);
        int half = Math.round(center * .77f);
        int width = 2 * half - 16 * z;
        float scale = Math.min(z + 1, width / (float)Math.max(1, font.width(text)));
        batch(() -> {
            shape(center - half, mid - 9 * z, half * 2, 18 * z, 8 * z, fade(0x77171e2b, alpha));
            line(text, center, mid - Math.round(4 * scale), scale, width, 0xfffffcf6, true, alpha);
        });
    }

    private static final String[] CLOCK = {
        "...###...", "....#....", "..#####..", ".#.....#.", "#...#...#", "#...#...#", "#....#..#", ".#.....#.", "..#####.."
    };

    // Pixel numerals keep small percentages and the recovery clock legible at 2x.
    private static final String[][] FIG = {
        {"01110", "10001", "10001", "10001", "10001", "10001", "01110"},
        {"00100", "01100", "00100", "00100", "00100", "00100", "01110"},
        {"01110", "10001", "00001", "00010", "00100", "01000", "11111"},
        {"11110", "00001", "00001", "01110", "00001", "00001", "11110"},
        {"00010", "00110", "01010", "10010", "11111", "00010", "00010"},
        {"11111", "10000", "10000", "11110", "00001", "00001", "11110"},
        {"00110", "01000", "10000", "11110", "10001", "10001", "01110"},
        {"11111", "00001", "00010", "00010", "00100", "00100", "00100"},
        {"01110", "10001", "10001", "01110", "10001", "10001", "01110"},
        {"01110", "10001", "10001", "01111", "00001", "00010", "01100"},
        {"00", "00", "11", "00", "00", "11", "00"},
        {"1100001", "1100010", "0000100", "0001000", "0010000", "0100011", "1000011"}
    };

    private static String[] figure(char ch) {
        return FIG[ch == ':' ? 10 : ch == '%' ? 11 : ch - '0'];
    }

    private int numberWidth(String value) {
        int width = -1;
        for (int i = 0; i < value.length(); i++) width += figure(value.charAt(i))[0].length() + 1;
        return width * z;
    }

    private void digits(String value, int start, int mid, int tint) {
        for (int shadow = 1; shadow >= 0; shadow--) {
            int x = start + shadow, top = mid - 7 * z / 2 + shadow * 2;
            for (int i = 0; i < value.length(); i++) {
                String[] rows = figure(value.charAt(i));
                for (int row = 0; row < rows.length; row++) {
                    int py = top + row * z;
                    for (int col = 0; col < rows[row].length(); col++) {
                        if (rows[row].charAt(col) != '1') continue;
                        int px = x + col * z;
                        gui.fill(px, py, px + z + (z >= 3 ? 1 : 0), py + z, shadow == 0 ? tint : 0xab13111a);
                    }
                }
                x += (rows[0].length() + 1) * z;
            }
        }
    }
}
