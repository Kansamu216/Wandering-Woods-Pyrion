package dev.kansamu.pyrion;

import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A dimension-local frontier. Both sides clip movement, including mounted travel. */
@EventBusSubscriber(modid = Pyrion.ID)
public final class ForestFrontier {
    private static final WeakHashMap<ServerPlayer, Visit> VISITS = new WeakHashMap<>();

    private static final class Visit {
        Vec3 lastInside;
        boolean notified;
    }

    private ForestFrontier() {}

    public static Vec3 limit(Entity entity, Vec3 motion) {
        if (entity.level().dimension() != GroveTravel.WOODS || (motion.x == 0 && motion.z == 0)) return motion;
        if (entity.isSpectator()) return motion;
        if (!(entity instanceof Player) && !(entity.getControllingPassenger() instanceof Player)) return motion;
        return clip(entity.getX(), entity.getZ(), motion);
    }

    static Vec3 clip(double x, double z, Vec3 motion) {
        double nx = x + motion.x, nz = z + motion.z;
        if (RegionMap.interior(nx, nz) >= .35) return motion;
        if (RegionMap.interior(x, z) < .35) return motion;
        // Slide along the free axis. Preserve gravity and never step beyond the terrain collision result.
        if (motion.x != 0 && RegionMap.interior(nx, z) >= .35) return new Vec3(motion.x, motion.y, 0);
        if (motion.z != 0 && RegionMap.interior(x, nz) >= .35) return new Vec3(0, motion.y, motion.z);
        double lo = 0, hi = 1;
        for (int i = 0; i < 12; i++) {
            double t = (lo + hi) / 2;
            if (RegionMap.interior(x + t * motion.x, z + t * motion.z) >= .35) lo = t;
            else hi = t;
        }
        return new Vec3(motion.x * lo, motion.y, motion.z * lo);
    }

    @SubscribeEvent
    public static void visit(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().dimension() != GroveTravel.WOODS || !player.isAlive() || player.isSpectator()) {
            VISITS.remove(player);
            return;
        }
        var visit = VISITS.computeIfAbsent(player, key -> new Visit());
        double distance = RegionMap.interior(player.getX(), player.getZ());
        if (distance > 14) visit.notified = false;
        if (distance <= 1.25 && !visit.notified) {
            player.displayClientMessage(Component.translatable("message.pyrion.frontier"), true);
            visit.notified = true;
        }
        if (distance >= 0) {
            if (distance >= .35) visit.lastInside = player.position();
            return;
        }

        // Teleports and saves made outside the new bounds bypass normal motion.
        var level = player.serverLevel();
        var back = visit.lastInside;
        if (back == null || !level.hasChunkAt(net.minecraft.core.BlockPos.containing(back))
                || !level.noCollision(player, player.getBoundingBox().move(back.subtract(player.position())))) {
            var foot = GroveTravel.surface(level, HighwoodPlan.ARRIVAL);
            if (foot == null) return;
            back = Vec3.atBottomCenterOf(foot);
            player.fallDistance = 0;
        }
        player.stopRiding();
        player.teleportTo(back.x, back.y, back.z);
        player.setDeltaMovement(Vec3.ZERO);
    }
}
