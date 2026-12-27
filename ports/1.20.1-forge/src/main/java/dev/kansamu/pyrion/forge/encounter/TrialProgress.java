package dev.kansamu.pyrion.forge.encounter;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Shared world prerequisites from LossaSeals, separate from personal boss rewards. */
final class TrialProgress extends SavedData {
    private boolean guard, eel, duet;

    static TrialProgress get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TrialProgress::load, TrialProgress::new, "pyrion_lossa_seals");
    }

    static TrialProgress load(CompoundTag tag) {
        TrialProgress progress = new TrialProgress();
        progress.guard = tag.getBoolean("seal_guard");
        progress.eel = tag.getBoolean("seal_eel");
        progress.duet = tag.getBoolean("seal_duet");
        return progress;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("seal_guard", guard);
        tag.putBoolean("seal_eel", eel);
        tag.putBoolean("seal_duet", duet);
        return tag;
    }

    boolean ready() {
        return duet || guard && eel;
    }

    void record(ChallengeSite site) {
        switch (site) {
            case GUARD -> guard = true;
            case EEL -> eel = true;
            case DUET -> duet = true;
            default -> { return; }
        }
        setDirty();
    }
}
