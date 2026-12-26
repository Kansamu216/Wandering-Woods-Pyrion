package dev.kansamu.pyrion;

import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.registries.BuiltInRegistries;

final class JournalPonderProbe {
    static void checkScenes() {
        var access = PonderIndex.getSceneAccess();
        var ids = access.compile(BuiltInRegistries.ITEM.getKey(Pyrion.JOURNAL.get()))
                .stream().map(scene -> scene.getId()).distinct().toList();
        if (ids.size() != 13) throw new IllegalStateException("Missing journal scenes " + ids);
        System.out.println("JOURNAL_SCENES_OK " + ids);
    }
}
