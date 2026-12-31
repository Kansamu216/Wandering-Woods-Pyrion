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
    private static final int INK = JournalStyle.INK, HERB = JournalStyle.EMPH, BROWN = JournalStyle.EMPH;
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
    private final boolean hasNotes;

    JournalFront(Font font, JournalChapters book, JournalIndex index, Consumer<String> open,
                 int left, int margin, int paper, int right, int top, int bottom, boolean hasNotes) {
        this.hasNotes = hasNotes;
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
        query = new EditBox(font, paper + 19, top + 5, right - paper - 23, 13, label("search"));
        query.setBordered(false);
        query.setTextColor(INK);
        query.setTextShadow(false);
        query.setMaxLength(56);
        controls.add(query);
        int count = Math.max(1, (bottom - top - 39) / 21);
        for (int i = 0; i < count; i++) {
            Row row = new Row(paper, top + 20 + i * 21, right - paper, 20, null);
            results.add(row);
            controls.add(row);
        }
        var leads = index.leads();
        int stride = Math.min(64, (bottom - top - 20) / Math.max(1, leads.size()));
        for (int i = 0; i < leads.size(); i++) {
            var lead = leads.get(i);
            var row = new Row(left, top + 18 + i * stride, margin - left, stride - 2, lead.text());
            row.number = i+1;
            row.subject(book.article(lead.id()));
            controls.add(row);
        }
        prev = JournalControl.page(paper, bottom - 18, false, false, b -> scroll(-results.size()));
        next = JournalControl.page(right - 16, bottom - 18, true, false, b -> scroll(results.size()));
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

    int plateWidth() {return Math.min(160,Math.min(right-paper-8,(bottom-top-36)*160/72));}
    int plateY(){return (top+21+bottom-plateWidth()*72/160)/2;}
    void scroll(int delta) {
        offset = Mth.clamp(offset + delta, 0, Math.max(0, matches.size() - results.size()));
        prev.visible = visible && offset > 0;
        next.visible = visible && offset + results.size() < matches.size();
        for (int i = 0; i < results.size(); i++) {
            var row = results.get(i);
            row.visible = visible && i + offset < matches.size();
            if(row.visible){
                row.illustrated = hasNotes && freshPair() && plateWidth()>56;
                int half = plateWidth()/2;
                int split = (paper+right)/2-half+half*46/50;
                row.setX(row.illustrated?(i==0?(paper+right)/2-half:split):paper);
                row.setY(row.illustrated?plateY():top+20+i*21);
                row.setWidth(row.illustrated?(i==0?half*46/50:plateWidth()-half*46/50):right-paper);
                row.setHeight(row.illustrated?plateWidth()*72/160+4:20);
                row.subject(matches.get(i+offset));
            }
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
        int pen=query.isFocused()?HERB:0xff976140;
        JournalButton.label(g, font, label("leads"), left, top + 5, margin - left, JournalStyle.GOLD);
        g.fill(left+2,top+16,margin-3,top+17,0xffc99660);
        g.fill(paper+1,top+16,right-2,top+17,query.isFocused()?HERB:0xffc99660);
        int x=paper+4,y=top+4;
        g.fill(x+2,y,x+6,y+1,pen);g.fill(x+2,y+7,x+6,y+8,pen);
        g.fill(x,y+2,x+1,y+6,pen);g.fill(x+7,y+2,x+8,y+6,pen);
        for(int i:new int[]{1,6})for(int k:new int[]{1,6})g.fill(x+i,y+k,x+i+1,y+k+1,pen);
        for(int k=0;k<4;k++)g.fill(x+6+k,y+6+k,x+8+k,y+7+k,pen);
        if(!query.isFocused() && query.getValue().isEmpty())g.drawString(font,label("search"),paper+19,top+5,0xff75442a,false);
        if((!hasNotes || !freshPair()) && !matches.isEmpty()){
            for(int n=0;n<results.size();n++){
                int base=top+20+n*21+19;
                JournalPaper.row(g,paper+21,right-1,base,n+offset>=matches.size());
            }
        }
        if (matches.isEmpty()) {
            int lineY = top + 26;
            for (var line : WorkshopGuideScreen.wrap(font, label("empty"), right - paper - 6)) {
                g.drawString(font, line, paper + 3, lineY, BROWN, false);
                lineY += 11;
            }
        } else if(matches.size()>results.size()) {
            String counter = (offset + 1) + "–" + Math.min(offset + results.size(), matches.size()) + " / " + matches.size();
            JournalButton.label(g, font, Component.literal(counter), paper + 16, bottom - 14, right - paper - 32, BROWN);
        }
    }

    private final class Row extends Button {
        private final Component clue;
        private final JournalMotion touch=new JournalMotion();
        private ItemStack icon;
        private int number;
        private boolean illustrated;
        private Component title;
        private List<net.minecraft.util.FormattedCharSequence> lines = List.of();
        private int indent, lineTop, pitch;
        private float scale;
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
            boolean clipped = font.width(title) > width - 30;
            if (clue != null) {
                // Use the full line below the number before reducing the text size.
                indent = 24;
                scale = 1;
                lines = WorkshopGuideScreen.wrap(font, clue, width - indent - 4);
                if (18 + lines.size() * 10 > height) {
                    indent = 3;
                    for (int size = 10; size >= 8; size--) {
                        scale = size / 10f;
                        lines = WorkshopGuideScreen.wrap(font, clue, (width - indent - 3) * 10 / size);
                        if (18 + lines.size() * size <= height) break;
                    }
                }
                int count = Math.max(1, lines.size());
                pitch = Math.max(8, Math.min(11, (height - 18) / count));
                lineTop = Math.max(18, Math.min(20, height - pitch * count));
                clipped |= lineTop + pitch * count > height;
            }
            setTooltip(clipped ? Tooltip.create(text) : null);
            setTooltipDelay(java.time.Duration.ofMillis(450));
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY();
            boolean hover = isHoveredOrFocused();
            if(illustrated){
                // The panel already supplies both localized captions.
                if (hover) g.hLine(x + 3, x + width - 4, y + height - 2, JournalStyle.ACC);
                return;
            }
            float warmth=touch.hover(hover);
            if(warmth>0){
                int zone=clue==null?19:Math.min(height,lineTop + pitch * lines.size());
                JournalStyle.cut(g,x+1,y,width-3,zone,2,(Math.round(29*warmth)<<24)|0xb56020);
            }

            int pad = clue == null ? 2 : 3;
            if(clue==null){
                if(!JournalTrails.mark(g,key,icon,x+pad,y+2)){
                    JournalImprint.draw(g,icon,x+pad,y+2);
                    g.renderItem(icon,x+pad,y+2);
                }
            }
            else {
                String order=number<10?"0"+number:""+number;
                JournalStyle.cut(g,x+2,y+3,17,13,2,0xfff5d398);
                g.drawString(font,order,x+5,y+6,0xff95421e,false);
            }
            String titleText = title.getString();
            if (font.width(titleText) > width - 30) titleText = font.plainSubstrByWidth(titleText, width - 37) + "…";
            g.drawString(font, titleText, x + pad + 21, y + 6, clue!=null ? JournalStyle.ACC : hover ? BROWN : INK, false);
            if(hover)g.drawString(font, "›", x + width - 6, y + 5, clue!=null?JournalStyle.GOLD:BROWN, false);
            if (clue == null) return;
            int visible = Math.min(lines.size(), (height - lineTop) / pitch);
            for (int i = 0; i < visible; i++) {
                int dy = lineTop + pitch * i;
                if (pitch >= 10) JournalPaper.row(g, x + indent - 1, x + width - 2, y + dy + 9, false);
                g.pose().pushPose();
                g.pose().translate(x + indent, y + dy, 0);
                g.pose().scale(scale, scale, 1);
                if (i == visible - 1 && visible < lines.size()) {
                    int cap = (int)((width - indent - 3) / scale);
                    g.enableScissor(0, 0, cap - font.width("…"), 10);
                    g.drawString(font, lines.get(i), 0, 0, 0xff583621, false);
                    g.disableScissor();
                    g.drawString(font, "…", cap - font.width("…"), 0, 0xff583621, false);
                } else {
                    g.drawString(font, lines.get(i), 0, 0, 0xff583621, false);
                }
                g.pose().popPose();
            }
        }
    }
}
