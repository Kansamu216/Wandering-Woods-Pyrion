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
    private static final int INK = 0xff40291e, GREEN = 0xff245344, RUST = 0xff923e24;
    private final Font font;
    private final JournalRecipes recipes;
    private final java.util.Set<String> articles;
    private final List<Link> links = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private final List<ItemStack> slots = new ArrayList<>();

    JournalSheet(Font font, JournalRecipes recipes, List<GuideRoute> routes) {
        this.font = font;
        this.recipes = recipes;
        articles = routes.stream().flatMap(route -> route.nodes().stream())
                .filter(node -> node.study() == null).map(GuideRoute.Node::key)
                .collect(java.util.stream.Collectors.toSet());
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
        text.add(link.stack.getHoverName());
        if (link.choices > 1) text.add(Component.translatable("journal.pyrion.choices", link.choices));
        if (!link.pages.isEmpty()) text.add(Component.translatable("journal.pyrion.follow"));
        if (link.article != null) text.add(Component.translatable("journal.pyrion.lookup",
                link.article.startsWith("material/") ? link.stack.getHoverName()
                        : Component.translatable("guide.pyrion.node." + link.article)));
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
            case "tough_thread" -> "material/thread";
            case "chime_sand" -> "material/sand";
            case "glow_amber" -> "grotto";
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
        if (!pages.isEmpty() && !"material/glue".equals(article) && !"frame".equals(article)) article = null;
        if (article != null && !articles.contains(article)) article = null;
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

    int height() { return 99 + lines.size() * 18; }

    void draw(GuiGraphics g, Page recipe, int left, int top, int right) {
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
        g.drawString(font, font.substrByWidth(station.getHoverName(), end - left - 21).getString(), left + 18, top + 4, GREEN, false);
        if (!suffix.isEmpty()) JournalButton.label(g, font, Component.literal(suffix), end, top + 4, suffixWidth + 2, RUST);
        boolean equipment = recipe.layout() == Layout.EQUIP;
        boolean grid = equipment || recipe.layout() == Layout.GRID || recipe.layout() == Layout.MIX;
        int width = grid ? 57 + (equipment ? 24 : 0) : 19 * slots.size();
        boolean compact = right - left < width + 36;
        int start = Math.max(left + 1, (left + right - width - 48) / 2);
        int middle = top + 47;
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
        if (!compact) {
            g.fill(start + width, middle - 1, output - 9, middle + 1, RUST);
            for (int i = 0; i < 5; i++) g.fill(output - 13 + i, middle - 5 + i, output - 11 + i, middle + 5 - i, RUST);
            drawSlot(g, recipe.result(), output, middle - 8, true);
            links.add(new Link(output, middle - 8, 16, 16, recipe.result(), null, List.of(), 1));
        }
        int y = top + 81;
        g.hLine(left, right - 6, y, 0x88774827);
        var have = Component.translatable("journal.pyrion.counts");
        int room = right - left - 7;
        int countWidth = Math.min(room / 2, font.width(have) + 2);
        JournalButton.label(g, font, Component.translatable("journal.pyrion.batch"), left, y + 5, room - countWidth, GREEN);
        JournalButton.label(g, font, have, left + room - countWidth, y + 5, countWidth, GREEN);
        y += 17;
        for (var line : lines) {
            item(line.display, left, y, right - left - 5, 17, line.choices);
            var link = links.getLast();
            String count = line.available + " / " + line.needed;
            int x = right - 7 - font.width(count);
            if (line.available >= line.needed) g.fill(left, y, right - 5, y + 17, 0x16507449);
            g.renderItem(line.display, left, y);
            String mark = link.active() ? " ›" : "";
            var name = font.substrByWidth(line.display.getHoverName(), x - left - 21 - font.width(mark));
            g.drawString(font, name.getString() + mark, left + 18, y + 4, link.active() ? GREEN : INK, false);
            g.drawString(font, count, x, y + 4, line.available >= line.needed ? GREEN : RUST, false);
            y += 18;
        }
    }

    private void drawSlot(GuiGraphics g, ItemStack stack, int x, int y, boolean accent) {
        g.fill(x - 1, y - 1, x + 17, y + 17, accent ? 0x55577146 : 0x28734522);
        g.renderOutline(x - 1, y - 1, 18, 18, accent ? GREEN : 0x95734c29);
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
        return Math.min(21, (right - left - 6) / 8);
    }

    int workshopHeight(int left, int right) {
        return 3 * workshopCell(left, right) + 6;
    }

    /** Looking down from the operator's side. The kiln outlet is front right, the furnace inlet rear left. */
    void workshop(GuiGraphics g, int left, int top, int right) {
        int cell = workshopCell(left, right);
        int x = (left + right - 8 * cell) / 2;
        machine(g, x, top, cell, 3, 2, 0xff8b4f32, Pyrion.CORE.get().asItem(), "kiln");
        machine(g, x + 3 * cell, top + cell, cell, 1, 1, 0xff35635a, Pyrion.TANK.get().asItem(), "tank");
        machine(g, x + 4 * cell, top + cell, cell, 3, 2, 0xff514655, Pyrion.STEEL_FURNACE.get().asItem(), "steel");
        machine(g, x + 7 * cell, top + 2 * cell, cell, 1, 1, 0xff845b2c, Pyrion.CRANK.get().asItem(), null);
        for (int i : new int[]{3, 4, 7}) {
            int joint = x + i * cell;
            int y = top + (i == 7 ? 2 : 1) * cell + cell / 2;
            g.fill(joint - 3, y - 2, joint + 2, y + 2, i == 7 ? 0xffffd384 : 0xffb0e6c6);
        }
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
