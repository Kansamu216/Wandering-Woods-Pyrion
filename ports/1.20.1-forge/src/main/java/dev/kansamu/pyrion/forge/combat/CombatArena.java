package dev.kansamu.pyrion.forge.combat;

import dev.kansamu.pyrion.forge.entity.PyrionCombatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

    /**
     * Tests a point against the arena stored by a Forge combat entity. Keeping
     * this overload here lets event handlers use the same geometry as the
     * entity's own participant checks without exposing more mutable state.
     */
    public static boolean contains(PyrionCombatEntity arenaOwner, Entity entity) {
        if (entity instanceof Player player) {
            return arenaOwner.hasArena() && arenaOwner.isInsideArena(player);
        }
        return contains(arenaOwner, entity.position());
    }

    public static boolean contains(PyrionCombatEntity arenaOwner, Vec3 position) {
        if (!arenaOwner.hasArena()) {
            return false;
        }
        // The entity exposes the horizontal arena contract. The vertical
        // range is deliberately checked through the participant API for
        // players and by the broad combat volume for ordinary mobs.
        double dx = position.x - (arenaOwner.arenaCenter().getX() + 0.5D);
        double dz = position.z - (arenaOwner.arenaCenter().getZ() + 0.5D);
        return dx * dx + dz * dz <= arenaOwner.arenaRadius() * (double) arenaOwner.arenaRadius();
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

    /**
     * Moves an ordinary mob to the first safe loaded position outside the
     * arena. It never loads chunks and never removes the mob if no destination
     * is currently available, so a later tick can retry safely.
     */
    public static boolean evict(ServerLevel level, Mob mob, PyrionCombatEntity arenaOwner) {
        if (!contains(arenaOwner, mob)) {
            return false;
        }

        BlockPos origin = mob.blockPosition();
        double centerX = arenaOwner.arenaCenter().getX() + 0.5D;
        double centerZ = arenaOwner.arenaCenter().getZ() + 0.5D;
        int firstRadius = Math.max(2, arenaOwner.arenaRadius() + 2);
        for (int radius = firstRadius; radius <= 64; radius += 2) {
            for (int sample = 0; sample < 16; sample++) {
                double angle = sample * Math.PI / 8.0D;
                BlockPos column = origin.offset(
                        (int) Math.round(centerX + Math.sin(angle) * radius - origin.getX()),
                        0,
                        (int) Math.round(centerZ + Math.cos(angle) * radius - origin.getZ()));
                if (!level.hasChunkAt(column)) {
                    continue;
                }
                for (int yOffset = -2; yOffset <= 2; yOffset++) {
                    BlockPos destinationBlock = column.offset(0, yOffset, 0);
                    Vec3 destination = Vec3.atBottomCenterOf(destinationBlock);
                    if (contains(arenaOwner, destination) || !safeDestination(level, mob, destinationBlock)) {
                        continue;
                    }
                    if (!level.noCollision(mob, mob.getBoundingBox().move(destination.subtract(mob.position())))) {
                        continue;
                    }
                    mob.getNavigation().stop();
                    mob.setDeltaMovement(Vec3.ZERO);
                    mob.teleportTo(destination.x, destination.y, destination.z);
                    mob.resetFallDistance();
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean safeDestination(ServerLevel level, Mob mob, BlockPos destination) {
        if (mob.isInWater()) {
            return !level.getFluidState(destination).isEmpty();
        }
        return level.getFluidState(destination).isEmpty()
                && level.getBlockState(destination.below()).entityCanStandOn(level, destination.below(), mob);
    }
}
