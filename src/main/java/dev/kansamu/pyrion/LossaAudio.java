package dev.kansamu.pyrion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

/** Repeated contacts share a budget per guardian, independent of breaks and warnings. */
final class LossaAudio {
    private final LossaGuardian boss;
    private long nextContact;
    private long nextBurst;

    LossaAudio(LossaGuardian boss) { this.boss = boss; }

    void at(Vec3 point, SoundEvent event, float volume, float pitch) {
        if (!boss.isSilent() && boss.level() instanceof ServerLevel world) {
            world.playSound(null, point.x, point.y, point.z, event, boss.getSoundSource(), volume, pitch);
        }
    }

    void contact(Vec3 point, SoundEvent event) {
        long now = boss.level().getGameTime();
        if (now < nextContact) return;
        nextContact = now + 9;
        at(point, event, .82f, 1);
    }

    // Reject carried blade replays and the middle of three closely spaced jets.
    void burst(Vec3 point, SoundEvent event, float volume, float pitch) {
        long now = boss.level().getGameTime();
        if (now < nextBurst) return;
        nextBurst = now + 8;
        at(point, event, volume, pitch);
    }
}
