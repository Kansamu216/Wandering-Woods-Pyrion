package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;

/** History for one reader. The screen owns the current page. */
final class JournalNavigation {
    record Bookmark(String section, String key, Item ingredient, int recipe, int scroll, int recipeScroll,
                    int panX, int panY, boolean reading, int chapter) {
        private boolean samePage(Bookmark other) {
            if (reading != other.reading) return false;
            if (!reading) return chapter == other.chapter;
            if (ingredient != null || other.ingredient != null) return ingredient == other.ingredient;
            return section.equals(other.section) && key.equals(other.key);
        }
    }

    private final List<Bookmark> path = new ArrayList<>();

    void clear() { path.clear(); }

    void restore(List<Bookmark> past) {
        path.clear();
        path.addAll(past);
    }

    List<Bookmark> trail() { return List.copyOf(path); }
    Bookmark peek() { return path.isEmpty() ? null : path.getLast(); }
    Bookmark back() { return path.isEmpty() ? null : path.removeLast(); }

    // Each page occurs at most once, so even a long chain keeps its original root.
    Bookmark visit(Bookmark from, Bookmark to) {
        if (from.samePage(to)) return from;
        for (int i = path.size() - 1; i >= 0; i--) {
            Bookmark visited = path.get(i);
            if (!visited.samePage(to)) continue;
            // The restored bookmark becomes current, leaving its parent on top.
            path.subList(i, path.size()).clear();
            return visited;
        }
        path.add(from);
        return null;
    }
}
