package dev.kansamu.pyrion;

import java.util.UUID;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.LivingEntity;

/** The HUD can resolve the exact mob, including renamed bosses, from the normal boss event. */
final class EncounterBar extends ServerBossEvent {
    private final LivingEntity owner;

    EncounterBar(LivingEntity owner, BossBarColor color) {
        super(owner.getName(), color, BossBarOverlay.PROGRESS);
        this.owner = owner;
    }

    @Override public UUID getId() {
        // The saved UUID is restored after the mob's constructor runs.
        return owner.getUUID();
    }
}
