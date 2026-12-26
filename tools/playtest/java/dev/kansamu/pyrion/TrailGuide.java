package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Read the same progress as opening the journal in a dedicated test world. */
final class TrailGuide {
    private static final List<String> WATCH = List.of("steel", "study", "totem", "gate", "trail_trees",
            "trail_beyond", "trail_elan", "trail_sova", "trail_canyon", "trail_lossa", "trail_home",
            "stag", "bearing", "golem", "armor", "lossa", "seal_guard", "seal_eel", "seal_duet", "bench", "home");
    private static final List<String> BOSSES = List.of("stag", "golem", "guard", "eel", "duet");

    static void boss(ServerPlayer player, int index, String phase) {
        record(player, BOSSES.get(index) + "_" + phase);
    }

    static void record(ServerPlayer player, String point) {
        if (!Boolean.getBoolean("pyrion.guideTour")) return;
        var progress = WorkshopGuide.Progress.read(player, "");
        var book = new JournalChapters(GuideRoute.book(progress));
        var leads = new JournalIndex(progress, book).leads().stream()
                    .map(lead -> lead.id() + "/" + lead.hint()).toList();
        var visible = WATCH.stream().filter(id -> book.article(id) != null).toList();
        TrailBag.log("GUIDE point=" + point + " dim=" + player.level().dimension().location()
                    + " leads=" + leads + " visible=" + visible + " exit=" + progress.exit()
                    + " autoPage=" + progress.page() + " flags=" + progress.flags() + " journal=" + progress.journal()
                    + " found=" + progress.discoveries().stream().sorted().toList());
    }
}
