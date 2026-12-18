package dev.kansamu.pyrion;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Ink, fittings and illustrations. The clock runs while an integrated server is paused. */
final class JournalArt {
    private static final ResourceLocation BRASS = Pyrion.id("textures/gui/journal_brass.png");
    private static final ResourceLocation PLATES = Pyrion.id("textures/gui/journal_plates.png");
    private static final int GILT = 0xffdfb966;
    private final long opened = Util.getMillis();
    private long turned = opened;
    private long stamped = -1000;
    private float seconds, motion, age, stampAge;
    private boolean reverse;

    void turn(boolean backwards) {
        reverse = backwards;
        turned = Util.getMillis();
    }

    void stamp() {
        stamped = Util.getMillis();
    }

    void frame(float scale) {
        long now = Util.getMillis();
        motion = scale;
        seconds = (now - opened) * .001f * scale;
        age = scale == 0 ? 1000 : (now - turned) / scale;
        stampAge = scale == 0 ? 1000 : (now - stamped) / scale;
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    static void star(GuiGraphics g, int x, int y, int radius, int color) {
        g.hLine(x - radius, x + radius, y, color);
        g.vLine(x, y - radius - 1, y + radius + 1, color);
        if (radius > 2) g.fill(x - 1, y - 1, x + 2, y + 2, color);
    }

    void seal(GuiGraphics g, int x, int y, int size) {
        RenderSystem.enableBlend();
        g.blit(BRASS, x - size / 2, y - size / 2, size, size, 128, 0, 16, 16, 192, 32);
    }

    void setting(GuiGraphics g, int x, int y, boolean selected, boolean hover, boolean compound) {
        int style = selected ? 1 : hover ? 2 : compound ? 3 : 0;
        RenderSystem.enableBlend();
        g.blit(BRASS, x - 16, y - 16, 32, 32, style * 32, 0, 32, 32, 192, 32);
        if (selected) {
            int offset = 14 + Math.round(3 * (1 - ease(age / 260)));
            for (int i = -1; i <= 1; i += 2) {
                for (int j = -1; j <= 1; j += 2) {
                    int cornerX = x + offset * i, cornerY = y + offset * j;
                    g.hLine(cornerX, cornerX - 4 * i, cornerY, GILT);
                    g.vLine(cornerX, cornerY, cornerY - 5 * j, GILT);
                }
            }
        }
    }

    void marked(GuiGraphics g, int x, int y, boolean active) {
        float press = active ? 1 - ease(stampAge / 260) : 0;
        int size = 11 + Math.round(6 * press);
        RenderSystem.enableBlend();
        g.blit(BRASS, x - size / 2, y - size / 2, size, size, 160, 0, 11, 11, 192, 32);
    }

    /** Both ingredients feed the central vial. */
    void blend(GuiGraphics g, int x, int y0, int y1, boolean selected, boolean known) {
        int ink = selected ? GILT : known ? 0xff85bea6 : 0xff99865f;
        g.fill(x, Math.min(y0, y1), x + 1, Math.max(y0, y1) + 1, ink);
        if (selected && motion > 0) {
            float t = (seconds * .66f) % 1;
            star(g, x, Math.round(Mth.lerp(t, y0, y1)), 2, 0xffffedac);
        } else if (Math.abs(y0 - y1) > 8) {
            star(g, x, (y0 + y1) / 2, 1, ink);
        }
    }

    // Darken the ink in reading order without delaying the player's ability to read or click.
    int ink(int y, int start, int end) {
        float offset = Mth.clamp((y - start) / (float)Math.max(1, end - start), 0, 1);
        float dry = ease((age - offset * 210) / 300);
        return Mth.color(0.56f - dry * .31f, .35f - dry * .19f, .16f - dry * .045f) | 0xff000000;
    }

    // Columns in journal_plates.png. Each column has four hand-drawn poses.
    enum Plate {
        MOTH, BERRIES, LANTERN, ORE, STILL, FLOWER, TREE, STAG, WHEEL;

        static Plate forTopic(String key) {
            return switch (key) {
                case "apparition", "wildlife", "sample/imprint", "sample/dream", "sample/lure" -> MOTH;
                case "crown", "stag", "bearing" -> STAG;
                case "light", "cave_lamp", "lantern", "husk", "lossa", "sample/guide", "sample/ember" -> LANTERN;
                case "sample/light", "sample/growth", "sample/bond", "sample/float", "driftfruit" -> BERRIES;
                case "echo", "resonance", "iron", "sample/echo", "sample/dew", "sample/night", "sample/preserve" -> FLOWER;
                case "ore", "grotto", "sample/crystal", "sample/kindle", "sample/heat", "cinder" -> ORE;
                case "wood", "stock", "gate", "walk", "canopy", "undergrove", "forest_spar", "resin", "understory" -> TREE;
                case "alchemy", "kettle", "sample/bubble", "sample/tide", "sample/filter", "tide" -> STILL;
                case "automation", "parts", "drive", "assembly", "trouble", "upgrade", "create_drive", "module" -> WHEEL;
                default -> null;
            };
        }
    }

    void illustration(GuiGraphics g, Plate art, int x, int y, int available) {
        int size = Mth.clamp((available + 4) / 32, 1, 4) * 32;
        int frame = switch (art) {
            case MOTH -> Math.max(0, (int)(seconds * 7) % 14 - 10);
            case LANTERN, STILL -> (int)(seconds * 6) % 4;
            case ORE -> (int)(seconds * 2) % 4;
            default -> 0;
        };
        int left = x - size / 2;
        int top = y - size / 2;
        RenderSystem.enableBlend();
        float ink = ease((age - 30) / 390);
        RenderSystem.setShaderColor(1, 1, 1, .28f + .72f * ink);
        g.blit(PLATES, left, top, size, size, art.ordinal() * 32, frame * 32, 32, 32, 288, 128);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        int margin = size / 2 + 9;
        star(g, x - margin, y, 2, 0xffab6c3e);
        star(g, x + margin, y, 2, 0xffab6c3e);
        if (ink < 1) {
            int pen = top + Math.round((1 - ink) * 32) * (size / 32);
            star(g, x + size / 3, pen, 2, 0xffdf913b);
            star(g, x - size / 4, pen + 4, 1, 0xfffffbac);
        }
    }

    /** A curling page edge sweeps from the fore-edge to the binding, or outwards on return. */
    void turnEdge(GuiGraphics g, int left, int top, int right, int bottom) {
        if (motion < .01f || age >= 340) return;
        float progress = ease(age / 340);
        float lift = Mth.sin(progress * Mth.PI);
        int fold = Math.round(Mth.lerp(reverse ? progress : 1 - progress, left, right));
        int width = Math.round((right - left) * .19f * lift);
        if (width < 2) return;
        g.enableScissor(left, top, right, bottom);
        g.pose().pushPose();
        g.pose().translate(fold, top, 300);
        if (reverse) g.pose().scale(-1, 1, 1);
        int height = bottom - top;
        for (int i = 0; i < width; i += 2) {
            float fraction = i / (float)width;
            int curl = (int)(fraction * fraction * lift * 9);
            int shade = (int)(82 * (1 - fraction) * lift);
            g.fill(-i - 2, 0, -i, height, (shade << 24) | 0x482206);
            int paper = fraction < .2 ? 0xc09461 : fraction < .4 ? 0xe7bd87
                    : fraction < .75 ? 0xffefbe : 0xf6dfae;
            g.fill(i, curl, i + 2, height - curl, (int)(245 * lift) << 24 | paper);
        }
        g.pose().popPose();
        g.disableScissor();
    }
}
