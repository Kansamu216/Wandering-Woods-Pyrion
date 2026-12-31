package dev.kansamu.pyrion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Personal construction eligibility. Old world cache stages cannot identify contributors. */
public final class FiveVictories {
    private FiveVictories() {}

    public static boolean complete(ServerPlayer p) {
        // FieldJournal.discoveries also creates missing tags and merges unrelated research.
        var marks = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound("pyrion:field_journal").getCompound("milestones");
        for (var site : LossaTrials.SITES) {
            if (!marks.getBoolean(LossaSeals.mark(site))) return false;
        }
        return earned(p, "stag") && earned(p, "golem");
    }

    private static boolean earned(ServerPlayer player, String boss) {
        var holder = player.serverLevel().getServer().getAdvancements().get(Pyrion.id("highwood/" + boss));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }
}
