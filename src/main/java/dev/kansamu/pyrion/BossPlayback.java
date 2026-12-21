package dev.kansamu.pyrion;

import dev.kansamu.boss.BodyMotion;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Mob;

/** Renderer models are shared. Keep contact history with the actor, across render passes. */
final class BossPlayback {
    private static final WeakHashMap<Mob,BodyMotion> PLAYERS=new WeakHashMap<>();

    static synchronized BodyMotion of(Mob actor,int joints,int feet) {
        return PLAYERS.computeIfAbsent(actor,ignored -> new BodyMotion(joints,feet));
    }
}
