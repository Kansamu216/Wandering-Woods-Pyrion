package dev.kansamu.pyrion.forge.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Small loader-specific arena primitive used by the first Forge combat slice.
 *
 * The full encounter system will eventually provide named arenas and phase
 * transitions. The port keeps the geometry data local to the encounter so a
 * boss can be summoned and tested without a world-generation dependency.
 */
public final class CombatArena {
    private CombatArena() {
    }

    public static boolean contains(BlockPos center, int radius, int minY, int maxY, Vec3 position) {
        double dx = position.x - (center.getX() + 0.5D);
        double dz = position.z - (center.getZ() + 0.5D);
        return dx * dx + dz * dz <= radius * (double) radius
                && position.y >= minY
                && position.y <= maxY;
    }

    public static boolean contains(BlockPos center, int radius, int minY, int maxY, Entity entity) {
        return contains(center, radius, minY, maxY, entity.position());
    }

    public static Vec3 clamp(BlockPos center, int radius, int minY, int maxY, Vec3 position) {
        double centerX = center.getX() + 0.5D;
        double centerZ = center.getZ() + 0.5D;
        double dx = position.x - centerX;
        double dz = position.z - centerZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        double limit = Math.max(0.0D, radius - 0.75D);
        if (distance > limit && distance > 0.0001D) {
            double scale = limit / distance;
            dx *= scale;
            dz *= scale;
        }
        double y = Math.max(minY, Math.min(maxY, position.y));
        return new Vec3(centerX + dx, y, centerZ + dz);
    }

    public static void keepInside(Mob mob, BlockPos center, int radius, int minY, int maxY) {
        Vec3 position = mob.position();
        if (contains(center, radius, minY, maxY, position)) {
            return;
        }
        Vec3 clamped = clamp(center, radius, minY, maxY, position);
        mob.teleportTo(clamped.x, clamped.y, clamped.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.getNavigation().stop();
    }

    public static boolean validParticipant(Player player, BlockPos center, int radius, int minY, int maxY) {
        return player.isAlive()
                && !player.isSpectator()
                && contains(center, radius, minY, maxY, player);
    }
}
