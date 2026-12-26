package dev.kansamu.pyrion;

import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.Entity;

/** Optional dev trace of committed counters, never a player-facing tip. */
final class BossPressure {
    private static final boolean TRACE = Boolean.getBoolean("pyrion.pressure");

    private BossPressure() {}

    static void note(Entity boss, int playerId, String response, Object move) {
        if (TRACE) LogUtils.getLogger().info("PRESSURE t={} boss={} target={} response={} move={}",
                boss.level().getGameTime(), boss.getId(), playerId, response, move);
    }
}
