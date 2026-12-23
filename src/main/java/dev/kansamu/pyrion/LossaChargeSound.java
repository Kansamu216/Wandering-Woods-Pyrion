package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;

/** Stop just this eel's build-up when a player grounds it. */
final class LossaChargeSound extends AbstractTickableSoundInstance {
    private final LossaGuardian boss;

    static void start(LossaGuardian boss) {
        Minecraft.getInstance().getSoundManager().play(new LossaChargeSound(boss));
    }

    private LossaChargeSound(LossaGuardian boss) {
        super(AudioBank.get("boss.eel.charge"), boss.getSoundSource(), SoundInstance.createUnseededRandom());
        this.boss = boss;
        x = boss.getX();
        y = boss.getY(.5);
        z = boss.getZ();
        volume = 1.15f;
    }

    @Override public void tick() {
        if (!boss.isAlive() || boss.isSilent() || boss.move() != LossaGuardian.Move.CHARGE) {
            stop();
            return;
        }
        // Leave space for the rod warning and countdown.
        if (boss.elapsed(0) >= LossaGuardian.Move.CHARGE.ticks - LossaEel.FORK_WARNING) volume = .48f;
    }
}
