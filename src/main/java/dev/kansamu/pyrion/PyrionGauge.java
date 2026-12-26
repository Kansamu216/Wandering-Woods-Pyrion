package dev.kansamu.pyrion;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;

/** A single glass in the active menu. The number always uses the latest server value. */
final class PyrionGauge {
    private int previous = -1;
    private int capacity;
    private long changed;
    private float from;
    private float shown;
    private float destination;

    void draw(GuiGraphics g, int x, int y, int width, int height, int amount, int limit) {
        long now = Util.getMillis();
        float target = Math.clamp(amount / (float)Math.max(1, limit), 0f, 1f);
        if (previous < 0 || capacity != limit) {
            shown = from = destination = target;
            changed = now - 1000;
        }
        float t = Math.clamp((now - changed) / 360f, 0f, 1f);
        shown = destination + (from - destination) * (1 - t) * (1 - t);
        if (amount != previous && previous >= 0 && capacity == limit) {
            from = shown;
            destination = target;
            changed = now;
            t = 0;
        }
        if (target == 0 || target == 1) shown = from = destination = target;
        previous = amount;
        capacity = limit;
        boolean vertical = height > width;
        int end = x + width;
        int bottom = y + height;
        int length = vertical ? height : width;
        int fill = Math.clamp(Math.round(shown * length), amount > 0 ? 1 : 0, length);
        g.fill(x - 2, y - 2, end + 2, bottom + 2, 0xff986033);
        g.fill(x - 1, y - 1, end + 1, bottom + 1, 0xff120f15);
        g.fill(x, y, end, bottom, 0xff142327);
        int right = vertical ? end : x + fill;
        int surface = vertical ? bottom - fill : y;
        int depth = bottom - surface;
        if (fill > 0) {
            g.fillGradient(x, surface, right, bottom, 0xffff8053, 0xff8e183c);
            g.fill(x, surface, right, surface + 1, 0xffffd08c);
            double time = (now % 60000L) * Math.PI / 1500;
            if (!vertical || fill < height - 1) {
                for (int i = x; i < right; i += 2) {
                    int wave = (int)Math.round(Math.sin((i - x) * .31 + time));
                    int row = Math.clamp(surface + wave, y, bottom - 1);
                    g.fill(i, row, Math.min(i + 2, right), row + 1, 0xffffdeb0);
                }
            }
            if (depth >= 5 && right - x >= 6) {
                for (int i = 0; i < (vertical ? 7 : 3); i++) {
                    int bx = x + 2 + (i * 29 + 7) % (right - x - 4);
                    int by = bottom - 2 - (int)(((now + 997L * i) % 3200) * (depth - 3) / 3200);
                    g.fill(bx, by, bx + 1, by + 1, 0xcaffdf93);
                }
            }
            if (t < 1) {
                int alpha = (int)(175 * (1 - t)) << 24;
                int shine = alpha | 0xffefb5;
                if (vertical) g.fill(x, surface, end, Math.min(bottom, surface + 3), shine);
                else g.fill(Math.max(x, right - 3), y, right, bottom, shine);
            }
        }
        for (int i = 1; i < 8; i++) {
            int tick = i * length / 8;
            int size = i % 2 == 0 ? 4 : 2;
            if (vertical) g.fill(end - size - 2, bottom - tick, end, bottom - tick + 1, 0xbbe8d8ae);
            else g.fill(x + tick, bottom - size, x + tick + 1, bottom, 0xbbe8d8ae);
        }
        g.fill(x + 1, y + 1, end - 1, y + 2, 0x50ffffff);
        if (vertical) {
            g.fill(x + 2, y, x + 5, bottom, 0x33ffffff);
            g.fill(x + 7, y + 3, x + 8, bottom - 4, 0x33ffffff);
        }
    }
}
