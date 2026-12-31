package dev.kansamu.pyrion;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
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
        RenderSystem.enableBlend();
        int paper=selected?0xffffbd6b:hover?0xffffefbb:compound?0xffffd9a3:0xffffe2a8;
        int border=selected?JournalStyle.ACC:hover?0xff9b5124:0xffd5a067;
        JournalStyle.cut(g,x-14,y-14,29,29,3,border);
        int inset=selected?2:1;
        JournalStyle.cut(g,x-14+inset,y-14+inset,29-2*inset,29-2*inset,3-inset,paper);
    }

    void marked(GuiGraphics g, int x, int y, boolean active) {
        float press = active ? 1 - ease(stampAge / 260) : 0;
        int size = 9 + Math.round(4 * press);
        RenderSystem.enableBlend();
        JournalStyle.lozenge(g,x,y,size/2,0xff536038);
        JournalStyle.lozenge(g,x,y,size/2-1,0xff476032);
        g.fill(x-2,y,x,y+1,0xfffff0b5);g.fill(x-1,y+1,x+1,y+2,0xfffff0b5);
        for(int t=0;t<3;t++)g.fill(x+t,y-t,x+t+1,y-t+1,0xfffff0b5);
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
        return JournalMotion.blend(0xff805339, JournalStyle.INK, dry);
    }

    // Short marginal captions share existing keys when the full name fits.
    enum Caption {
        VEYRA("维拉", "維拉", "ヴェラ", "Véra", "Veyra"),
        BAY("白沙湾", "白沙灣", "白い砂浜", "Sables blancs", "White Sand Bay"),
        LEVEL("液位", "液位", "液面", "Niveau", "Level"),
        BAND("item.pyrion.copper_band"),
        SEAM("封缝", "封縫", "目張り", "Joint", "Seal"),
        JADE("guide.pyrion.node.jade"),
        WINDEYE("穿风木", "穿風木", "カザヌキ", "Percevent", "Windeye"),
        SILL("门枕", "門枕", "敷居", "Seuil", "Sill"),
        VEIN("暗红矿脉", "暗紅礦脈", "暗赤の鉱脈", "Filon grenat", "Dark red vein"),
        RAW("粗矿", "粗礦", "原石", "Brut", "Raw ore"),
        CRYSTAL("晶石", "晶石", "結晶", "Cristal", "Crystal"),
        QUILL("羽毛笔", "羽毛筆", "羽根ペン", "Plume", "Quill"),
        LOG("原木", "原木", "原木", "Bûche", "Log"),
        SAPLING("树苗", "樹苗", "苗木", "Pousse", "Sapling"),
        STEM("留梗", "留梗", "茎を残す", "Garder la tige", "Keep stem"),
        UNRIPE("青果", "青果", "青い実", "Vert", "Unripe"),
        RIPE("成熟", "成熟", "完熟", "Mûr", "Ripe"),
        TOTEM("图腾", "圖騰", "トーテム", "Totem", "Totem"),
        MOUTH("炉口", "爐口", "炉口", "Foyer", "Hearth"),
        PYRION("manual.pyrion.begin"),
        STEEL("screen.pyrion.steel.output"),
        RED("红晶", "紅晶", "赤い結晶", "Cristal rouge", "Red crystal"),
        GRIP("木柄", "木柄", "木の柄", "Manche", "Grip"),
        RESIN("鸣脂", "鳴脂", "鳴り脂", "Résine", "Resin"),
        GAP("留空", "留空", "空ける", "Laisser vide", "Leave empty"),
        PLANK("木板", "木板", "板材", "Planche", "Plank"),
        KETTLE("炼金釜", "煉金釜", "錬金釜", "Chaudron", "Kettle"),
        GLUE("琥珀胶", "琥珀膠", "琥珀膠", "Colle", "Glue"),
        KILN("guide.pyrion.node.kiln"),
        SPEAR("长矛", "長矛", "槍", "Lance", "Spear"),
        SWORD("钢剑", "鋼劍", "鋼の剣", "Épée", "Sword"),
        MOTH("墨蛾", "墨蛾", "墨の蛾", "Phalène d’encre", "Ink moth"),
        IRON_ORE("鸣铁矿", "鳴鐵礦", "鳴り鉄鉱石", "Fer sonore", "Ringing ore"),
        OPEN("张开", "張開", "開く", "Ouvert", "Open"),
        RAIN("遇雨合拢", "遇雨合攏", "雨で閉じる", "Fermé sous la pluie", "Closes in rain"),
        FRUIT("journal.pyrion.husk"),
        LAMP("挂壳灯", "掛殼燈", "殻ランタン", "Lanterne", "Lantern"),
        SHALLOW("浅层", "淺層", "浅層", "Surface", "Shallow"),
        DEEP("深层", "深層", "深層", "Fond", "Deep"),
        RIM("釜沿", "釜沿", "釜の縁", "Bord", "Rim"),
        WAX("封蜡", "封蠟", "封蝋", "Cire", "Wax"),
        DEW("萤光露", "螢光露", "蛍の露", "Rosée", "Dew"),
        REED("簧片", "簧片", "リード", "Anche", "Reed"),
        IRON("鸣铁锭", "鳴鐵錠", "鳴り鉄", "Fer sonore", "Ringing iron"),
        ECHO("回响", "回響", "反響", "Écho", "Echo"),
        STONE("鹿鸣石", "鹿鳴石", "鹿鳴石", "Pierre", "Stag stone"),
        RESONANT("鸣脂果", "鳴脂果", "鳴り脂の実", "Fruit", "Fruit"),
        CORE("红芯", "紅芯", "赤い芯", "Cœur rouge", "Red core"),
        RING("外圈", "外圈", "外輪", "Anneau", "Ring"),
        PICK("动力镐", "動力鎬", "動力つるはし", "Pioche", "Pick"),
        SHEAR("剪绒", "剪絨", "毛刈り", "Tondre", "Shear"),
        FLEECE("丝尾绒", "絲尾絨", "絹毛", "Duvet", "Fleece"),
        ORE("燃素矿", "燃素礦", "燃素鉱石", "Pyrion", "Pyrion ore");

        private final String key;
        private final String[] fallback;

        Caption(String key) {
            this.key = key;
            fallback = null;
        }

        Caption(String simplified, String traditional, String japanese, String french, String english) {
            key = "journal.pyrion.folio." + name().toLowerCase(java.util.Locale.ROOT);
            fallback = new String[]{simplified, traditional, japanese, french, english};
        }

        Component text(String language) {
            if (fallback == null) return Component.translatable(key);
            int index = switch (language) {
                case "zh_cn" -> 0;
                case "zh_tw", "zh_hk" -> 1;
                case "ja_jp" -> 2;
                case "fr_fr", "fr_ca" -> 3;
                default -> 4;
            };
            return Component.translatableWithFallback(key, fallback[index]);
        }
    }

    private record Annotation(int x, int y, Caption caption, int color) {}

    private static Annotation ink(int x, int y, Caption caption) {
        return new Annotation(x, y, caption, 0xff523425);
    }

    private static Annotation red(int x, int y, Caption caption) {
        return new Annotation(x, y, caption, 0xff922e25);
    }

    // Row-major cells in folio_notes.png. The last cell in the sixth row is unused.
    private static final ResourceLocation NOTES = Pyrion.id("textures/gui/folio_notes.png");
    private static final Annotation[][] ANNOTATIONS = {
            {red(79, 16, Caption.LEVEL), ink(106, 60, Caption.BAND), ink(140, 60, Caption.SEAM)},
            {ink(105, 9, Caption.JADE), ink(105, 29, Caption.WINDEYE), red(105, 56, Caption.SILL)},
            {red(98, 8, Caption.VEIN), ink(81, 61, Caption.RAW), ink(137, 61, Caption.CRYSTAL)},
            {red(96, 10, Caption.QUILL), ink(87, 64, Caption.LOG), ink(132, 64, Caption.SAPLING)},
            {red(57, 61, Caption.STEM), ink(92, 61, Caption.UNRIPE), ink(139, 61, Caption.RIPE)},
            {red(88, 55, Caption.SILL), ink(128, 61, Caption.TOTEM)},
            {red(84, 18, Caption.MOUTH), ink(79, 63, Caption.PYRION), ink(132, 62, Caption.STEEL)},
            {red(101, 12, Caption.RED), ink(100, 57, Caption.GRIP), ink(137, 57, Caption.RESIN)},
            {red(77, 25, Caption.GAP)},
            {ink(23, 61, Caption.PLANK), ink(76, 63, Caption.KETTLE), ink(136, 61, Caption.GLUE)},
            {ink(24, 61, Caption.CRYSTAL), ink(88, 61, Caption.KILN), red(136, 61, Caption.PYRION)},
            {red(106, 12, Caption.STEEL), ink(91, 63, Caption.SPEAR), ink(135, 63, Caption.SWORD)},
            {ink(33, 65, Caption.MOTH), red(127, 58, Caption.IRON_ORE)},
            {ink(39, 61, Caption.OPEN), red(123, 61, Caption.RAIN)},
            {red(94, 57, Caption.FRUIT), ink(137, 60, Caption.LAMP)},
            {ink(24, 57, Caption.SHALLOW), ink(66, 57, Caption.DEEP), red(124, 9, Caption.RED)},
            {red(97, 11, Caption.RIM), ink(90, 61, Caption.WAX), ink(136, 64, Caption.DEW)},
            {ink(27, 62, Caption.REED), ink(82, 62, Caption.IRON), red(132, 62, Caption.ECHO)},
            {red(98, 58, Caption.FRUIT), ink(135, 62, Caption.SAPLING)},
            {ink(88, 61, Caption.STONE), red(135, 61, Caption.RESONANT)},
            {red(92, 12, Caption.CORE), ink(96, 58, Caption.RING), ink(134, 61, Caption.PICK)},
            {red(102, 17, Caption.SHEAR), ink(132, 63, Caption.FLEECE)},
            {red(35, 64, Caption.ORE), ink(119, 64, Caption.JADE)}
    };
    private final Component[] captions = new Component[Caption.values().length];

    boolean loadNotes(Minecraft game) {
        if (game.getResourceManager().getResource(NOTES).isEmpty()) return false;
        String language = game.getLanguageManager().getSelected();
        for (var caption : Caption.values()) captions[caption.ordinal()] = caption.text(language);
        return true;
    }

    static int panelHeight(int width) {
        return width * 72 / 160;
    }

    void panel(GuiGraphics g, Font font, int cell, int center, int y, int width) {
        int x = center - width / 2;
        RenderSystem.enableBlend();
        JournalGround.panel(g, cell, x, y, width, panelHeight(width));
        g.blit(NOTES, x, y, width, panelHeight(width), cell % 4 * 160, cell / 4 * 72, 160, 72, 640, 432);
        for (var note : ANNOTATIONS[cell]) {
            int cx = x + note.x * width / 160;
            int cy = y + note.y * width / 160;
            // Keep translations centered on their leader lines, even on narrow pages.
            int room = 2 * Math.min(cx - x, x + width - cx);
            // Gate callouts lie between the uprights and the totem on the right.
            if (cell == 1) {
                if (note.caption == Caption.JADE) {
                    cx = x + 115 * width / 160;
                    room = 84 * width / 160;
                } else {
                    room = 45 * width / 160;
                }
            }
            for (var other : ANNOTATIONS[cell]) {
                if (other != note && Math.abs(other.y - note.y) * width < 160 * font.lineHeight) {
                    room = Math.min(room, Math.abs(other.x - note.x) * width / 160);
                }
            }
            var text = captions[note.caption.ordinal()];
            if (font.width(text) <= room - 2) {
                g.drawString(font, text, cx - font.width(text) / 2, cy - 4, note.color, false);
            } else {
                JournalButton.label(g, font, text, cx - room / 2, cy - 4, room, note.color);
            }
        }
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
            default -> (int)(seconds * 2) % 4;
        };
        int left = x - size / 2;
        int top = y - size / 2;
        RenderSystem.enableBlend();
        float ink = ease((age - 30) / 390);
        RenderSystem.setShaderColor(1, 1, 1, .28f + .72f * ink);
        JournalGround.plate(g, art, left, top, size, ink);
        RenderSystem.enableBlend();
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
            int shade = fraction < .27f ? 34 : 12;
            g.fill(-i - 2, 0, -i, height, (shade << 24) | 0x482206);
            int paper = fraction < .14 ? 0xd79054 : fraction < .35 ? 0xf6c689
                    : fraction < .75 ? 0xffefbe : 0xf6dfae;
            g.fill(i, curl, i + 2, height - curl, (int)(245 * lift) << 24 | paper);
        }
        g.pose().popPose();
        g.disableScissor();
    }
}
