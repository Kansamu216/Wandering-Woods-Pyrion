package dev.kansamu.pyrion;

import java.util.Set;

/** Reading suggestions only. The visible entries still come from GuideRoute.book. */
record JournalOpening(Set<String> found, boolean smelting, boolean crystal, boolean steel, boolean woods) {
    static JournalOpening from(WorkshopGuide.Progress progress) {
        return new JournalOpening(Set.copyOf(progress.discoveries()), GuideRoute.knowsSmelting(progress),
                GuideRoute.hasCrystal(progress), GuideRoute.hasSteel(progress), progress.enteredWoods());
    }

    // A new recipe or a changed instruction takes precedence over the old reading position.
    boolean sameRoute(JournalOpening other) {
        return smelting == other.smelting && crystal == other.crystal && steel == other.steel && woods == other.woods
                && focus().equals(other.focus()) && hint(focus()).equals(other.hint(other.focus()))
                && complete("totem") == other.complete("totem") && complete("jade") == other.complete("jade")
                && complete("study") == other.complete("study") && complete("frame") == other.complete("frame")
                && equipmentStep().equals(other.equipmentStep()) && hint("gear").equals(other.hint("gear"))
                && complete("material/glue") == other.complete("material/glue")
                && complete("material/thread") == other.complete("material/thread")
                && found.contains("steel_gear") == other.found.contains("steel_gear");
    }

    boolean complete(String key) {
        return switch (key) {
            case "ore" -> crystal;
            case "totem" -> woods || found.contains("totem");
            case "gate" -> woods;
            case "study" -> found.contains("glue");
            case "material/glue" -> found.contains("made_glue");
            case "material/thread" -> found.contains("thread");
            case "hammer" -> found.contains("journal_copper") && found.contains("journal_iron");
            case "steel" -> steel || found.contains("furnace");
            case "ingot" -> steel;
            default -> found.contains(key);
        };
    }

    // The two workbenches can be started independently. Only brewing needs a crystal.
    String researchStep() {
        if (!complete("study")) {
            if (found.contains("study") || complete("frame")) return "study";
            return complete("jade") ? "frame" : "jade";
        }
        if (complete("material/glue")) return null;
        if (!crystal) return "ore";
        return found.contains("journal_crucible") || found.contains("journal_kettle") ? "material/glue" : "study";
    }

    String crossing() {
        return complete("totem") ? "gate" : "totem";
    }

    String gearLead() {
        return steel && complete("study") && !found.contains("steel_gear") ? equipmentStep() : null;
    }

    private String equipmentStep() {
        if (complete("material/thread")) return found.contains("made_thread") || found.contains("handle") ? "gear" : "material/thread";
        if (complete("study") || found.contains("steel_gear")) return "material/thread";
        return "study";
    }

    String focus() {
        if (steel) return complete("study") ? "ingot" : "study";
        if (!crystal) return "ore";
        if (!complete("kiln")) return "kiln";
        if (!complete("steel")) return "steel";
        return complete("crank") ? "steel" : "crank";
    }

    String hint(String key) {
        return switch (key) {
            case "ore" -> crystal ? "crystal" : smelting ? "smelting" : "ore";
            case "study" -> complete(key) ? "studied" : !found.contains("study") ? "table"
                    : "study";
            case "material/glue" -> !crystal && !complete(key) ? "need_crystal"
                    : found.contains("journal_kettle") || complete(key) ? key : "kettle";
            case "material/thread" -> complete(key) ? key : "study_thread";
            case "gear" -> found.contains("handle") ? key : "handle";
            case "steel" -> steel ? "ingot" : complete(key) && complete("crank") ? "smelt_steel" : key;
            case "crank" -> complete(key) ? "smelt_steel" : found.contains("journal_shaft") ? "crank" : "shaft";
            default -> key;
        };
    }

    // Start at the partner recipe once the reader has made the first item on the page.
    int recipe(String key) {
        return switch (key) {
            case "study" -> complete(key) && !found.contains("journal_crucible") ? 1 : 0;
            case "material/glue" -> found.contains("journal_kettle") || complete(key) ? 1 : 0;
            case "crank" -> complete(key) ? 2 : found.contains("journal_shaft") ? 1 : 0;
            case "steel" -> complete(key) ? 2 : 0;
            default -> 0;
        };
    }

    // Bookmarks for unopened subjects point to a clue that the player can already follow.
    String lead(int chapter, JournalChapters book) {
        if (chapter == JournalChapters.EXPLORATION) {
            if (woods) return null;
            return book.article(crossing()) == null ? "ore" : crossing();
        }
        if (chapter == JournalChapters.BASICS && !smelting && !complete("jade")) return null;
        if (chapter == JournalChapters.ALCHEMY) {
            if (book.article("material/glue") != null && !complete("material/glue") && !complete("material/thread")) {
                return crystal ? "material/glue" : "ore";
            }
            if (steel && book.article("material/thread") != null && !complete("material/thread")
                    && !found.contains("steel_gear")) return "material/thread";
            if (book.article("study") != null && !complete("study")) return "study";
            if (steel && complete("material/thread") && !found.contains("steel_gear")) return equipmentStep();
            return book.entries(chapter).isEmpty() ? focus() : null;
        }
        if (steel) {
            if (!found.contains("steel_gear")) return equipmentStep();
            if (chapter == JournalChapters.MECHANICS) return null;
            if (!woods) return crossing();
            return null;
        }
        return focus();
    }

    // Resolve the next relevant article without turning the optional forest route into a gate.
    String next(String key) {
        return switch (key) {
            case "ore" -> crystal ? focus() : null;
            case "totem" -> complete("totem") ? "gate" : null;
            case "jade" -> complete("jade") || complete("frame") || steel ? "frame" : null;
            case "frame" -> steel || complete("frame") || found.contains("study") ? "study" : null;
            case "study" -> complete(key) ? (crystal || complete("material/glue") ? "material/glue" : "ore") : null;
            case "material/glue" -> {
                if (!crystal) yield "ore";
                if (!steel) yield focus();
                yield found.contains("steel_gear") ? crossing() : equipmentStep();
            }
            case "material/thread" -> !steel ? focus() : complete(key) ? "gear" : null;
            case "hammer", "tank" -> focus();
            case "kiln" -> "steel";
            // Once the crank is built, the furnace is the destination. Never link straight back.
            case "steel" -> steel ? "ingot" : complete("crank") ? null : "crank";
            case "crank" -> {
                if (steel) yield "ingot";
                if (!complete(key)) yield null;
                yield complete("kiln") ? "steel" : "kiln";
            }
            case "ingot", "stock" -> found.contains("steel_gear") ? crossing() : equipmentStep();
            case "gear" -> crossing();
            default -> null;
        };
    }
}
