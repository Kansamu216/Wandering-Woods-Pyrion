package dev.kansamu.pyrion;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Project only discovered articles. A bookmark still points to the original article, even after unlocking more. */
final class JournalExplorer {
    private enum Shelf {
        PATHS, GATES, WOODS, TRIALS, TIDE, RETURN;
        Component label() { return Component.translatable("journal.pyrion.shelf." + name().toLowerCase(java.util.Locale.ROOT)); }

        static Shelf of(String key) {
            return switch (key) {
                case "gate", "walk", "trail_beyond" -> GATES;
                case "trail_home", "trail_elan", "trail_sova", "trail_canyon", "trail_lossa" -> PATHS;
                case "prepare", "parry", "stag", "golem" -> TRIALS;
                case "lossa", "seal_guard", "seal_eel", "seal_duet" -> TIDE;
                case "bearing", "armor", "outfitting", "refill", "flask", "recoil", "curios" -> RETURN;
                default -> WOODS;
            };
        }
    }

    final List<Button> controls = new ArrayList<>();
    private final List<Shelf> shelves = new ArrayList<>();
    private final List<List<Integer>> indices = new ArrayList<>();
    private final List<Row> tabs = new ArrayList<>(), rows = new ArrayList<>();
    private final Button prev, next;
    private final JournalChapters book;
    private final Font font;
    private final IntConsumer focus;
    private final int left, end, page, right, top, bottom;
    private int shelf, offset, selected;

    JournalExplorer(Font font, JournalChapters book, IntConsumer focus, IntConsumer select,
                    int left, int end, int page, int right, int top, int bottom) {
        this.font = font;
        this.book = book;
        this.focus = focus;
        this.left = left;
        this.end = end;
        this.page = page;
        this.right = right;
        this.top = top;
        this.bottom = bottom;
        var entries = book.entries(JournalChapters.EXPLORATION);
        int room = bottom - top - 49;
        for (var group : Shelf.values()) {
            var ids = new ArrayList<Integer>();
            for (int i = 0; i < entries.size(); i++)
                if (Shelf.of(book.id(entries.get(i))) == group) ids.add(i);
            if (ids.isEmpty()) continue;
            int n = shelves.size();
            shelves.add(group);
            indices.add(ids);
            int step = Math.min(30, room / Shelf.values().length);
            var tab = new Row(left, top + 18 + n * step, end - left, step - 2, b -> choose(n, 0));
            tab.assign(group.label(), ItemStack.EMPTY, Integer.toString(ids.size()));
            tabs.add(tab);
        }
        int capacity = Math.clamp(room / 21, 1, 8);
        int step = Math.min(26, room / capacity);
        for (int i = 0; i < capacity; i++) {
            int row = i;
            rows.add(new Row(page, top + 18 + i * step, right - page, step - 1,
                    b -> select.accept(indices.get(shelf).get(offset + row))));
        }
        prev = JournalControl.page(page, bottom - 17, false, false, b -> scroll(-1));
        next = JournalControl.page(right - 17, bottom - 17, true, false, b -> scroll(1));
        controls.addAll(tabs);
        controls.addAll(rows);
        controls.add(prev);
        controls.add(next);
        hide();
    }

    void hide() { for (var b : controls) b.visible = false; }

    void show(int cursor) {
        var entries = book.entries(JournalChapters.EXPLORATION);
        shelf = shelves.indexOf(Shelf.of(book.id(entries.get(cursor))));
        var ids = indices.get(shelf);
        selected = ids.indexOf(cursor);
        offset = selected / rows.size() * rows.size();
        for (int i = 0; i < tabs.size(); i++) {
            tabs.get(i).visible = true;
            tabs.get(i).chosen = i == shelf;
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            row.visible = offset + i < ids.size();
            if (!row.visible) continue;
            var node = book.node(entries.get(ids.get(offset + i)));
            row.key = book.id(entries.get(ids.get(offset+i)));
            row.chosen = offset + i == selected;
            row.assign(node.title(), new ItemStack(node.icon()), "");
        }
        prev.visible = offset > 0;
        next.visible = offset + rows.size() < ids.size();
    }

    private void choose(int group, int index) {
        int id = indices.get(group).get(index);
        focus.accept(id);
        show(id);
    }

    void scroll(int delta) {
        if (delta < 0 && prev.visible || delta > 0 && next.visible) choose(shelf, offset + delta * rows.size());
    }

    boolean key(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT ->
                choose(Math.floorMod(shelf + (key == GLFW.GLFW_KEY_LEFT ? -1 : 1), shelves.size()), 0);
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN ->
                choose(shelf, Math.floorMod(selected + (key == GLFW.GLFW_KEY_UP ? -1 : 1), indices.get(shelf).size()));
            case GLFW.GLFW_KEY_PAGE_UP -> scroll(-1);
            case GLFW.GLFW_KEY_PAGE_DOWN -> scroll(1);
            default -> { return false; }
        }
        return true;
    }

    void draw(GuiGraphics g, String exit) {
        JournalButton.label(g, font, Component.translatable("journal.pyrion.shelf.topics"), left, top + 3, end - left, JournalStyle.GOLD);
        JournalButton.label(g, font, shelves.get(shelf).label(), page, top + 3, right - page, JournalStyle.EMPH);
        if(!exit.isEmpty()){
            int width=end-left;
            var title=Component.translatable("journal.pyrion.exit","").getString().strip();
            int cap=font.width(title)+11;
            boolean split=cap+font.width(exit)+9>width;
            int y=bottom-(split?29:17);
            JournalStyle.cut(g,left,y,width,bottom-y,2,JournalStyle.SUB);
            if(split){
                g.drawString(font,title,left+5,y+4,JournalStyle.GOLD,false);
                JournalButton.label(g,font,Component.literal(exit),left+2,y+16,width-4,JournalStyle.TEXT);
            }else{
                g.drawString(font,title,left+5,y+5,JournalStyle.GOLD,false);
                g.drawString(font,exit,end-6-font.width(exit),y+5,JournalStyle.TEXT,false);
            }
        }
        int pages = (indices.get(shelf).size() + rows.size() - 1) / rows.size();
        if (pages > 1) JournalButton.label(g, font, Component.literal((1 + offset / rows.size()) + " / " + pages),
                page + 20, bottom - 13, right - page - 40, JournalStyle.EMPH);
    }

    private final class Row extends Button {
        String key="";
        private ItemStack icon;
        private String text, count;
        private boolean chosen;
        Row(int x, int y, int w, int h, OnPress press) {
            super(x, y, w, h, Component.empty(), press, DEFAULT_NARRATION);
            setTooltipDelay(Duration.ofMillis(400));
        }

        void assign(Component label, ItemStack icon, String count) {
            this.icon = icon;
            this.count = count;
            setMessage(label);
            int room = width - (icon.isEmpty() ? 16 + font.width(count) : 29);
            boolean cut = font.width(label) > room;
            text = cut ? font.plainSubstrByWidth(label.getString(), room - font.width("…")) + "…" : label.getString();
            setTooltip(cut ? Tooltip.create(label) : null);
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
            int x = getX(), y = getY(), mid = y + height / 2;
            boolean tab = icon.isEmpty(), activeTab = tab && chosen;
            int ink = tab ? (activeTab?JournalStyle.SELINK:JournalStyle.TEXT) : JournalStyle.INK;
            if (chosen || isHoveredOrFocused()) {
                int cut=tab?Math.max(1,(height-20)/2):1;
                JournalStyle.cut(g,x,y+cut,width,height-2*cut,2,activeTab ? JournalStyle.SEL : isHoveredOrFocused() ? 0x35824a1e : 0x176e431c);
            }
            if (tab) g.drawString(font, count, x + width - 6 - font.width(count), mid - 4, activeTab ? ink : JournalStyle.GOLD, false);
            else if(!JournalTrails.mark(g,key,icon,x+4,mid-8)) g.renderItem(icon, x + 4, mid - 8);
            g.drawString(font, text, x + (tab ? 7 : 24), mid - 4, ink, false);
        }
    }
}
