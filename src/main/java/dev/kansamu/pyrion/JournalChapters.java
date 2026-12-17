package dev.kansamu.pyrion;

import dev.kansamu.pyrion.GuideRoute.Node;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The atlas groups visible pages while articles and saved bookmarks keep their original routes. */
final class JournalChapters {
    static final int BASICS = 0, EXPLORATION = 1, RESEARCH = 2, ALCHEMY = 3, MECHANICS = 4;

    record Entry(int route, int index, int column, int row, int parent, int secondParent) {}
    private record Cell(int column, int row) {}
    private record Page(int route, int index, Cell cell, String parent) {}

    private final List<GuideRoute> routes;
    private final List<List<Entry>> chapters;
    private final Map<String, Entry> articles = new LinkedHashMap<>();

    JournalChapters(List<GuideRoute> routes) {
        this.routes = routes;
        chapters = List.of(project(BASICS), project(EXPLORATION), project(RESEARCH), project(ALCHEMY), project(MECHANICS));
        for (var chapter : chapters) {
            for (Entry entry : chapter) articles.put(id(entry), entry);
        }
    }

    List<Entry> entries(int chapter) { return chapters.get(chapter); }

    Node node(Entry entry) { return routes.get(entry.route()).nodes().get(entry.index()); }
    String id(Entry entry) { return key(routes.get(entry.route()), node(entry)); }
    Entry article(String id) { return articles.get(id); }
    int chapter(Entry entry) { return chapter(entry.route(), entry.index()); }

    private int chapter(int route, int index) {
        var section = routes.get(route);
        var node = section.nodes().get(index);
        if (node.material() || node.essence() != null) return ALCHEMY;
        if (node.study() != null) return RESEARCH;
        return switch (section.title()) {
            case "forest", "trials" -> EXPLORATION;
            case "field", "desk" -> RESEARCH;
            case "samples" -> ALCHEMY;
            default -> switch (node.key()) {
                case "ore", "jade", "totem", "frame", "stock" -> BASICS;
                case "study" -> RESEARCH;
                case "kettle" -> ALCHEMY;
                default -> MECHANICS;
            };
        };
    }

    private List<Entry> project(int chapter) {
        var pages = new LinkedHashMap<String, Page>();
        int width = 0;
        for (int route = 0; route < routes.size(); route++) {
            var section = routes.get(route);
            // The later index replaces the opening workshop in place. Other routes extend it to the right.
            int offset = section.title().equals("index") ? 0 : width;
            for (int index = 0; index < section.nodes().size(); index++) {
                if (chapter(route, index) != chapter) continue;
                var node = section.nodes().get(index);
                var cell = cell(section, node, offset);
                String id = key(section, node);
                String parent = switch (id) {
                    case "ore", "jade", "hammer", "gate" -> "";
                    case "totem" -> "ore";
                    case "frame" -> "jade";
                    case "stock" -> "frame";
                    case "gear" -> "ingot";
                    case "tank", "kiln" -> "hammer";
                    case "steel" -> "tank";
                    case "ingot" -> "steel";
                    case "bench" -> "ingot";
                    default -> node.parent() < 0 ? "" : key(section, section.nodes().get(node.parent()));
                };
                pages.put(id, new Page(route, index, cell, parent));
                width = Math.max(width, cell.column() + 1);
            }
        }

        // Resolve after all replacements, including forward references such as trials.armor.
        var keys = List.copyOf(pages.keySet());
        var columns = pages.values().stream().map(page -> page.cell().column()).distinct().sorted().toList();
        var rows = pages.values().stream().map(page -> page.cell().row()).distinct().sorted().toList();
        return keys.stream().map(key -> {
            Page page = pages.get(key);
            int second = key.equals("steel") ? keys.indexOf("kiln") : -1;
            return new Entry(page.route(), page.index(), columns.indexOf(page.cell().column()),
                    rows.indexOf(page.cell().row()), keys.indexOf(page.parent()), second);
        }).toList();
    }

    private static String key(GuideRoute section, Node node) {
        return node.study() == null ? node.key() : section.title() + "/" + node.key();
    }

    private static Cell cell(GuideRoute section, Node node, int offset) {
        if (node.material()) {
            int row = switch (node.key()) {
                case "material/glue" -> 0;
                case "material/thread" -> 1;
                default -> 2;
            };
            return new Cell(0, row);
        }
        if (section.opening() || section.title().equals("index")) {
            return switch (node.key()) {
                case "ore", "hammer", "study" -> new Cell(0, 0);
                case "jade" -> new Cell(0, 1);
                case "totem", "tank" -> new Cell(1, 0);
                case "frame", "kiln" -> new Cell(1, 1);
                case "stock" -> new Cell(2, 1);
                case "steel" -> new Cell(2, 0);
                case "ingot" -> new Cell(3, 0);
                case "lantern" -> new Cell(0, 1);
                case "supply" -> new Cell(3, 1);
                case "gear" -> new Cell(4, 0);
                case "compass" -> new Cell(4, 1);
                default -> new Cell(node.column(), node.row());
            };
        }
        if (node.key().equals("kettle")) return new Cell(offset, 1);
        return new Cell(offset + node.column(), node.row());
    }
}
