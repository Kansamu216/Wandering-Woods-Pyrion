package dev.kansamu.pyrion;

import dev.kansamu.pyrion.ForgingPlan.Material;
import dev.kansamu.pyrion.JournalRecipes.Layout;
import dev.kansamu.pyrion.JournalRecipes.Page;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Interactive illustrations on the paper page. All coordinates are in scaled GUI pixels. */
final class JournalSheet {
    private static final int INK = JournalStyle.INK, GREEN = JournalStyle.EMPH, RUST = 0xff9b4029;
    private final Font font;
    private final JournalRecipes recipes;
    private final java.util.Map<String, GuideRoute.Node> articles = new LinkedHashMap<>();
    private final List<Link> links = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private final List<ItemStack> slots = new ArrayList<>();

    JournalSheet(Font font, JournalRecipes recipes, List<GuideRoute> routes) {
        this.font = font;
        this.recipes = recipes;
        for (var route : routes) {
            for (var node : route.nodes()) {
                articles.put(node.study() == null ? node.key() : node.study().article(), node);
            }
        }
    }

    record Link(int x, int y, int width, int height, ItemStack stack, String article, List<Page> pages,
                int choices) {
        boolean active() { return article != null || !pages.isEmpty(); }
    }

    void clearLinks() { links.clear(); }

    Link hover(double x, double y) {
        for (var link : links) {
            if (x >= link.x && x < link.x + link.width && y >= link.y && y < link.y + link.height) return link;
        }
        return null;
    }

    void tooltip(GuiGraphics g, Link link, int x, int y) {
        var text = new ArrayList<Component>();
        var name = link.stack.getHoverName().copy();
        if (link.stack.getCount() > 1) name.append(" \u00d7" + link.stack.getCount());
        text.add(name);
        if (link.choices > 1) text.add(Component.translatable("journal.pyrion.choices", link.choices));
        if (!link.pages.isEmpty()) text.add(Component.translatable("journal.pyrion.follow"));
        var target = link.article == null ? null : articles.get(link.article);
        if (target != null) text.add(Component.translatable("journal.pyrion.lookup", target.label()));
        g.renderComponentTooltip(font, text, x, y);
    }

    private static String source(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!id.getNamespace().equals(Pyrion.ID)) return null;
        return switch (id.getPath()) {
            case "raw_pyrion" -> "ore";
            case "jadevein_log", "jadevein_sapling" -> "jade";
            case "wooden_frame" -> "frame";
            case "pyrion_tank" -> "tank";
            case "research_table" -> "study";
            case "redheart_log" -> "stock";
            case "silverwillow_log", "inkplume_log" -> "forest_spar";
            case "ring_resin", "raw_ring_iron", "ring_bloom" -> "gather";
            case "amber_glue" -> "material/glue";
            case "tough_thread", "wind_leather" -> "material/thread";
            case "chime_sand" -> "material/sand";
            case "glow_amber" -> "grotto";
            case "tide_pearl" -> FieldStudy.TIDE.article();
            case "sluice_pin" -> "seal_guard";
            case "storm_barb" -> "seal_eel";
            case "twin_crest" -> "seal_duet";
            case "wind_floss" -> FieldStudy.DRIFT.article();
            case "frost_resin" -> FieldStudy.RIME.article();
            case "sulfur_crystal" -> FieldStudy.CINDER.article();
            case "stranded_fruit", "clay_shell" -> "drift_shore";
            case "driftfruit" -> "driftfruit";
            case "loom_silk" -> "wildlife";
            case "pond_star", "moon_coral", "shed_crown" -> "stag";
            case "precision_transmission", "golem_core" -> "golem";
            default -> null;
        };
    }

    void item(ItemStack stack, int x, int y, int width, int height, int choices) {
        if (stack.isEmpty()) return;
        var pages = recipes.making(stack);
        String article = source(stack);
        // The doubling recipe needs a first core. Its source page also lists the recipe.
        if (stack.is(Pyrion.GOLEM_CORE.get()) && articles.containsKey("golem")) pages = List.of();
        if (!pages.isEmpty() && !"material/glue".equals(article) && !"frame".equals(article)) article = null;
        if (article != null && !articles.containsKey(article)) {
            article = article.startsWith("desk/") && articles.containsKey("trail_beyond") ? "trail_beyond" : null;
        }
        links.add(new Link(x, y, width, height, stack, article, pages, choices));
    }

    private static final class Line {
        final ItemStack display;
        final int available;
        final int choices;
        int needed;

        Line(Material material, Inventory inventory) {
            var alternatives = material.ingredient().getItems();
            choices = alternatives.length;
            ItemStack example = alternatives[0];
            int count = 0;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                var stack = inventory.getItem(i);
                if (!stack.isEmpty() && material.ingredient().test(stack)) {
                    if (count == 0) example = stack;
                    count += stack.getCount();
                }
            }
            display = example.copyWithCount(1);
            available = count;
        }
    }

    // Count the whole batch, including repeated slots and interchangeable tag members.
    void prepare(Page recipe, Inventory inventory) {
        small = recipe.cells().size() <= 2 && switch(recipe.layout()){case MIX,GRID,EQUIP,EXTRACT -> false; default -> true;};
        lines.clear();
        slots.clear();
        var groups = new LinkedHashMap<List<Item>, Line>();
        for (var material : recipe.cells()) {
            var variants = material.ingredient().getItems();
            if (variants.length == 0) {
                slots.add(ItemStack.EMPTY);
                continue;
            }
            var key = Arrays.stream(variants).map(ItemStack::getItem).toList();
            var line = groups.computeIfAbsent(key, ignored -> new Line(material, inventory));
            line.needed += material.count();
            slots.add(line.display.copyWithCount(material.count()));
        }
        lines.addAll(groups.values());
    }

    private boolean small;

    private int roomHeight=203;
    private boolean tight(){return !small&&lines.size()==3&&roomHeight>=147&&roomHeight<163;}
    int bandY(){return small?62:tight()?85:92;}
    private int labelH(){return tight()?14:17;}
    private int pitch(){return tight()?16:18;}
    private int perPage(){return Math.max(1,(roomHeight-bandY()-labelH())/pitch());}
    int lastStockPage(int height){roomHeight=height;return Math.max(0,(lines.size()-1)/perPage());}

    void draw(GuiGraphics g, Page recipe, int left, int top, int right, int stockPage) {
        var station = recipe.station();
        g.renderItem(station, left, top);
        item(station, left, top, 16, 16, 1);
        String suffix = switch (recipe.layout()) {
            case MIX -> Component.translatable("journal.pyrion.mix").getString();
            case COOK -> Component.translatable("journal.pyrion.fuel").getString();
            case CRUSH, WASH -> recipe.note().getString();
            case TABLE, EXTRACT -> recipe.note().getString().isEmpty()
                    ? (recipe.fluid() == 0 ? "" : recipe.fluid() + " mB") : recipe.note().getString();
            case HAMMER -> Component.translatable("journal.pyrion.hits", BenchAnvil.Work.hits(slots.getFirst())).getString();
            default -> recipe.fluid() == 0 ? "" : recipe.fluid() + " mB";
        };
        int suffixWidth = Math.min(font.width(suffix), (right - left) / 2);
        int end = right - 6 - suffixWidth;
        g.drawString(font, font.substrByWidth(station.getHoverName(), end - left - 23).getString(), left + 20, top + 4, GREEN, false);
        if (!suffix.isEmpty()) JournalButton.label(g, font, Component.literal(suffix), end, top + 4, suffixWidth + 2, RUST);
        boolean equipment = recipe.layout() == Layout.EQUIP;
        boolean grid = equipment || recipe.layout() == Layout.GRID || recipe.layout() == Layout.MIX;
        int width = grid ? 57 + (equipment ? 24 : 0) : 19 * slots.size();
        boolean compact = right - left < width + 36;
        boolean stacked = compact && !grid && recipe.layout() != Layout.EXTRACT;
        int start = Math.max(left + 1, (left + right - width - (stacked ? 0 : 48)) / 2);
        int middle = top + (stacked ? 32 : small ? 34 : tight()?45:48);
        int output = compact ? right - 21 : Math.min(right - 20, start + width + 25);
        if (recipe.layout() == Layout.EXTRACT) {
            var tool = new ItemStack(Alchemy.Essence.of(recipe.result()).tool.item.get());
            g.renderItem(tool, start, middle - 28);
            item(tool, start, middle - 28, 16, 16, 1);
            g.drawString(font, font.substrByWidth(tool.getHoverName(), right - start - 22).getString(),
                    start + 18, middle - 24, GREEN, false);
        }
        for (int i = 0; i < slots.size(); i++) {
            int cell = equipment ? i - 1 : i;
            int x = start, y = middle - 8;
            if (grid && cell >= 0) {
                x += (equipment ? 24 : 0) + (cell % 3) * 19;
                y += (cell / 3 - 1) * 19;
            } else if (!grid) {
                x += i * 19;
            }
            var stack = slots.get(i);
            drawSlot(g, stack, x, y, equipment && cell < 0);
            item(stack, x, y, 17, 17, recipe.cells().get(i).ingredient().getItems().length);
        }
        if (stacked) {
            int center = (left + right) / 2;
            output = center - 8;
            for (int i = 0; i < 5; i++) g.fill(center - 5 + i, middle + 13 + i, center + 5 - i, middle + 14 + i, RUST);
            middle += 29;
        } else if (!compact) {
            g.fill(start + width, middle - 1, output - 9, middle + 1, RUST);
            for (int i = 0; i < 5; i++) g.fill(output - 13 + i, middle - 5 + i, output - 11 + i, middle + 5 - i, RUST);
        }
        if (!compact || stacked) {
            drawSlot(g, recipe.result(), output, middle - 8, true);
            links.add(new Link(output, middle - 8, 16, 16, recipe.result(), null, List.of(), 1));
        }
        int y = top + (small?49:tight()?74:79);
        var result = recipe.result();
        var caption = result.getHoverName().copy().append(" ×" + result.getCount());
        JournalButton.label(g,font,caption,left,y,right-left-4,JournalStyle.ACC);
        y = top + bandY();
        var have = Component.translatable("journal.pyrion.counts");
        if(lines.size()>perPage())have=Component.literal(have.getString().replace(" ",""));
        int room = right - left - 7;
        int countWidth = Math.max(4, Math.min(lines.size()>perPage()?room-74:room/2, font.width(have)+2));
        JournalStyle.cut(g,left,y,room+2,14,2,0xfff6d59c);
        var batch=Component.translatable("journal.pyrion.batch");
        JournalButton.label(g, font, batch, left + 1, y + 3, lines.size() > perPage() ? 19 : room - countWidth - 4, JournalStyle.INK);
        JournalButton.label(g, font, have, left + room - countWidth - 2, y + 3, countWidth, JournalStyle.INK);
        if(lines.size()>perPage()){
            String n=(stockPage+1)+"/"+Math.ceilDiv(lines.size(),perPage());
            JournalButton.label(g,font,Component.literal(n),left+35,y+3,21,JournalStyle.ACC);
        }
        y += labelH();
        for(int index=stockPage*perPage();index<Math.min(lines.size(),(stockPage+1)*perPage());index++){
            var line=lines.get(index);
            item(line.display, left, y, right - left - 5, Math.min(17,pitch()), line.choices);
            var link = links.getLast();
            String count = line.available + " / " + line.needed;
            int x = right - 7 - font.width(count);
            if (line.available >= line.needed) g.fill(left, y, right - 5, y + Math.min(17,pitch()), 0x16507449);
            JournalImprint.draw(g,line.display,left,y);
            g.renderItem(line.display, left, y);
            String mark = link.active() ? " ›" : "";
            var name = font.substrByWidth(line.display.getHoverName(), x - left - 23 - font.width(mark));
            g.drawString(font, name.getString() + mark, left + 20, y + 4, link.active() ? GREEN : INK, false);
            g.drawString(font, count, x, y + 4, line.available >= line.needed ? GREEN : RUST, false);
            JournalPaper.ledger(g,left,right,y+pitch()-1);
            y += pitch();
        }
    }

    private void drawSlot(GuiGraphics g, ItemStack stack, int x, int y, boolean accent) {
        if(!accent) {
            JournalStyle.cut(g,x-1,y-1,18,18,1,stack.isEmpty()?0xffefd09b:0xffd69656);
            g.fill(x,y,x+16,y+16,stack.isEmpty()?0xffffe3ac:0xffffd38b);
        } else JournalStyle.pocket(g,x,y,true);
        if (stack.isEmpty()) return;
        g.renderItem(stack, x, y);
        g.renderItemDecorations(font, stack, x, y);
    }

    /** Top view. The tray faces the reader, with the specimen funnel above the right front cell. */
    void kettle(GuiGraphics g, int left, int top, int right) {
        int cell = 17;
        int x = (left + right - 5 * cell) / 2;
        int front = top + 2 * cell;
        // Register the funnel before the footprint so its smaller hover target wins.
        item(new ItemStack(Items.GLOW_BERRIES), x + 3 * cell, front, 16, 16, 1);
        machine(g, x + cell, top + cell, cell, 3, 2, 0xff715141, Pyrion.MECHANICAL_POT.get().asItem(), null);
        kettlePort(g, x + 2 * cell, top, Pyrion.BUCKET.get(), RUST);
        kettlePort(g, x, front, Items.WATER_BUCKET, 0xff365d79);
        kettlePort(g, x + 4 * cell, front, Pyrion.SHAFT.get().asItem(), 0xff896627);
        kettlePort(g, x + cell, front + cell, Pyrion.VIAL.get(), GREEN);
        g.renderItem(new ItemStack(Items.GLOW_BERRIES), x + 3 * cell, front);
    }

    private void kettlePort(GuiGraphics g, int x, int y, Item port, int color) {
        var stack = new ItemStack(port);
        g.fill(x, y, x + 16, y + 16, color);
        g.renderItem(stack, x, y);
        item(stack, x, y, 16, 16, 1);
    }

    private static int workshopCell(int left, int right) {
        return Math.min(21, (right - left - 6) / 7);
    }

    int workshopHeight(int left, int right) {
        return 3 * workshopCell(left, right) + 6;
    }

    /** Looking down from the operator's side. The kiln outlet is front right, the furnace inlet rear left. */
    void workshop(GuiGraphics g, int left, int top, int right) {
        int cell = workshopCell(left, right);
        int x = (left + right - 7 * cell) / 2;
        machine(g, x, top, cell, 3, 2, 0xffd4ae87, Pyrion.CORE.get().asItem(), "kiln");
        machine(g, x + 3 * cell, top + cell, cell, 3, 2, 0xff94adad, Pyrion.STEEL_FURNACE.get().asItem(), "steel");
        machine(g, x + 6 * cell, top + 2 * cell, cell, 1, 1, 0xffd4b992, Pyrion.CRANK.get().asItem(), "crank");
        int joint = x + 3 * cell;
        int y = top + cell + cell / 2;
        g.fill(joint - 5, y - 2, joint + 4, y + 2, 0xffb0e6c6);
        int drive = x + 6 * cell;
        g.fill(drive - 3, y + cell - 2, drive + 2, y + cell + 2, JournalStyle.ACC);
    }

    private void machine(GuiGraphics g, int x, int y, int cell, int w, int h, int color, Item item, String article) {
        int width = w * cell, height = h * cell;
        g.fill(x, y, x + width - 1, y + height - 1, color);
        for (int i = 1; i < w; i++) g.fill(x + i * cell - 1, y, x + i * cell, y + height - 1, 0x58fff0bf);
        if (h > 1) {
            g.hLine(x, x + width - 2, y + cell - 1, 0x58fff0bf);
            g.fill(x + cell + 1, y + height - 3, x + cell * 2 - 1, y + height, 0xffefb958);
        }
        var stack = new ItemStack(item);
        float scale = (height - 3) / 16f;
        g.pose().pushPose();
        g.pose().translate(x + width / 2f, y + height / 2f, 0);
        g.pose().scale(scale, scale, 1);
        g.renderItem(stack, -8, -8);
        g.pose().popPose();
        if (article == null) item(stack, x, y, width, height, 1);
        else links.add(new Link(x, y, width, height, stack, article, List.of(), 1));
    }
}
