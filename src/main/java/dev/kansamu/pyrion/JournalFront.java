package dev.kansamu.pyrion;

import dev.kansamu.pyrion.JournalChapters.Entry;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Two facing pages: leads on the left, searchable subjects on the right. */
final class JournalFront {
    private static final int INK = 0xff442d21, HERB = 0xff365948, BROWN = 0xff82492a;
    private final JournalChapters book;
    private final JournalIndex index;
    private final Consumer<String> open;
    private final Font font;
    private final int left, right, top, bottom, margin, paper;
    final List<AbstractWidget> controls = new ArrayList<>();
    private final List<Row> results = new ArrayList<>();
    private final Button prev, next;
    final EditBox query;
    private List<Entry> matches;
    private int offset;
    private boolean visible;

    JournalFront(Font font, JournalChapters book, JournalIndex index, Consumer<String> open,
                 int left, int margin, int paper, int right, int top, int bottom) {
        this.font = font;
        this.book = book;
        this.index = index;
        this.open = open;
        this.left = left;
        this.margin = margin;
        this.paper = paper;
        this.right = right;
        this.top = top;
        this.bottom = bottom;
        query = new EditBox(font, paper + 4, top + 5, right - paper - 8, 13, label("search"));
        query.setBordered(false);
        query.setTextColor(INK);
        query.setMaxLength(56);
        query.setHint(label("search").withStyle(s -> s.withColor(0x805b3a)));
        controls.add(query);
        int count = Math.max(1, (bottom - top - 39) / 21);
        for (int i = 0; i < count; i++) {
            Row row = new Row(paper, top + 20 + i * 21, right - paper, 20, null);
            results.add(row);
            controls.add(row);
        }
        var leads = index.leads();
        int stride = Math.min(62, (bottom - top - 20) / Math.max(1, leads.size()));
        for (int i = 0; i < leads.size(); i++) {
            var lead = leads.get(i);
            var row = new Row(left, top + 18 + i * stride, margin - left, stride - 2, lead.text());
            row.subject(book.article(lead.id()));
            controls.add(row);
        }
        prev = JournalButton.page(paper, bottom - 18, false, false, b -> scroll(-results.size()));
        next = JournalButton.page(right - 16, bottom - 18, true, false, b -> scroll(results.size()));
        controls.add(prev);
        controls.add(next);
        query.setResponder(s -> filter(s));
        filter("");
        show(false);
    }

    static net.minecraft.network.chat.MutableComponent label(String key) {
        return Component.translatable("journal.pyrion.front." + key);
    }

    boolean freshPair() {
        return query.getValue().isEmpty() && matches.size() == 2
                && book.id(matches.getFirst()).equals("ore") && book.id(matches.getLast()).equals("jade");
    }

    void show(boolean value) {
        visible = value;
        if (!value) query.setFocused(false);
        for (var widget : controls) widget.visible = value;
        if (value) scroll(0);
    }

    private void filter(String text) {
        matches = index.search(text);
        offset = 0;
        scroll(0);
    }

    void scroll(int delta) {
        offset = Mth.clamp(offset + delta, 0, Math.max(0, matches.size() - results.size()));
        prev.visible = visible && offset > 0;
        next.visible = visible && offset + results.size() < matches.size();
        for (int i = 0; i < results.size(); i++) {
            var row = results.get(i);
            row.visible = visible && i + offset < matches.size();
            if (row.visible) row.subject(matches.get(i + offset));
        }
    }

    boolean key(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_UP -> scroll(-1);
            case GLFW.GLFW_KEY_DOWN -> scroll(1);
            case GLFW.GLFW_KEY_PAGE_UP -> scroll(-results.size());
            case GLFW.GLFW_KEY_PAGE_DOWN -> scroll(results.size());
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (!query.isFocused()) return false;
                if (!matches.isEmpty()) open.accept(book.id(matches.get(offset)));
            }
            default -> { return false; }
        }
        return true;
    }

    void draw(GuiGraphics g) {
        JournalButton.label(g, font, label("leads"), left, top + 4, margin - left, HERB);
        g.hLine(left, margin - 1, top + 15, 0xffb78e5b);
        g.fill(paper, top, right, top + 16, 0x55fff4d6);
        g.hLine(paper, right - 1, top + 16, query.isFocused() ? HERB : BROWN);
        if (matches.isEmpty()) {
            g.drawWordWrap(font, label("empty"), paper + 3, top + 26, right - paper - 6, BROWN);
        } else {
            String counter = (offset + 1) + "–" + Math.min(offset + results.size(), matches.size()) + " / " + matches.size();
            JournalButton.label(g, font, Component.literal(counter), paper + 16, bottom - 14, right - paper - 32, BROWN);
        }
    }

    private final class Row extends Button {
        private final Component clue;
        private ItemStack icon;
        private Component title;
        private String key;

        Row(int x, int y, int w, int h, Component clue) {
            super(x, y, w, h, Component.empty(), b -> open.accept(((Row)b).key), DEFAULT_NARRATION);
            this.clue = clue;
        }

        void subject(Entry entry) {
            var node = book.node(entry);
            key = book.id(entry);
            icon = new ItemStack(node.icon());
            title = node.title();
            var text = clue == null ? title : title.copy().append("\n").append(clue);
            setMessage(text);
            boolean clipped = font.width(title) > width - 30
                    || clue != null && font.split(clue, width - 10).size() * 11 + 19 > height;
            setTooltip(clipped ? Tooltip.create(text) : null);
            setTooltipDelay(java.time.Duration.ofMillis(450));
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY();
            boolean hover = isHoveredOrFocused();
            if (hover) g.fill(x, y, x + width, y + height, 0x22a35922);
            if (clue != null) g.fill(x, y + 2, x + 2, y + height - 2, hover ? BROWN : HERB);
            int pad = clue == null ? 1 : 5;
            g.renderItem(icon, x + pad, y + 2);
            String titleText = title.getString();
            if (font.width(titleText) > width - 30) titleText = font.plainSubstrByWidth(titleText, width - 37) + "…";
            g.drawString(font, titleText, x + pad + 19, y + 6, hover ? BROWN : INK, false);
            g.drawString(font, "›", x + width - 6, y + 5, BROWN, false);
            if (clue == null) return;
            int dy = 21;
            for (var line : font.split(clue, width - 10)) {
                if (dy + 9 > height) break;
                g.drawString(font, line, x + 6, y + dy, HERB, false);
                dy += 11;
            }
        }
    }
}
