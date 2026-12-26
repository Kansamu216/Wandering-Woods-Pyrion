package dev.kansamu.pyrion;

import dev.kansamu.pyrion.JournalChapters.Entry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.chat.Component;

/** A view of the player's projected book. Never enumerate the unfiltered recipe archive. */
final class JournalIndex {
    record Lead(String id, String hint) {
        Component text() { return Component.translatable("journal.pyrion.lead." + hint); }
    }

    private final JournalChapters book;
    private final Map<String, Lead> leads = new LinkedHashMap<>();
    private final List<Subject> subjects = new ArrayList<>();
    private record Subject(Entry entry, String name, String terms) {}

    JournalIndex(WorkshopGuide.Progress progress, JournalChapters book) {
        this.book = book;
        var opening = JournalOpening.from(progress);
        recommend(progress, opening);
        for (int i = 0; i <= JournalChapters.MECHANICS; i++) {
            for (var entry : book.entries(i)) {
                var node = book.node(entry);
                String title = node.title().getString();
                String terms = node.label().getString() + " " + node.icon().asItem().getDescription().getString();
                // Use a visible article's own text only. Never search hidden study evidence or early ore spoilers.
                if (node.study() == null && node.essence() == null && !node.material()) {
                    if (!book.opening(entry)) terms += " " + node.body().getString();
                    else terms += " " + Component.translatable("journal.pyrion.lead." + opening.hint(node.key())).getString();
                }
                subjects.add(new Subject(entry, normalize(title), normalize(terms)));
            }
        }
    }

    private void recommend(WorkshopGuide.Progress progress, JournalOpening opening) {
        var found = opening.found();
        int seals = LossaSeals.count(found);
        boolean inside = !progress.exit().isEmpty();
        if (inside) {
            expedition(progress, opening, seals);
            return;
        }

        if (seals == 3 && !found.contains("tide_conch")) suggest("lossa", "conch");
        if (!opening.steel()) suggest(opening, opening.focus());
        if (!opening.woods() && opening.complete("totem")) suggest("gate", "gate");
        suggest(opening, opening.researchStep());
        if (!opening.woods()) {
            suggest(opening, opening.gearLead());
            suggest(opening, opening.crossing());
            return;
        }

        // Back at the workshop, a pipe for the bench needs glue. Steel alone is enough to start gearing up.
        if (!progress.earned("drive") && (FieldStudy.RESIN.evidence(progress.journal()) & FieldStudy.APPLICATION) == 0) {
            if (found.contains("bench")) suggest("drive", "drive");
            else if (opening.steel() && opening.complete("material/glue")) suggest("bench", "bench");
        }
        if (progress.earned("stag") && !progress.earned("upgrade") && !found.contains("sail_hub")) suggest("bearing", "bearing");
        if (progress.earned("golem") && !progress.earned("armor")
                && (FieldStudy.GOLEM.evidence(progress.journal()) & FieldStudy.APPLICATION) == 0) suggest("armor", "armor");
        for (var sample : List.of(FieldStudy.ECHO, FieldStudy.DRIFT, FieldStudy.RIME, FieldStudy.CINDER, FieldStudy.TIDE)) {
            if (sample.evidence(progress.journal()) == FieldStudy.OBSERVATION) {
                suggest(sample.article(), "specimen");
                break;
            }
        }
        suggest(opening, opening.gearLead());
        suggestTrail(progress);
        suggest("trail_beyond", "trail_beyond");
        suggest("gate", "gate");
    }

    private void expedition(WorkshopGuide.Progress progress, JournalOpening opening, int seals) {
        var found = opening.found();
        long notes = progress.journal();
        // A pearl opens the article. Even a cache visit is permanent, so never spend all three rows on it.
        if (seals == 3 && !found.contains("tide_conch")) {
            suggest("lossa", "ascent");
        } else if (seals < 3 && (seals > 0 || found.contains("lossa"))) {
            if (seals == 0) suggest("lossa", "dive");
            else if (!found.contains("seal_guard")) suggest("seal_guard", "seal_guard");
            else if (!found.contains("seal_eel")) suggest("seal_eel", "seal_eel");
            else suggest("seal_duet", "seal_duet");
        }
        int collected = FieldStudy.SAMPLE | FieldStudy.APPLICATION;
        boolean resin = progress.earned("gather") || (FieldStudy.RESIN.evidence(notes) & collected) != 0;
        boolean iron = progress.earned("walk") || (FieldStudy.IRON.evidence(notes) & collected) != 0;
        boolean arrival = leads.isEmpty() && !resin && !iron && book.article("walk") == null
                && FieldStudy.DRIFT.evidence(notes) == 0 && FieldStudy.RIME.evidence(notes) == 0
                && FieldStudy.CINDER.evidence(notes) == 0 && FieldStudy.TIDE.evidence(notes) == 0;
        if (arrival) {
            suggest("trail_home", "trail_home");
            suggest("trail_trees", "trail_trees");
            suggest("trail_stone", "trail_stone");
            return;
        }
        suggest("trail_home", "return");
        if (seals == 0 && progress.earned("stag") && progress.earned("golem")) suggest("lossa", "dive");
        suggestTrail(progress);
        if (seals == 0 && FieldStudy.TIDE.evidence(notes) != 0) suggest("lossa", "dive");
        if (!resin) suggest("trail_trees", "trail_trees");
        if (!iron) suggest("trail_stone", "trail_stone");
        if (!progress.earned("stag")) suggest("stag", "stag");
        if (!progress.earned("golem")) suggest("golem", "golem");
        suggest("trail_beyond", "trail_beyond");
    }

    private void suggestTrail(WorkshopGuide.Progress progress) {
        long notes = progress.journal();
        if (FieldStudy.DRIFT.evidence(notes) == 0) suggest("trail_elan", "trail_elan");
        else if (FieldStudy.RIME.evidence(notes) == 0) suggest("trail_sova", "trail_sova");
        else if (FieldStudy.CINDER.evidence(notes) == 0) suggest("trail_canyon", "trail_canyon");
        else if (FieldStudy.TIDE.evidence(notes) == 0) suggest("trail_lossa", "trail_lossa");
    }

    private void suggest(JournalOpening opening, String key) {
        if (key != null) suggest(key, opening.hint(key));
    }

    // Index the same products the reader can actually inspect. The two early clue-only pages have no recipes.
    void includeRecipes(JournalRecipes recipes, JournalOpening opening) {
        subjects.replaceAll(subject -> {
            Entry entry = subject.entry;
            var node = book.node(entry);
            if (node.key().equals("ore") && !opening.smelting()
                    || node.key().equals("jade") && !opening.complete("jade")) return subject;
            var pages = book.opening(entry) ? recipes.opening(node.key()) : recipes.pagesFor(node);
            if (pages.isEmpty()) return subject;
            var text = new StringBuilder(subject.terms);
            for (var page : pages) text.append(" ").append(page.result().getHoverName().getString());
            return new Subject(entry, subject.name, normalize(text.toString()));
        });
    }

    private void suggest(String id, String hint) {
        if (book.article(id) != null) leads.putIfAbsent(id, new Lead(id, hint));
    }

    List<Lead> leads() { return leads.values().stream().limit(3).toList(); }

    private static String normalize(String text) {
        return text.strip().toLowerCase(Locale.ROOT);
    }

    List<Entry> search(String query) {
        String text = normalize(query);
        List<Entry> titles = new ArrayList<>(), mentions = new ArrayList<>();
        for (var subject : subjects) {
            if (subject.name.contains(text)) titles.add(subject.entry);
            else if (subject.terms.contains(text)) mentions.add(subject.entry);
        }
        titles.addAll(mentions);
        return List.copyOf(titles);
    }
}
