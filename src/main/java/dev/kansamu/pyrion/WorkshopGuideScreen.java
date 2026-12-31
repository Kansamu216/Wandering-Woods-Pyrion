package dev.kansamu.pyrion;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.kansamu.pyrion.GuideRoute.Node;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import dev.kansamu.pyrion.JournalChapters.Entry;
import dev.kansamu.pyrion.JournalNavigation.Bookmark;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.glfw.GLFW;

final class WorkshopGuideScreen extends Screen {
    private boolean hasNotes;
    private static final int INK = JournalStyle.INK, MINT = 0xffa9e6bb, RUSSET = JournalStyle.EMPH;

    // Store identifiers and offsets, never recipe objects or references to a previous world.
    private static final String[] CHAPTERS = {"basics", "exploration", "alchemy", "mechanics"};
    private static final ResourceLocation SKETCHES = Pyrion.id("textures/gui/journal_sketches.png");
    private static final List<String> DRAWINGS = List.of("tank", "gate", "ore", "study", "jade", "trail_home", "steel", "totem", "frame", "material/glue", "kiln", "ingot");
    private final JournalChapters chapters;
    private final JournalNavigation history = new JournalNavigation();
    private final JournalOpening openingGuide;
    private int chapter, cursor;
    private Button back, leadLink, contents;
    private JournalFront front;
    private long coverStart=-5000;
    private boolean unveiling;
    private JournalExplorer explorer;
    private int ponderTicks;
    private boolean ponderReady;
    private static final int HOLD_TICKS = 10;
    private final JournalIndex index;
    private boolean atFront, fromFront;
    private Entry lead;
    private final Set<String> seen = new HashSet<>();
    private final Entry[] newPages = new Entry[CHAPTERS.length];
    private int center;
    private record Session(Bookmark place, List<Bookmark> trail, JournalOpening progress, Set<String> seen,
                           boolean atFront, boolean fromFront, String query, List<JournalIndex.Lead> leads) {}
    private static final WeakHashMap<ClientPacketListener, Session> SESSIONS = new WeakHashMap<>();

    private final List<GuideRoute> routes;
    private final JournalArt art = new JournalArt();
    private final Set<String> learned = new HashSet<>();
    private final WorkshopGuide.Progress achievements;
    private final List<Note> entries = new ArrayList<>();
    private List<FormattedCharSequence> paragraph = List.of();
    private List<JournalRecipes.Page> pages = List.of();
    private JournalRecipes catalog;
    private JournalSheet sheet;
    private SailAssembly diagram;
    private Path notes;
    private int tab, selected, panX, panY, gap, rowHeight, columns, rows, scroll, recipeScroll, recipe;
    private int bookX, bookY, bookWidth, bookHeight, left, top, divider, bottom, right, mapTop, page, pageEnd;
    private boolean dragging, reading;
    private double pressX, pressY;
    private Button mark, ponder, reference, previous, next;
    private String referenceKey;
    private Item ingredient;

    private record Note(Component label, ItemStack icon, List<FormattedCharSequence> lines, int color, ResearchSketch sketch) {
    }

    WorkshopGuideScreen(WorkshopGuide.Progress achievements) {
        super(Component.translatable("journal.pyrion.title"));
        this.achievements = achievements;
        routes = GuideRoute.book(achievements);
        chapters = new JournalChapters(routes);
        openingGuide = JournalOpening.from(achievements);
        index = new JournalIndex(achievements, chapters);
    }

    private GuideRoute section() { return routes.get(tab); }
    private List<Node> nodes() { return section().nodes(); }
    private Node current() { return nodes().get(selected); }
    private boolean opening() { return section().opening(); }
    private boolean notebook() { return section().notebook(); }

    @Override protected void init() {
        hasNotes = art.loadNotes(minecraft);
        boolean first = catalog == null;
        Session resume = first ? SESSIONS.get(minecraft.getConnection()) : session();
        if (resume != null) seen.addAll(resume.seen());
        for (int i = 0; i < CHAPTERS.length; i++) {
            newPages[i] = chapters.entries(i).stream().filter(entry -> !seen.contains(chapters.id(entry)))
                    .findFirst().orElse(null);
        }
        if (first) {
            catalog = new JournalRecipes(minecraft.level, achievements);
            sheet = new JournalSheet(font, catalog, routes);
            index.includeRecipes(catalog, openingGuide);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(PyrionSounds.GUIDE_READ.get(), 1));
            notes = minecraft.gameDirectory.toPath().resolve("config/pyrion-guide-" + minecraft.player.getUUID() + ".txt");
            try {
                if (Files.isRegularFile(notes)) learned.addAll(Files.readAllLines(notes));
            } catch (IOException error) {
                com.mojang.logging.LogUtils.getLogger().warn("Could not read guide notes", error);
            }
        }
        // Size the cover, bookmarks and paper together in scaled GUI pixels.
        int ribbon = Mth.clamp(width / 12, 28, 38);
        bookHeight = Math.min(272, height * 9 / 10);
        bookWidth = Math.min(Math.min(448, bookHeight * 7 / 4), Math.max(244, width * 9 / 10 - ribbon));
        bookX = (width + ribbon - bookWidth) / 2;
        center = bookX + bookWidth / 2;
        bookY = (height - bookHeight) / 2;
        left = bookX + 19;
        divider = center - 7;
        right = bookX + bookWidth - 16;
        page = center + 7;
        top = bookY + 28;
        bottom = bookY + bookHeight - 14;
        pageEnd = bottom - 20;
        mapTop = bookY + 29;
        int stride = Math.min(46, (bookHeight - 12) / CHAPTERS.length);
        int tabTop = bookY + (bookHeight - stride * CHAPTERS.length) / 2;
        for (int i = 0; i < CHAPTERS.length; i++) {
            int index = i;
            var button = new PaperButton(bookX - ribbon, tabTop + stride * i, ribbon + 2, i,
                    chapterTitle(i), b -> { turn(index); sound(false); });
            button.setHeight(stride - 4);
            addRenderableWidget(button);
        }
        addRenderableWidget(new PaperButton(bookX + bookWidth - 30, bookY + 4, 18, -1,
                Component.translatable("gui.close"), b -> onClose()));
        back = addRenderableWidget(new PaperButton(bookX + 20, bookY + 4, Math.min(110, bookWidth / 3), -2,
                Component.empty(), b -> goBack()));
        leadLink = addRenderableWidget(new PaperButton(center - 50, mapBottom(), 100, -3,
                Component.empty(), b -> openArticle(chapters.id(lead))));
        mark = addRenderableWidget(new JournalControl(left, pageEnd + 2, 50, Component.empty(), b -> toggleMark()));
        ponder = addRenderableWidget(new JournalControl(left, pageEnd + 2, 50,
                Component.translatable("guide.pyrion.ponder"), b -> WorkshopPonder.open(this, current())));
        reference = addRenderableWidget(new JournalControl(left, pageEnd + 2, 50,
                Component.empty(), b -> openArticle(referenceKey)));
        previous = addRenderableWidget(JournalControl.page(page, pageEnd + 2, false, false, b -> flip(-1)));
        next = addRenderableWidget(JournalControl.page(right - 17, pageEnd + 2, true, false, b -> flip(1)));

        leafBack=addRenderableWidget(JournalControl.page(0,0,false,false,b->advance(false,-1)));
        leafNext=addRenderableWidget(JournalControl.page(0,0,true,false,b->advance(false,1)));
        stockBack=addRenderableWidget(JournalControl.page(0,0,false,false,b->advance(true,-1)));
        stockNext=addRenderableWidget(JournalControl.page(0,0,true,false,b->advance(true,1)));
        contents = addRenderableWidget(new PaperButton(right - 69, bookY + 4, 53, -2,
                JournalFront.label("index"), b -> { showFront(); sound(true); }));
        front = new JournalFront(font, chapters, index, this::fromIndex, left, divider, page, right, top, bottom, hasNotes);
        for (var widget : front.controls) addRenderableWidget(widget);
        explorer = new JournalExplorer(font, chapters, i -> { cursor = i; focusEntry(); }, this::select,
                left, divider, page, right, top, bottom);
        for (var widget : explorer.controls) addRenderableWidget(widget);
        history.clear();
        atFront = fromFront = false;
        if (first && !achievements.page().isEmpty()) {
            Entry article = chapters.article(achievements.page());
            if (article == null) article = chapters.article("study");
            turn(article == null ? JournalChapters.BASICS : chapters.chapter(article));
            if (article != null) openArticle(chapters.id(article));
        } else if (resume == null || first && (!resume.progress().sameRoute(openingGuide)
                || !resume.leads().equals(index.leads()))) {
            showFront();
            if (first && resume == null && hasNotes && JournalMotion.enabled()) coverStart=JournalMotion.now();
        } else {
            front.query.setValue(resume.query());
            if (resume.atFront()) showFront();
            else {
                fromFront = resume.fromFront();
                history.restore(resume.trail());
                restore(resume.place());
            }
        }
    }

    private Session session() {
        return new Session(bookmark(), history.trail(), openingGuide, Set.copyOf(seen),
                atFront, fromFront, front.query.getValue(), index.leads());
    }

    @Override public void removed() {
        if (minecraft.getConnection() != null) {
            SESSIONS.put(minecraft.getConnection(), session());
        }
        super.removed();
    }

    private Bookmark bookmark() {
        return new Bookmark(section().title(), current().key(), ingredient, recipe, scroll, recipeScroll, panX, panY, reading, chapter);
    }

    private static Component chapterTitle(int index) {
        return Component.translatable("journal.pyrion.bookmark." + CHAPTERS[index]);
    }

    private Node find(String section, String key) {
        for (var route : routes) {
            if (!route.title().equals(section)) continue;
            for (var node : route.nodes()) if (node.key().equals(key)) return node;
        }
        return null;
    }

    private boolean locate(String section, String key) {
        for (int i = 0; i < routes.size(); i++) {
            var route = routes.get(i);
            if (!route.title().equals(section)) continue;
            for (int j = 0; j < route.nodes().size(); j++) {
                if (!route.nodes().get(j).key().equals(key)) continue;
                tab = i;
                selected = j;
                return true;
            }
        }
        return false;
    }

    private void restore(Bookmark point) {
        if (!locate(point.section(), point.key())) {
            turn(point.chapter());
            return;
        }
        chapter = point.chapter();
        ingredient = point.ingredient();
        recipe = point.recipe();
        reading = point.reading();
        cursor = 0;
        for (int i = 0; i < atlas().size(); i++) {
            var entry = atlas().get(i);
            if (entry.route() == tab && entry.index() == selected) cursor = i;
        }
        panX = point.panX();
        panY = point.panY();
        layout();
        prepare();
        scroll = Math.min(point.scroll(), maxScroll());
        recipeScroll = Math.min(point.recipeScroll(), maxRecipeScroll());
        refreshLeaves();
    }

    private void showFront() {
        atFront = true;
        fromFront = reading = dragging = false;
        history.clear();
        ingredient = null;
        pages = List.of();
        sheet.clearLinks();
        setFocused(null);
        contents.visible = back.visible = leadLink.visible = reference.visible = mark.visible = false;
        ponder.visible = previous.visible = next.visible = false;
        refreshLeaves();
        explorer.hide();
        front.show(true);
    }

    private void hideFront() {
        if (atFront) setFocused(null);
        atFront = false;
        contents.visible = true;
        front.show(false);
    }

    private void fromIndex(String key) {
        Entry entry = chapters.article(key);
        if (entry == null) return;
        turn(chapters.chapter(entry));
        fromFront = true;
        openArticle(key);
    }

    private void openArticle(String key) {
        var entry = chapters.article(key);
        if (entry == null) return;
        var place = bookmark();
        chapter = chapters.chapter(entry);
        tab = entry.route();
        selected = entry.index();
        visit(place, null);
    }

    private void visit(Bookmark from, Item source) {
        reading = true;
        // Recipe drill-downs stay in the article. Only explicit article links change subjects.
        ingredient = source;
        recipe = source == null && opening() ? openingGuide.recipe(current().key()) : 0;
        var earlier = history.visit(from, bookmark());
        if (earlier != null) restore(earlier);
        else prepare();
        sound(earlier != null);
    }

    private boolean goBack() {
        if (!reading) return false;
        var parent = history.back();
        if (fromFront && (parent == null || !parent.reading())) showFront();
        else if (parent != null) restore(parent);
        else turn(chapter);
        sound(true);
        return true;
    }

    @Override
    public void onClose() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(AudioBank.get("book.close"), 1));
        super.onClose();
    }

    private void sound(boolean reverse) {
        art.turn(reverse);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(reverse ? AudioBank.get("book.back") : PyrionSounds.GUIDE_PAGE.get(), 1));
    }

    private void turn(int destination) {
        hideFront();
        fromFront = false;
        chapter = destination;
        cursor = tab = selected = panX = panY = recipe = 0;
        reading = false;
        ingredient = null;
        history.clear();
        layout();
        cursor = suggestedEntry();
        if (!atlas().isEmpty()) {
            Entry target = atlas().get(cursor);
            move(center - x(target), (mapTop + mapBottom()) / 2 - 5 - y(target));
        }
        focusEntry();
        prepare();
    }

    private boolean exploring() {
        return !atFront && !reading && chapter == JournalChapters.EXPLORATION && !atlas().isEmpty();
    }

    private List<Entry> atlas() { return chapters.entries(chapter); }

    private Node entryNode(int index) {
        return chapters.node(atlas().get(index));
    }

    private void focusEntry() {
        if (atlas().isEmpty()) return;
        Entry entry = atlas().get(cursor);
        tab = entry.route();
        selected = entry.index();
    }

    private void select(int index) {
        if (atlas().isEmpty()) {
            if (lead != null) openArticle(chapters.id(lead));
        } else {
            cursor = index;
            focusEntry();
            visit(bookmark(), null);
        }
    }

    private void follow(ItemStack stack) {
        if (ingredient != stack.getItem()) visit(bookmark(), stack.getItem());
    }

    private void flip(int delta) {
        int target = recipe + delta;
        if (!reading || delta == 0 || target < 0 || target >= pages.size()) return;
        recipe = target;
        recipeScroll = 0;
        showRecipe();
        refreshLeaves();
        sound(delta < 0);
    }

    private boolean recipeTabs() {
        return reading && pages.size() > 1 && pages.size() * 19 <= right - page - 4;
    }

    private Component option(int i) {
        return pages.get(i).station().getHoverName();
    }

    private int tabStep(){
        int widest=0;
        Set<String> labels=new HashSet<>();
        for(int i=0;i<pages.size();i++){
            var name=option(i);
            if(!labels.add(name.getString()))return 19;
            widest=Math.max(widest,font.width(name));
        }
        return Math.max(27,widest+9)*pages.size()<=right-page-4?Math.max(27,widest+9):19;
    }
    private int firstTab(int step) { return (page + right - pages.size() * step) / 2; }

    private int recipeAt(double x, double y) {
        if (!recipeTabs() || y < pageEnd + 1 || y >= pageEnd + 20) return -1;
        int step = tabStep();
        int index = (int) Math.floor((x - firstTab(step)) / step);
        return index >= 0 && index < pages.size() ? index : -1;
    }

    private void drawRecipeTabs(GuiGraphics g) {
        int y = pageEnd + 2, step = tabStep();
        for (int i = 0; i < pages.size(); i++) {
            int x = firstTab(step) + i * step;
            boolean on=i==recipe;
            if(on)JournalStyle.cut(g,x+1,y,step-2,17,2,JournalStyle.SEL);
            centered(g,step==19?Component.literal(Integer.toString(i+1)):option(i),x+1,y+4,step-2,on?JournalStyle.SELINK:JournalStyle.ACC);
        }
    }

    private void showRecipe() {
        previous.visible = reading && !recipeTabs() && recipe > 0;
        next.visible = reading && !recipeTabs() && recipe + 1 < pages.size();
        sheet.clearLinks();
        if (!pages.isEmpty()) sheet.prepare(pages.get(recipe), minecraft.player.getInventory());
    }

    @Override public void tick() {
        if (ponder.visible) handlePonder(JournalPonder.held());
        if (reading && !pages.isEmpty() && minecraft.player.tickCount % 10 == 0) {
            sheet.prepare(pages.get(recipe), minecraft.player.getInventory());
        }
    }

    // A held movement key on entering the page must not open a scene, nor reopen it on return.
    void handlePonder(boolean held) {
        if (!ponder.visible || !held) {
            ponderTicks = 0;
            ponderReady = ponder.visible;
        } else if (ponderReady && ++ponderTicks >= HOLD_TICKS) {
            ponderReady = false;
            ponderTicks = 0;
            WorkshopPonder.open(this, current());
        }
    }

    private Component linkLabel(Entry entry) {
        var label = chapters.node(entry).label();
        if (chapters.chapter(entry) == chapter) return label.copy().append(" ›");
        return Component.translatable("journal.pyrion.cross", chapterTitle(chapters.chapter(entry)), label);
    }

    private void prepareLead() {
        lead = chapters.article(openingGuide.lead(chapter, chapters));
        leadLink.visible = !reading && !exploring() && lead != null;
        if (!leadLink.visible) return;
        var label = linkLabel(lead);
        int width = Math.min(bookWidth - 44, font.width(label) + 20);
        leadLink.setMessage(label);
        leadLink.setWidth(width);
        leadLink.setX(center - width / 2);
        leadLink.setY(atlas().isEmpty() ? (mapTop + mapBottom()) / 2 + 4 : mapBottom() + 9);
    }

    private void prepare() {
        dragging = false;
        scroll = recipeScroll = 0;
        sheet.clearLinks();
        back.visible = reading;
        contents.visible = !(reading && fromFront && (history.peek() == null || !history.peek().reading()));
        // The star belongs to the chapter. Viewing the chapter or following a link to it clears it.
        if (newPages[chapter] != null) {
            for (var entry : atlas()) seen.add(chapters.id(entry));
            newPages[chapter] = null;
        }
        prepareLead();
        ponderTicks = 0;
        ponderReady = false;
        if (exploring()) explorer.show(cursor);
        else explorer.hide();
        if (reading) {
            var parent = history.peek();
            Component label = chapterTitle(parent == null ? chapter : parent.chapter());
            if (parent != null && parent.reading()) {
                Node article = find(parent.section(), parent.key());
                if (parent.ingredient() != null) label = parent.ingredient().getDescription();
                else if (article != null) label = article.label();
            }
            if (fromFront && (parent == null || !parent.reading())) label = JournalFront.label("index");
            back.setMessage(Component.translatable("journal.pyrion.back_to", label));
        }
        mark.visible = ponder.visible = reference.visible = previous.visible = next.visible = false;
        if (!reading) {refreshLeaves();return;}
        pages = oreHint() || jadeHint()
                ? List.of() : ingredient != null ? catalog.making(new ItemStack(ingredient))
                : opening() ? catalog.opening(current().key()) : catalog.pagesFor(current());
        recipe = Mth.clamp(recipe, 0, Math.max(0, pages.size() - 1));
        showRecipe();
        diagram = switch (current().key()) {
            case "horizontal" -> SailAssembly.example(Direction.SOUTH);
            case "tower" -> SailAssembly.example(Direction.UP);
            default -> null;
        };
        entries.clear();
        paragraph = List.of();
        if (notebook()) {
            if (current().material()) readMaterial();
            else if (current().essence() != null) readSample(current().essence());
            else readNotes(current().study());
        } else {
            var body = opening() || oreHint() ? openingText() : current().body();
            if (!opening() && current().key().equals("lossa")) {
                var entries = achievements.discoveries();
                var seals = Component.translatable("pyrion.seal.journal", LossaSeals.count(entries));
                for (var site : LossaTrials.SITES) {
                    seals.append("\n").append(entries.contains(LossaSeals.mark(site)) ? "◆ " : "◇ ")
                            .append(LossaSeals.relic(site).getDescription());
                }
                body = seals.append("\n\n").append(body).append("\n\n").append(Component.translatable("pyrion.seal.route"));
            }
            if (!opening() && current().key().equals("ore") && !oreHint() && Pyrion.withCreate()) {
                body = body.copy().append("\n\n").append(Component.translatable("journal.pyrion.ore.washing"));
            }
            paragraph = wrap(font,body, divider - left - 8);
        }
        referenceKey = ingredient == null ? relatedPage() : null;
        Entry target = chapters.article(referenceKey);
        if (target != null) {
            reference.visible = true;
            reference.setMessage(linkLabel(target));
        }
        mark.visible = ingredient == null && !opening() && !notebook();
        if (mark.visible) updateMark();
        ponder.visible = ingredient == null && !oreHint() && Pyrion.withCreate() && WorkshopPonder.supports(current());
        if (ponder.visible) {
            ponder.setMessage(JournalPonder.hint());
            ponder.setTooltip(net.minecraft.client.gui.components.Tooltip.create(JournalPonder.hint()));
        }
        var actions = List.of(reference, mark, ponder).stream().filter(b -> b.visible).toList();
        int remaining = divider - left;
        int x = left;
        for (int i = 0; i < actions.size(); i++) {
            var button = actions.get(i);
            int slots = actions.size() - i;
            int width = remaining / slots;
            if (button == reference) width = Mth.clamp(font.width(button.getMessage()) + 8, width, remaining - 26 * (slots - 1));
            if(slots==1 && actions.size()==1)width=Math.min(width,Math.max(64,font.width(button.getMessage())+19));
            button.setX(x);
            button.setWidth(width - 3);
            x += width;
            remaining -= width;
        }
        makeLeaves(actions);
    }

    private boolean oreHint() {
        return current().key().equals("ore") && !GuideRoute.knowsSmelting(achievements);
    }

    private boolean jadeHint() {
        return opening() && current().key().equals("jade") && !openingGuide.complete("jade");
    }

    private Component openingText() {
        if (oreHint()) return Component.translatable("journal.pyrion.start.ore_hint");
        String key = current().key();
        if (jadeHint()) key = "jade_hint";
        if (key.equals("material/glue") && !openingGuide.crystal() && !openingGuide.complete(key)) key = "glue_wait";
        if (key.equals("study") && achievements.discoveries().contains("glue")) key = "studied";
        if (key.equals("steel") && GuideRoute.hasSteel(achievements)) key = "finished";
        return Component.translatable("journal.pyrion.start." + key,
                Kiln.BATCH, SteelFurnace.FLUID_COST, Apothecary.BREW_TIME / 20);
    }

    private String relatedPage() {
        if (opening() || current().key().equals("material/thread")) return openingGuide.next(current().key());
        if (section().title().equals("forest")) {
            String destination = switch (current().key()) {
                case "gate", "walk" -> "trail_home";
                case "trail_home" -> "trail_beyond";
                case "trail_beyond" -> "trail_lossa";
                case "trail_lossa" -> chapters.article("lossa") != null ? "lossa" : FieldStudy.TIDE.article();
                case "trail_sova" -> FieldStudy.RIME.article();
                case "trail_elan" -> FieldStudy.DRIFT.article();
                case "trail_canyon" -> FieldStudy.CINDER.article();
                case "trail_trees" -> "gather";
                case "trail_stone" -> "undergrove";
                case "trail_ruins" -> "cache";
                default -> null;
            };
            if (destination != null && chapters.article(destination) != null) return destination;
            if (current().key().startsWith("trail_")) return "trail_beyond";
        }
        if (section().title().equals("index")) {
            return switch (current().key()) {
                case "ore" -> "kiln";
                case "stock", "steel", "gear" -> openingGuide.next(current().key());
                case "assembly" -> "enricher";
                case "enricher" -> "horizontal";
                case "horizontal" -> "tower";
                default -> null;
            };
        }
        if (current().study() == FieldStudy.WOOD || current().study() == FieldStudy.STEEL) {
            return openingGuide.steel() ? openingGuide.next("ingot") : openingGuide.focus();
        }
        if (current().study() != null) return current().study().nextArticle(achievements.journal());
        if (section().title().equals("forging") || section().title().equals("trials")) {
            return switch (current().key()) {
                case "stag" -> "bearing";
                case "lossa" -> {
                    for (var seal : List.of("seal_guard", "seal_eel", "seal_duet"))
                        if (!achievements.discoveries().contains(seal)) yield seal;
                    yield FieldStudy.TIDE.article();
                }
                case "seal_guard", "seal_eel", "seal_duet" -> "lossa";
                case "bearing" -> "assembly";
                case "golem" -> "armor";
                case "armor", "tools", "recoil", "hunt" -> "outfitting";
                case "outfitting" -> "refill";
                case "refill" -> "flask";
                case "bench" -> "parts";
                case "parts" -> "drive";
                case "drive" -> "tools";
                default -> null;
            };
        }
        var known = achievements.discoveries();
        var essence = current().essence();
        if (current().material()) {
            if (!known.contains(WorkshopKnowledge.required(current().icon().asItem()))) return null;
            return known.contains("light") ? "kettle" : "sample/light";
        }
        if (essence == null) return null;
        if (essence.first != null) {
            if (!known.contains(essence.first.key())) return "sample/" + essence.first.key();
            if (!known.contains(essence.second.key())) return "sample/" + essence.second.key();
        }
        if (!known.contains(essence.key())) return null;
        return switch (essence) {
            case LIGHT -> known.contains("echo") ? "sample/guide" : "sample/echo";
            case ECHO -> known.contains("light") ? "sample/guide" : "sample/light";
            default -> "kettle";
        };
    }

    private void readNotes(FieldStudy study) {
        entries.clear();
        int evidence = study.evidence(achievements.journal());
        for (int stage = 0; stage < 3; stage++) {
            boolean known = (evidence & (1 << stage)) != 0;
            // A found item can precede the field visit. Only write down what this player has seen.
            if (!known && (evidence >> stage) != 0) continue;
            String title = study.tabletop() ? "journal.pyrion." + study.key + ".stage" : "journal.pyrion.stage";
            var caption = Component.translatable(known ? title + stage : "journal.pyrion.hint_label");
            var body = Component.translatable("journal.pyrion." + study.key + (known ? ".entry" : ".hint") + stage);
            var icon = known ? study.illustration(stage) : new ItemStack(Items.FEATHER);
            var sketch = known ? ResearchSketch.forEntry(minecraft.level, study, stage, divider - left - 9) : null;
            entries.add(new Note(caption, icon, wrap(font,body, divider - left - 9), known ? JournalStyle.ACC : RUSSET, sketch));
            if (!known) break;
        }
        if (study.tabletop() && evidence == (FieldStudy.OBSERVATION | FieldStudy.APPLICATION)) {
            entries.add(new Note(Component.translatable("journal.pyrion.hint_label"), new ItemStack(Items.FEATHER),
                    wrap(font,Component.translatable("journal.pyrion." + study.key + ".hint1"), divider - left - 9), RUSSET, null));
        }
        if (study == FieldStudy.APPARITION) deskNote("note", new ItemStack(Pyrion.RESEARCH_NOTE.get()));
    }

    private void deskNote(String key, ItemStack icon) {
        var body = Component.translatable("journal.pyrion.desk." + key);
        entries.add(new Note(icon.getHoverName(), icon, wrap(font,body, divider - left - 9), INK, null));
    }

    private void instruction(ItemStack icon, String key, List<ItemStack> row, Object... args) {
        int width = divider - left - 9;
        var lines = wrap(font,Component.translatable("journal.pyrion.desk." + key, args), width);
        entries.add(new Note(icon.getHoverName(), icon, lines, JournalStyle.EMPH, ResearchSketch.row(width, row)));
    }

    private void brewNote(ItemStack source, ItemStack receiver, Alchemy.Tool tool) {
        var ingredients = new ArrayList<ItemStack>();
        if (tool != null) ingredients.add(new ItemStack(tool.item.get()));
        ingredients.add(new ItemStack(Items.WATER_BUCKET));
        ingredients.add(new ItemStack(Pyrion.CRYSTAL.get()));
        ingredients.add(source);
        ingredients.add(receiver);
        var pot = new ItemStack(Pyrion.BREW_POT.get());
        if (tool != null) {
            instruction(pot, "extract", ingredients, tool.item.get().getDescription(), source.getHoverName());
        } else {
            instruction(pot, "batch", ingredients, source.getHoverName(), receiver.getHoverName());
        }
    }

    private void readMaterial() {
        entries.clear();
        var result = current().icon().asItem();
        var key = WorkshopMaterials.key(result);
        boolean learned = achievements.discoveries().contains(WorkshopKnowledge.required(result));
        if (learned) {
            var batch = WorkshopMaterials.batches().stream().filter(b -> b.product() == result).findFirst().orElseThrow();
            brewNote(new ItemStack(batch.source()), new ItemStack(batch.receiver()), null);
            var text = Component.translatable("journal.pyrion.desk.collect", WorkshopMaterials.yieldCount(result),
                    result.getDescription(), Apothecary.BUCKET_WATER / Apothecary.WATER);
            entries.add(new Note(result.getDescription(), new ItemStack(result), wrap(font,text, divider - left - 9), INK, null));
        }
        var specimen = switch (key) {
            case "glue" -> new ItemStack(WorkshopTrees.JADEVEIN.log.get());
            case "thread" -> new ItemStack(WorkshopTrees.REDHEART.log.get());
            default -> new ItemStack(Pyrion.RING_BLOOM.get());
        };
        instruction(new ItemStack(Pyrion.RESEARCH_TABLE.get()), key,
                List.of(specimen));
        if (!learned) deskNote("quill", new ItemStack(Pyrion.JOURNAL.get()));
        else if (chapters.article("kettle") != null) deskNote("mechanize", new ItemStack(Pyrion.MECHANICAL_POT.get()));
    }

    private void readSample(Alchemy.Essence property) {
        entries.clear();
        var known = achievements.discoveries();
        boolean recorded = known.contains(property.key());
        var vial = new ItemStack(property.vial.get());
        if (recorded) {
            if (property.first != null) {
                brewNote(new ItemStack(property.first.vial.get()), new ItemStack(property.second.vial.get()), null);
            } else {
                var source = Alchemy.recipes().sources.stream().filter(s -> s.essence() == property)
                        .min(java.util.Comparator.comparing(s -> !known.contains(s.key()))).orElseThrow();
                brewNote(new ItemStack(source.item()), new ItemStack(Pyrion.VIAL.get()), property.tool);
            }
        }
        var label = recorded ? vial.getHoverName() : Component.translatable("journal.pyrion.hint_label");
        var text = Component.translatable((recorded ? "pyrion.essence." : "journal.pyrion.clue.") + property.key());
        entries.add(new Note(label, recorded ? vial : new ItemStack(Items.FEATHER),
                wrap(font,text, divider - left - 9), recorded ? JournalStyle.ACC : RUSSET, null));
        if (property.first != null) {
            if (!recorded) {
                var first = new ItemStack(property.first.vial.get());
                var second = new ItemStack(property.second.vial.get());
                if (property != Alchemy.Essence.GUIDE) {
                    instruction(new ItemStack(Pyrion.BREW_POT.get()), "pair", List.of(first, second));
                } else if (known.contains("pending/guide")) {
                    deskNote("wait", new ItemStack(Pyrion.RESEARCH_NOTE.get()));
                } else {
                    instruction(new ItemStack(Pyrion.RESEARCH_TABLE.get()), "guide",
                            List.of(new ItemStack(Pyrion.CRUCIBLE.get()), first, second));
                }
                return;
            }
            var pair = Component.translatable("journal.pyrion.pair",
                    property.first.vial.get().getDescription(), property.second.vial.get().getDescription());
            pair.append("\n").append(Component.translatable("pyrion.essence.use." + property.key()));
            entries.add(new Note(Component.translatable("journal.pyrion.blend"), new ItemStack(Pyrion.BREW_POT.get()),
                    wrap(font,pair, divider - left - 9), INK, null));
            return;
        }
        var tool = new ItemStack(property.tool.item.get());
        if (!recorded) {
            var example = Alchemy.recipes().sources.stream().filter(s -> s.essence() == property).findFirst().orElseThrow();
            var sample = new ItemStack(example.item());
            instruction(new ItemStack(Pyrion.RESEARCH_TABLE.get()), "study", List.of(tool, sample),
                    tool.getHoverName(), sample.getHoverName());
            deskNote("quill", new ItemStack(Pyrion.JOURNAL.get()));
        }
        var materials = Component.empty();
        for (var source : Alchemy.recipes().sources) {
            if (source.essence() != property) continue;
            if (!materials.getSiblings().isEmpty()) materials.append("\n");
            if (known.contains(source.key())) materials.append("✓ ");
            materials.append(source.item().getDescription());
        }
        if (recorded || materials.getString().contains("\n")) {
            entries.add(new Note(tool.getHoverName(), tool, wrap(font,materials, divider - left - 9), INK, null));
        }
        if (!recorded) return;
        for (var receiver : WorkshopMaterials.CARRIERS) {
            var result = Alchemy.recipes().product(vial, new ItemStack(receiver), null);
            if (result == null) continue;
            entries.add(new Note(result.getDescription(), new ItemStack(result),
                    wrap(font,Component.translatable("journal.pyrion.dipped", receiver.getDescription()),
                            divider - left - 9), INK, null));
        }
    }

    private void updateMark() {
        mark.active = !achievements.earned(current().key());
        mark.setMessage(Component.translatable(!mark.active ? "guide.pyrion.earned" : learned.contains(current().key())
                ? "guide.pyrion.learned" : "guide.pyrion.mark"));
    }

    private boolean done(Node node) { return learned.contains(node.key()) || achievements.earned(node.key()); }

    private void toggleMark() {
        if (learned.add(current().key())) art.stamp();
        else learned.remove(current().key());
        updateMark();
        try {
            Files.createDirectories(notes.getParent());
            Files.write(notes, learned);
        } catch (IOException error) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not save guide notes", error);
            mark.setMessage(Component.translatable("guide.pyrion.save_error"));
        }
    }

    private int suggestedEntry() {
        if (chapter == JournalChapters.EXPLORATION && chapters.article("trail_home") != null)
            return atlas().indexOf(chapters.article("trail_home"));
        Entry target = chapters.article(openingGuide.lead(chapter, chapters));
        if (target != null && chapters.chapter(target) == chapter) return atlas().indexOf(target);
        return newPages[chapter] == null ? 0 : Math.max(0, atlas().indexOf(newPages[chapter]));
    }

    private boolean firstPair() { return chapter == JournalChapters.BASICS && atlas().size() == 2; }

    private boolean illustrated() {
        return firstPair() || atlas().size() == 1 && DRAWINGS.contains(entryNode(0).key());
    }

    private void layout() {
        columns = firstPair() ? 2 : atlas().stream().mapToInt(Entry::column).max().orElse(0) + 1;
        rows = firstPair() ? 1 : atlas().stream().mapToInt(Entry::row).max().orElse(0) + 1;
        // Center an integral number of columns at the ends of a long route.
        int room = bookWidth - 44;
        int visible = Math.min(columns, Math.max(1, room / (chapter == JournalChapters.BASICS ? 54 : 62)));
        gap = Math.min(room / visible, firstPair() ? 148 : 110);
        rowHeight = Mth.clamp((mapBottom() - mapTop) / rows, rows == 3 ? 49 : 53, 84);
        move(0, 0);
    }

    private int mapBottom() { return bookY + bookHeight - 39; }

    private int x(Entry n) {
        int column = firstPair() ? n.row() : n.column();
        return center + panX + (2 * column - columns + 1) * gap / 2;
    }

    private int y(Entry n) {
        if (illustrated()) return (mapTop + mapBottom()) / 2 + 20;
        return (mapTop + mapBottom()) / 2 - 5 + panY + (2 * n.row() - rows + 1) * rowHeight / 2;
    }

    private void move(int dx, int dy) {
        int limitX = Math.max(0, (gap * columns - bookWidth + 44) / 2);
        int limitY = Math.max(0, (rows * rowHeight - mapBottom() + mapTop) / 2);
        panX = Mth.clamp(panX + dx, -limitX, limitX);
        panY = Mth.clamp(panY + dy, -limitY, limitY);
    }

    private boolean inMap(double x, double y) {
        return !atFront && !reading && !exploring() && x >= bookX + 17 && x < bookX + bookWidth - 14 && y >= mapTop && y < mapBottom();
    }

    private int hovered(double mx, double my) {
        if (inMap(mx, my)) {
            for (int i = 0; i < atlas().size(); i++) {
                var n = atlas().get(i);
                if (illustrated() && Math.abs(mx - x(n)) <= 34 && my >= y(n) - 80 && my < y(n) + 31) return i;
                int halfWidth = my < y(n) + 17 ? 17 : Math.min(gap / 2, font.width(nodeLabel(i)) / 2 + 4);
                if (Math.abs(mx - x(n)) <= halfWidth && my >= y(n) - 16 && my < y(n) + 31) return i;
            }
        }
        return -1;
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float time) {
        if(!unveiling)super.renderBackground(g, mx, my, time);
        art.frame(minecraft.options.screenEffectScale().get().floatValue());
        g.pose().pushPose();
        g.pose().translate(0, 0, -300);
        binding(g);
        if (!reading && !atFront) drawAtlas(g, mx, my);
        g.pose().popPose();
        if (atFront) {
            centered(g, getTitle(), left, bookY + 12, right - left, JournalStyle.PALE);
            front.draw(g);
            if (hasNotes && front.freshPair()) {
                if(front.plateWidth()>56)art.panel(g,font,22,(page+right)/2,front.plateY(),front.plateWidth());
            }
        } else if (reading) drawSpread(g);
        RenderSystem.disableBlend();
    }

    private void binding(GuiGraphics g) {
        JournalStyle.page(g,bookX,bookY,bookWidth,bookHeight,exploring());
        if(atFront){
            g.fill(center+2,top-3,bookX+bookWidth-12,bottom+2,0x40fff6df);
            JournalPaper.binding(g,bookX+9,top-3,center,bookX+bookWidth-12,bottom+2);
        }
        if(reading) {
            int room=Math.max(44,Math.min(132,bookWidth-2*(20+back.getWidth())));
            centered(g,current().title(),center-room/2,bookY+12,room,JournalStyle.GOLD);
        }
    }

    private void drawAtlas(GuiGraphics g, int mx, int my) {
        centered(g, chapterTitle(chapter), bookX + 30, bookY + 12, bookWidth - 60, JournalStyle.PALE);
        if (exploring()) {
            explorer.draw(g, achievements.exit());
            return;
        }
        int hover = hovered(mx, my);
        g.enableScissor(bookX + 17, mapTop, bookX + bookWidth - 14, mapBottom());
        if (atlas().isEmpty()) {
            int y = (mapTop + mapBottom()) / 2;
            var hint = Component.translatable("journal.pyrion.blank." + CHAPTERS[chapter]);
            centered(g, hint, bookX + 25, y - 13, bookWidth - 50, INK);
        } else {
            for (int i = 0; i < atlas().size(); i++) {
                var entry = atlas().get(i);
                var essence = entryNode(i).essence();
                if (essence != null && essence.first != null) {
                    drawBlend(g, i, essence.first);
                    drawBlend(g, i, essence.second);
                }
                connect(g, entry.parent(), entry);
                connect(g, entry.secondParent(), entry);
            }
            for (int i = 0; i < atlas().size(); i++) drawNode(g, i, hover == i);
        }
        g.disableScissor();
        if (atlas().isEmpty()) return;
        if (lead != null || firstPair()) {
            String hint = lead == null ? "both" : openingGuide.hint(chapters.id(lead));
            centered(g, Component.translatable("journal.pyrion.lead." + hint),
                    bookX + 22, mapBottom(), bookWidth - 44, INK);
        }
        if (!leadLink.visible) {
            String help = columns * gap > bookWidth - 44 || rows * rowHeight > mapBottom() - mapTop ? "pan" : "help";
            centered(g, Component.translatable("journal.pyrion.start." + help),
                    bookX + 22, mapBottom() + 14, bookWidth - 44, RUSSET);
        }
    }

    private boolean openingCover(){
        return atFront&&JournalMotion.enabled()&&coverStart>=0&&JournalMotion.now()-coverStart<790;
    }
    private void reveal(GuiGraphics g, int mx, int my, float time) {
        float t=JournalMotion.curve((JournalMotion.now()-coverStart-315)/475f);
        int half=bookWidth/2, slide=Math.round((width/2f-center-half/2f)*(1-t));
        int flap=Math.round(half*(float)Math.cos(t*Math.PI));
        super.renderBackground(g,mx,my,time);
        if(flap<half){
            g.pose().pushPose();g.pose().translate(slide,0,0);
            int tabs=Math.round(40*JournalMotion.curve((t-.92f)/.08f));
            int leftEdge=center+Math.min(0,flap)-tabs;
            g.enableScissor(leftEdge+slide,bookY,bookX+bookWidth+slide,bookY+bookHeight);
            unveiling=true;
            try{super.render(g,-100,-100,time);}
            finally{unveiling=false;g.disableScissor();g.pose().popPose();}
        }
        if(flap>0)JournalCover.draw(g,font,getTitle(),center+slide,bookY,half,bookHeight,flap);
        else if(t<1){
            int edge=center+slide+flap;
            int span=Math.round(8*(float)Math.sin(t*Math.PI));
            if(span>0){
                g.pose().pushPose();g.pose().translate(0,0,420);
                g.fill(edge,bookY+4,edge+span,bookY+bookHeight-5,0xffebbc7c);
                g.fill(edge,bookY+4,edge+1,bookY+bookHeight-5,0xffaa6438);
                g.pose().popPose();
            }
        }
    }
    @Override public void render(GuiGraphics g, int mx, int my, float time) {
        if(openingCover()){reveal(g,mx,my,time);return;}
        super.render(g, mx, my, time);
        if (atFront) return;
        if (ponder.visible && ponderTicks > 0) {
            int x = ponder.getX() + 2, y = ponder.getY() + ponder.getHeight() - 3;
            g.fill(x, y, x + (ponder.getWidth() - 4) * ponderTicks / HOLD_TICKS, y + 2, 0xfffadc74);
        }
        int tabIndex = recipeAt(mx, my);
        if (tabIndex >= 0) {
            var p=pages.get(tabIndex);
            g.renderTooltip(font, p.station().getHoverName().copy().append("  ›  ").append(p.result().getHoverName()), mx, my);
            return;
        }
        int hover = hovered(mx, my);
        if (hover >= 0 && !illustrated()) {
            var node = entryNode(hover);
            var label = routes.get(atlas().get(hover).route()).opening()
                    ? Component.translatable("journal.pyrion.lead." + openingGuide.hint(node.key())) : node.title();
            if (node.essence() != null) label = label.copy().append(" · ").append(node.essence().vial.get().getDescription());
            g.renderTooltip(font, label, mx, my);
        }
        if (exploring() && !achievements.exit().isEmpty() && mx >= left && mx < divider
                && my >= bottom - (font.width(Component.translatable("journal.pyrion.exit","").getString().strip())+font.width(achievements.exit())+20>divider-left?29:17) && my < bottom) {
            var exit = Component.translatable("journal.pyrion.exit", achievements.exit());
            if (!achievements.structures()) exit.append("\n").append(Component.translatable("pyrion.gate.no_structures"));
            g.renderTooltip(font, font.split(exit, Math.min(240, width - 24)), mx, my);
        }
        var link = pageLink(mx, my);
        if (link == null) return;
        if (link.active()) {
            g.enableScissor(left, top + 7, right, pageEnd);
            g.renderOutline(link.x() - 1, link.y() - 1, link.width() + 2, link.height() + 2, 0xff956736);
            g.disableScissor();
        }
        sheet.tooltip(g, link, mx, my);
    }

    private JournalSheet.Link pageLink(double x, double y) {
        if(x<divider && (paperTime()<1 || y>=paperEnd))return null;
        return reading && x >= left && x < right && y >= top + 7 && y < pageEnd ? sheet.hover(x, y) : null;
    }

    private void drawBlend(GuiGraphics g, int index, Alchemy.Essence ingredient) {
        var result = atlas().get(index);
        for (int i = 0; i < atlas().size(); i++) {
            var source = atlas().get(i);
            if (source.column() != result.column() || entryNode(i).essence() != ingredient) continue;
            boolean down = y(source) < y(result);
            art.blend(g, x(source), y(source) + (down ? 31 : -14), y(result) + (down ? -14 : 31),
                    cursor == index || cursor == i, achievements.discoveries().contains(ingredient.key()));
            return;
        }
    }

    private Component nodeLabel(int index) {
        Node node = entryNode(index);
        if (chapter != JournalChapters.BASICS) return node.label();
        if (node.key().equals("ore") && openingGuide.smelting() && !openingGuide.crystal()) {
            return Component.translatable("journal.pyrion.opening.smelt");
        }
        return node.label();
    }

    private void connect(GuiGraphics g, int parent, Entry target) {
        if (parent < 0) return;
        Entry source = atlas().get(parent);
        int ax = x(source), ay = y(source), dx = x(target) - ax, dy = y(target) - ay;
        int ink=0xffb4804b;
        if(dx>0 && x(target)-17>bookX+bookWidth-14 && ax+16<bookX+bookWidth-22){int u=Math.min(ax+28,bookX+bookWidth-23);g.hLine(ax,u,ay,ink);for(int i=0;i<4;i++)g.fill(u+i,ay-3+i,u+i+1,ay+4-i,ink);return;}
        if (dx==0 && Math.abs(dy)>35){
            int lo=Math.min(ay,ay+dy),hi=Math.max(ay,ay+dy);
            if(hi-lo>45)g.vLine(ax,lo+30,hi-14,ink);
            return;
        }
        if ((chapter == JournalChapters.BASICS || chapter == JournalChapters.MECHANICS) && dx > 0) {
            int join = ax + dx / 2;
            int end = x(target) - 17;
            g.hLine(ax, join, ay, ink);
            if (dy != 0) g.vLine(join, Math.min(ay, y(target)), Math.max(ay, y(target)), ink);
            g.hLine(join, end, y(target), ink);
            for (int i = 0; i < 4; i++) {
                g.fill(end - i, y(target) - i, end - i + 1, y(target) + i + 1, ink);
            }
            return;
        }

        int length = Math.max(Math.abs(dx), Math.abs(dy));
        for (int n = 0; n < length; n++) {
            if (n % 5 == 4) continue;
            int x = ax + n * dx / length, y = ay + n * dy / length;
            g.fill(x, y, x + 1, y + 1, ink);
        }
    }

    private void drawNode(GuiGraphics g, int index, boolean hover) {
        var node = entryNode(index);
        var entry = atlas().get(index);
        int x = x(entry), y = y(entry);
        int bits;
        if (routes.get(entry.route()).opening() || node.key().equals("gate")) bits = openingGuide.complete(node.key()) ? 7 : 0;
        else if (node.material()) bits = achievements.discoveries().contains(WorkshopKnowledge.required(node.icon().asItem())) ? 7 : 0;
        else if (node.study() != null) bits = node.study().evidence(achievements.journal());
        else if (node.essence() != null) bits = achievements.discoveries().contains(node.essence().key()) ? 7 : 0;
        else bits = done(node) ? 7 : 0;
        if (illustrated()) {
            int size = Math.min(66, mapBottom() - mapTop - 57);
            int sketch = DRAWINGS.indexOf(node.key());
            RenderSystem.enableBlend();
            g.blit(SKETCHES, x - size / 2, y - size - 14, size, size * 44 / 48,
                    sketch * 48f, 0f, 48, 44, DRAWINGS.size() * 48, 44);
        }
        boolean chosen = index == cursor && (!firstPair() || openingGuide.smelting())
                && (lead == null || chapters.chapter(lead) == chapter);
        art.setting(g, x, y, chosen, hover, node.essence() != null && node.essence().first != null);
        var icon = node.icon().asItem();
        if (chapter == JournalChapters.BASICS && node.key().equals("ore")) {
            if (openingGuide.crystal()) icon = Pyrion.CRYSTAL.get();
            else if (!openingGuide.smelting()) icon = Pyrion.ORE.get().asItem();
        }
        if(!JournalTrails.mark(g,chapters.id(entry),icon.getDefaultInstance(),x-8,y-8))
            g.renderItem(icon.getDefaultInstance(), x - 8, y - 8);
        if (bits == 7) art.marked(g, x + 11, y + 10, chosen);
        else if (routes.get(entry.route()).opening() && node.key().equals("study") && !achievements.discoveries().contains("glue")) {
            g.pose().pushPose();
            g.pose().translate(x + 6, y - 19, 0);
            g.pose().scale(.75f, .75f, 1);
            g.renderItem(Items.FEATHER.getDefaultInstance(), 0, 0);
            g.pose().popPose();
        } else if (bits != 0) JournalArt.star(g, x + 10, y + 10, 2, MINT);
        var label = nodeLabel(index);
        float scale = Math.min(1, (gap - 2f) / Math.max(1, font.width(label)));
        g.pose().pushPose();
        int half=(int)Math.ceil(font.width(label)*scale/2.0);
        g.fill(x-half-1,y+18,x+half+1,y+29,0xffffe9b8);
        g.pose().translate(x, y + 19, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, label, -font.width(label) / 2, 0, hover ? RUSSET : bits == 7 ? 0xff34553b : INK, false);
        g.pose().popPose();
    }

    private void drawCell(GuiGraphics g, int x, int y, int color, Block block) {
        g.fill(x, y, x + 12, y + 12, color);
        if (block == null || block == Blocks.AIR) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(.75f, .75f, 1);
        g.renderItem(new ItemStack(block), 0, 0);
        g.pose().popPose();
    }

    private void drawGate(GuiGraphics g, int top) {
        int left = this.left + Math.max(0, (divider - this.left - 170) / 2);
        for (int row = 0; row < 5; row++) {
            for (int column = 0; column < 4; column++) {
                var block = GroveFrame.material(column - 1, 4 - row);
                if (block == null) continue;
                boolean opening = block == Blocks.AIR;
                drawCell(g, left + column * 13, top + row * 13, opening ? 0x60516251 : 0x70422d24, block);
            }
        }
        drawMaterial(g, left + 60, top, GroveFrame.material(-1, 4), 4);
        drawMaterial(g, left + 60, top + 16, GroveFrame.material(-1, 3), 6);
        drawMaterial(g, left + 60, top + 32, GroveFrame.material(0, 0), 1);
        drawMaterial(g, left + 60, top + 48, GroveFrame.material(1, 0), 1);
    }

    private void drawMaterial(GuiGraphics g, int x, int y, Block block, int count) {
        var stack = new ItemStack(block);
        g.renderItem(stack, x, y);
        sheet.item(stack, x, y, divider - x - 5, 16, 1);
        g.drawString(font, "×" + count, x + 17, y + 4, INK, false);
        if (x + 34 + font.width(stack.getHoverName()) < divider - 4) {
            g.drawString(font, stack.getHoverName(), x + 34, y + 4, INK, false);
        }
    }

    private void drawDiagram(GuiGraphics g, int left, int top) {
        boolean tower = current().key().equals("tower");
        for (int row = 0; row < 5; row++) {
            for (int column = 0; column < 5; column++) {
                int x = left + column * 13, y = top + row * 13;
                var offset = tower ? new BlockPos(column - 2, 1, row - 2) : new BlockPos(column - 2, 2 - row, 1);
                var state = diagram.parts().get(offset);
                int color = state == null ? 0x25422d24 : state.is(Pyrion.SPAR.get()) ? 0xff714328 : 0xff516251;
                drawCell(g, x, y, color, state == null ? null : state.getBlock());
            }
        }
        int key = left + 68;
        g.renderItem(new ItemStack(Pyrion.SPAR.get()), key, top + 2);
        g.renderItem(new ItemStack(Pyrion.CANVAS.get()), key, top + 21);
        sheet.item(new ItemStack(Pyrion.SPAR.get()), key, top + 2, 40, 16, 1);
        sheet.item(new ItemStack(Pyrion.CANVAS.get()), key, top + 21, 40, 16, 1);
        g.drawString(font, "×" + (diagram.parts().size() - diagram.sails()), key + 17, top + 6, INK, false);
        g.drawString(font, "×" + diagram.sails(), key + 17, top + 25, INK, false);
        g.drawString(font, Component.translatable(tower ? "guide.pyrion.three" : "guide.pyrion.one"), key, top + 46, INK, false);
    }

    private boolean workshopPlan() {
        return !notebook() && switch (current().key()) {
            case "steel", "ingot", "kiln", "crank" -> true;
            default -> false;
        };
    }

    // The opening sketches occupy cells 0–11. The ore study has its own illustration.
    private int subject() {
        if (!reading || !hasNotes || ingredient != null) return -1;
        String key = current().key();
        if (current().study() != null && key.equals("ore")) return 15;
        return switch (key) {
            case "apparition" -> 12;
            case "driftfruit" -> 13;
            case "drift_shore" -> 14;
            case "alchemy" -> 16;
            case "resonance" -> 17;
            case "canopy" -> 18;
            case "stag" -> 19;
            case "drive" -> 20;
            case "wildlife" -> 21;
            default -> DRAWINGS.indexOf(key);
        };
    }

    private int illustrationWidth(){
        return Math.min("gate".equals(current().key())&&divider-left<140?98:160,divider-left-7);
    }
    private int pictureRoom(){
        return reading && !pages.isEmpty() && subject()>=0 ? illustrationWidth()*72/160+9 : 0;
    }

    // Keep quantities and units on one line in mixed CJK text.
    private static final java.util.regex.Pattern QUANTITY = java.util.regex.Pattern.compile(
            "[0-9]+(?:[.,][0-9]+)?(?: *(?:mB|RPM|%|％|秒|分|格|回|次|个|個))?");
    static List<FormattedCharSequence> wrap(net.minecraft.client.gui.Font font, Component text, int cap) {
        String str=text.getString();
        if (str.codePoints().noneMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN))
            return font.split(text,cap);
        var out=new ArrayList<FormattedCharSequence>();
        for (String rest:str.split("\n",-1)){
            if (rest.isEmpty()){out.add(Component.empty().getVisualOrderText()); continue;}
            while (!rest.isEmpty()) {
                int n=font.plainSubstrByWidth(rest,cap).length();
                if (n==0) n=Character.charCount(rest.codePointAt(0));
                while (n<rest.length() && rest.codePointCount(0,n)>1 && ("。！？；：、，）】》”’」』〉".indexOf(rest.charAt(n))!=-1
                        || "（【《“‘「『〈".indexOf(rest.charAt(n-1))!=-1)) n=rest.offsetByCodePoints(n,-1);
                if (n < rest.length()) {
                    // Avoid leaving a single ideograph and a full stop on a short final line.
                    if (n > 3 && rest.length() == n + 2 && "。！？".indexOf(rest.charAt(n + 1)) >= 0
                            && Character.UnicodeScript.of(rest.charAt(n)) == Character.UnicodeScript.HAN) {
                        int start = n - 1;
                        while (start > 0 && start > n - 6 && "，、。；".indexOf(rest.charAt(start - 1)) < 0) start--;
                        if (start == 0 || "，、。；".indexOf(rest.charAt(start - 1)) < 0) start = n - 1;
                        if (Character.UnicodeScript.of(rest.charAt(start)) == Character.UnicodeScript.HAN
                                && font.width(rest.substring(start)) <= cap) n = start;
                    }
                    var quantity = QUANTITY.matcher(rest);
                    while (quantity.find() && quantity.start() < n) {
                        if (quantity.start() > 0 && quantity.end() > n && font.width(quantity.group()) <= cap) {
                            n = quantity.start();
                            while (n > 1 && "（【《“‘「『〈".indexOf(rest.charAt(n - 1)) != -1) n--;
                            break;
                        }
                    }
                }
                out.add(Component.literal(rest.substring(0,n).stripTrailing()).getVisualOrderText());
                rest=rest.substring(n).stripLeading();
            }
        }
        return out;
    }
    private JournalLayout leaves=new JournalLayout();
    private Button leafBack,leafNext,stockBack,stockNext;
    private int paperEnd,turnFrom,folioX,folioY;
    private long turnedAt=-10000;
    private static final int PACE=300;

    private void makeLeaves(List<Button> actions) {
        turnedAt=-10000;
        leaves=new JournalLayout();
        int cap=pageEnd-top-7;
        if(pictureRoom()>0)leaves.add(pictureRoom(),0,0,"plate",
            (g,y)->art.panel(g,font,subject(),(left+divider-4)/2,y+4,illustrationWidth()));
        if(notebook()) {
            for(var e:entries){
                leaves.add(19,7,0,"title",(g,y)->{
                    JournalImprint.draw(g,e.icon(),left,y);
                    g.renderItem(e.icon(),left,y);
                    if(!e.icon().is(Items.FEATHER))sheet.item(e.icon(),left,y,16,16,1);
                    int w=Math.min(font.width(e.label())+2,divider-left-27);
                    centered(g,e.label(),left+21,y+4,w,e.color());
                });
                leaves.continuation((g,y)->{
                    var label = e.label().copy().append(" …");
                    int w=Math.min(font.width(label)+3,divider-left-4);
                    centered(g,label,left+1,y,w,JournalStyle.ACC);
                });
                for(int at=0;at<e.lines().size();at++){
                    var line=e.lines().get(at);
                    int penalty=at==0?20000:at==1||at==e.lines().size()-1?450:230;
                    leaves.add(12,0,penalty,"line",(g,y)->g.drawString(font,line,left+2,y,art.ink(y,top+7,paperEnd),false));
                }
                if(e.sketch()!=null)leaves.add(e.sketch().height(),1,12000,"sketch",(g,y)->e.sketch().draw(g,sheet,left,y,e.color()));
            }
        } else {
            if(workshopPlan())leaves.add(sheet.workshopHeight(left,divider),0,0,"plan",(g,y)->sheet.workshop(g,left,y,divider));
            else if(diagram!=null)leaves.add(74,0,0,"diagram",(g,y)->drawDiagram(g,(left+divider)/2-55,y));
            else if(current().key().equals("gate"))leaves.add(74,0,0,"gate",(g,y)->drawGate(g,y));
            else if(current().key().equals("kettle"))leaves.add(74,0,0,"kettle",(g,y)->sheet.kettle(g,left,y,divider));
            else if(opening()&&current().key().equals("study"))leaves.add(26,0,0,"tools",(g,y)->{
                int x=(left+divider)/2-19;
                for(var item:List.of(WorkshopTrees.JADEVEIN.log.get().asItem(),Items.FEATHER)){
                    g.renderItem(item.getDefaultInstance(),x,y+3);sheet.item(item.getDefaultInstance(),x,y+3,16,16,1);x+=22;
                }
            });
            boolean para=true;
            for(int i=0;i<paragraph.size();i++){
                var line=paragraph.get(i);
                if(font.width(line)==0){para=true;continue;}
                boolean last=i+1==paragraph.size() || font.width(paragraph.get(i+1))==0;
                leaves.add(12,para&&i>0?7:0,para?0:last?260:66,"text",
                   (g,y)->g.drawString(font,line,left+1,y,art.ink(y,top+7,paperEnd),false));
                para=false;
            }
        }
        paperEnd=pageEnd;
        leaves.fit(cap);
        folioY=pageEnd+2;
        folioX=actions.isEmpty()?(left+divider-62)/2:divider-62;
        if(maxScroll()>0&&!actions.isEmpty()){
            int room=folioX-left-4;
            if(actions.size()==1&&room>=font.width(actions.getFirst().getMessage())+5)
                actions.getFirst().setWidth(Math.min(room,actions.getFirst().getWidth()));
            else{
                paperEnd-=19;folioY=paperEnd+1;folioX=(left+divider-62)/2;
                leaves.fit(cap-19);
            }
        }
        refreshLeaves();
    }
    private int maxScroll(){return Math.max(0,leaves.count()-1);}
    private int maxRecipeScroll(){return pages.isEmpty()?0:sheet.lastStockPage(pageEnd-top-7);}
    private void refreshLeaves(){
        boolean open=reading&&!atFront;
        leafBack.visible=open&&scroll>0;
        leafNext.visible=open&&scroll<maxScroll();
        stockBack.visible=open&&recipeScroll>0;
        stockNext.visible=open&&recipeScroll<maxRecipeScroll();
        leafBack.setX(folioX);leafBack.setY(folioY);
        leafNext.setX(folioX+46);leafNext.setY(folioY);
        int sx=page+20, sy=top+7+sheet.bandY()-2;
        stockBack.setX(sx);stockBack.setY(sy);
        stockNext.setX(sx+35);stockNext.setY(sy);
    }
    private void advance(boolean stock,int direction){
        int prev=stock?recipeScroll:scroll;
        int next=Mth.clamp(prev+direction,0,stock?maxRecipeScroll():maxScroll());
        if(next==prev||!reading)return;
        if(stock)recipeScroll=next;
        else {turnFrom=prev;scroll=next;turnedAt=JournalMotion.now();}
        sheet.clearLinks();
        refreshLeaves();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(direction<0?AudioBank.get("book.back"):PyrionSounds.GUIDE_PAGE.get(),stock?1.16f:1f));
    }
    private float paperTime(){
        double scale=minecraft.options.screenEffectScale().get();
        return scale<.01?1f:JournalMotion.curve((float)((JournalMotion.now()-turnedAt)/(PACE*scale)));
    }
    private void renderLeaf(GuiGraphics g,int index,int lo,int hi){
        if(hi<=lo)return;
        g.enableScissor(lo,top+7,hi,paperEnd);
        leaves.draw(g,index,top+7,left,divider);
        g.disableScissor();
    }
    private void readLeaves(GuiGraphics g){
        float t=paperTime();
        if(t>=1||turnFrom==scroll)renderLeaf(g,scroll,left,divider);
        else{
            boolean forward=scroll>turnFrom;
            int edge=left+Math.round((divider-left)*(forward?t:1-t));
            renderLeaf(g,turnFrom,forward?edge:left,forward?divider:edge);
            sheet.clearLinks();
            renderLeaf(g,scroll,forward?left:edge,forward?edge:divider);
            int wide=Math.round(15*Mth.sin(t*Mth.PI));
            if(wide>0){
                g.enableScissor(left,top+4,divider,paperEnd);
                g.pose().pushPose();g.pose().translate(0,0,335);
                for(int i=0;i<wide;i++){
                    int u=forward?edge+i:edge-i-1;
                    int d=i*i*6/(wide*wide);
                    int c=i==0?0xffbf864b:i*5<wide?0xffedbf7e:i*4<3*wide?0xffffedbe:0xfff9d798;
                    g.fill(u,top+4+d,u+1,paperEnd-d,c);
                }
                g.pose().popPose();g.disableScissor();
            }
        }
        if(maxScroll()>0)centered(g,Component.literal((scroll+1)+" / "+leaves.count()),folioX+15,folioY+4,32,JournalStyle.ACC);
    }

    private void drawSpread(GuiGraphics g) {
        int mid = center;
        if(!pages.isEmpty())g.fill(mid+2,top-3,bookX+bookWidth-12,bottom+2,0x40fff6df);

        JournalPaper.binding(g,bookX+9,top-3,mid,bookX+bookWidth-12,bottom+2);
        sheet.clearLinks();
        int start = top + 7;

        readLeaves(g);
        if (pages.isEmpty()) {
            var plate = current().key().equals("begin") ? JournalArt.Plate.TREE : JournalArt.Plate.forTopic(current().key());
            int center = (page + right) / 2;
            int middle = (top + pageEnd) / 2;
            String articleKey = current().study() == null ? current().key() : current().study().article();
            if (JournalTrails.plate(g,font,articleKey,new ItemStack(current().icon()),center,middle,right-page,pageEnd-top)) {
                // The page footer and navigation are shared with the other illustrations.
            } else if (subject()>=0) {
                int pw=Math.min(160,right-page-10);
                art.panel(g,font,subject(),center,middle-pw*36/160,pw);
            } else if (opening() && DRAWINGS.contains(current().key())) {
                int sizeX = Math.min(88, Math.min(pageEnd - top - 26, right - page - 12));
                int sizeY = sizeX * 44 / 48;
                g.blit(SKETCHES, center - sizeX / 2, middle - sizeY / 2, sizeX, sizeY,
                        DRAWINGS.indexOf(current().key()) * 48f, 0f, 48, 44, DRAWINGS.size() * 48, 44);
            } else if (plate != null) {
                art.illustration(g, plate, center, middle, Math.min(pageEnd - top - 26, right - page - 28));
            } else {
                g.pose().pushPose();
                JournalGround.loose(g,current().key(),center-24,middle-24);
                g.pose().translate(center, middle, 0);
                g.pose().scale(3, 3, 1);
                g.renderItem(new ItemStack(current().icon()), -8, -8);
                g.pose().popPose();
            }
            centered(g, Component.translatable("journal.pyrion.start.back"), page, pageEnd + 6, right - page, RUSSET);
        } else {
            var shown = pages.get(recipe);
            g.enableScissor(page, start, right, pageEnd);
            sheet.draw(g, shown, page, start, right,recipeScroll);
            g.disableScissor();

            if (recipeTabs()) drawRecipeTabs(g);
            else {
                var footer = pages.size() > 1 ? Component.literal((recipe + 1) + " / " + pages.size())
                        : Component.translatable("journal.pyrion.start.back");
                centered(g, footer, page + 16, pageEnd + 6, right - page - 32, RUSSET);
            }
        }
        art.turnEdge(g, page - 2, top - 3, right + 3, pageEnd);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (openingCover()) {
            coverStart = -5000;
            return true;
        }
        if (atFront && button == 1) {
            front.query.setValue("");
            return true;
        }
        if (button == 1) {
            goBack();
            return true;
        }
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (super.mouseClicked(mx, my, button)) return true;
        if (reading) {
            int picked = recipeAt(mx, my);
            if (picked >= 0) {
                flip(picked - recipe);
                return true;
            }
            var link = pageLink(mx, my);
            if (link != null && link.active()) {
                if (link.article() != null) openArticle(link.article());
                else follow(link.stack());
            }
            return true;
        }
        if (!inMap(mx, my)) return false;
        if (atlas().isEmpty()) return true;
        pressX = mx;
        pressY = my;
        dragging = true;
        return true;
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging && button == 0) {
            move((int) Math.round(dx), (int) Math.round(dy));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override public boolean mouseReleased(double mx, double my, int button) {
        if (dragging && button == 0 && Math.hypot(mx - pressX, my - pressY) < 3) {
            int index = hovered(mx, my);
            if (index >= 0) select(index);
        }
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        coverStart=-5000;
        if (atFront) {
            front.scroll(-(int) Math.signum(vertical));
            return true;
        }
        if (exploring()) explorer.scroll(-(int) Math.signum(vertical));
        else if (inMap(mx, my)) move((int) (vertical * 22), 0);
        if (reading) {
            if(mx>=left&&mx<=right&&my>=top&&my<=bottom)advance(mx>=page,-(int)Math.signum(vertical));
        }
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        coverStart=-5000;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (key == GLFW.GLFW_KEY_F && hasControlDown()) {
            if (!atFront) showFront();
            setFocused(front.query);
            front.query.setFocused(true);
            front.query.setHighlightPos(0);
            return true;
        }
        if (atFront) return front.key(key) || super.keyPressed(key, scan, mods);
        if (key == GLFW.GLFW_KEY_BACKSPACE && goBack()) return true;
        if (exploring() && explorer.key(key)) return true;
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            int delta = key == GLFW.GLFW_KEY_LEFT ? -1 : 1;
            if (reading) flip(delta);
            else {
                int size = atlas().size();
                if (size == 0) return true;
                cursor = Math.floorMod(cursor + delta, size);
                focusEntry();
                Entry chosen = atlas().get(cursor);
                int cx = x(chosen), cy = y(chosen);
                move(Mth.clamp(cx, bookX + 46, bookX + bookWidth - 46) - cx,
                        Mth.clamp(cy, mapTop + 19, mapBottom() - 32) - cy);
            }
            return true;
        }
        if (!reading && key == GLFW.GLFW_KEY_ENTER) {
            select(cursor);
            return true;
        }
        if(reading && (key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_DOWN||key==GLFW.GLFW_KEY_PAGE_UP||key==GLFW.GLFW_KEY_PAGE_DOWN)){
            advance(false,key==GLFW.GLFW_KEY_PAGE_UP||key==GLFW.GLFW_KEY_UP?-1:1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private void centered(GuiGraphics g, Component label, int x, int y, int width, int color) {
        JournalButton.label(g, font, label, x, y, width, color);
    }

    private final class PaperButton extends Button {
        private final JournalMotion touch=new JournalMotion();
        private final int index;
        PaperButton(int x, int y, int width, int index, Component label, OnPress onPress) {
            super(x, y, width, 17, label, onPress, DEFAULT_NARRATION);
            this.index = index;
        }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY();
            if (index == -3) {
                int ink = isHoveredOrFocused() ? 0xffa14a26 : JournalStyle.EMPH;
                centered(g, getMessage(), x + 5, y + 4, width - 10, ink);
                if(isHoveredOrFocused())g.hLine(x + 6, x + width - 7, y + 14, ink);
                return;
            }
            if (index == -2) {
                centered(g, getMessage(), x, y + 8, width, isHoveredOrFocused() ? 0xff9d3013 : JournalStyle.PALE);
                return;
            }
            if (index < 0) {
                int color = isHoveredOrFocused() ? 0xff9d3013 : JournalStyle.PALE;
                for (int i = -4; i <= 4; i++) {
                    g.fill(x + 8 + i, y + 11 + i, x + 10 + i, y + 13 + i, color);
                    g.fill(x + 8 - i, y + 11 + i, x + 10 - i, y + 13 + i, color);
                }
                return;
            }
            boolean active = !atFront && index == chapter;
            float extent=touch.hover(isHoveredOrFocused());
            int start=x+3+(active?0:4-Math.round(4*extent));
            int w=x+width-start;
            JournalStyle.tab(g,start,y,w,height,active,extent,newPages[index]!=null);
            String name=getMessage().getString();
            int ink=active?JournalStyle.SELINK:JournalStyle.TEXT;
            if(height>=32 && name.length()==2 && name.codePoints().allMatch(c->Character.UnicodeScript.of(c)==Character.UnicodeScript.HAN)){
                for(int i=0;i<2;i++)centered(g,Component.literal(name.substring(i,i+1)),start+1,y+height/2-11+i*12,w-2,ink);
            }else centered(g,getMessage(),start+1,y+(height-9)/2,w-2,ink);
        }
    }
}
