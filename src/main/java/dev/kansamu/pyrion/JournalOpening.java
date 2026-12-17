package dev.kansamu.pyrion;

import java.util.Set;

/** Reading suggestions only. The visible entries still come from GuideRoute.book. */
record JournalOpening(Set<String> found, boolean smelting, boolean crystal, boolean steel, boolean woods) {
    static JournalOpening from(WorkshopGuide.Progress progress) {
        boolean crystal = (FieldStudy.ORE.evidence(progress.journal()) & FieldStudy.APPLICATION) != 0;
        return new JournalOpening(Set.copyOf(progress.discoveries()), GuideRoute.knowsSmelting(progress),
                crystal, GuideRoute.hasSteel(progress), progress.enteredWoods());
    }

    // A new recipe or a changed instruction takes precedence over the old reading position.
    boolean sameRoute(JournalOpening other) {
        return smelting == other.smelting && crystal == other.crystal && steel == other.steel && woods == other.woods
                && focus().equals(other.focus()) && hint(focus()).equals(other.hint(other.focus()))
                && complete("totem") == other.complete("totem") && complete("jade") == other.complete("jade")
                && complete("study") == other.complete("study") && complete("frame") == other.complete("frame");
    }

    boolean complete(String key) {
        return switch (key) {
            case "ore" -> crystal;
            case "totem" -> woods || found.contains("totem");
            case "gate" -> woods;
            case "study" -> found.contains("glue");
            case "material/glue" -> found.contains("made_glue");
            case "hammer" -> found.contains("journal_copper") && found.contains("journal_iron");
            case "steel" -> steel || found.contains("furnace");
            case "ingot" -> steel;
            default -> found.contains(key);
        };
    }

    String focus() {
        if (steel) return "ingot";
        if (complete("tank")) return complete("kiln") ? "steel" : "kiln";
        if (complete("material/glue") || found.contains("workshop") || complete("kiln") || found.contains("furnace")) {
            return complete("hammer") || complete("kiln") ? "tank" : "hammer";
        }
        if (complete("study")) return crystal ? "material/glue" : "ore";
        if (smelting && !crystal) return "ore";
        if (found.contains("study") || complete("frame")) return "study";
        if (complete("jade")) return "frame";
        return "jade";
    }

    String hint(String key) {
        return switch (key) {
            case "ore" -> crystal ? "crystal" : smelting ? "smelting" : "ore";
            case "study" -> complete(key) ? "studied" : !found.contains("study") ? "table"
                    : found.contains("journal_crucible") ? "study" : "crucible";
            case "material/glue" -> !crystal && !complete(key) ? "need_crystal"
                    : found.contains("journal_kettle") || complete(key) ? key : "kettle";
            case "steel" -> steel ? "ingot" : complete(key) ? "crank" : key;
            default -> key;
        };
    }

    // Start at the partner recipe once the reader has made the first item on the page.
    int recipe(String key) {
        return switch (key) {
            case "study" -> found.contains("study") && !found.contains("journal_crucible") ? 1 : 0;
            case "material/glue" -> found.contains("journal_kettle") || complete(key) ? 1 : 0;
            case "steel" -> complete(key) ? 3 : 0;
            default -> 0;
        };
    }

    // Bookmarks for unopened subjects point to a clue that the player can already follow.
    String lead(int chapter, JournalChapters book) {
        if (chapter == JournalChapters.EXPLORATION) {
            if (woods) return null;
            if (book.article("gate") != null) return "gate";
            return book.article("totem") == null ? "ore" : "totem";
        }
        if (chapter == JournalChapters.BASICS && book.entries(chapter).size() == 2 && !smelting) return null;
        if (chapter == JournalChapters.RESEARCH && book.article("study") == null) return "jade";
        if (chapter == JournalChapters.ALCHEMY && book.article("material/glue") == null) {
            if (!book.entries(chapter).isEmpty()) return null;
            return book.article("study") == null ? "jade" : "study";
        }
        if (steel) {
            if (chapter == JournalChapters.MECHANICS) return "gear";
            if (chapter == JournalChapters.BASICS && !woods) return complete("totem") ? "gate" : "totem";
            return null;
        }
        if (chapter == JournalChapters.RESEARCH && !complete("study")) return complete("frame") || found.contains("study") ? "study" : "frame";
        if (chapter == JournalChapters.ALCHEMY && !complete("material/glue")) return crystal ? "material/glue" : "ore";
        return focus();
    }

    // Resolve the next relevant article without turning the optional forest route into a gate.
    String next(String key) {
        return switch (key) {
            case "ore" -> crystal ? focus() : null;
            case "totem" -> complete("totem") ? "gate" : null;
            case "jade" -> "frame";
            case "frame" -> "study";
            case "study" -> complete(key) ? (crystal ? "material/glue" : "ore") : null;
            case "material/glue" -> complete(key) ? focus() : !crystal ? "ore" : null;
            case "hammer" -> "tank";
            case "tank" -> complete("kiln") ? "steel" : "kiln";
            case "kiln" -> complete("tank") ? "steel" : "tank";
            case "steel" -> steel ? "ingot" : null;
            case "ingot" -> "gear";
            default -> null;
        };
    }
}
