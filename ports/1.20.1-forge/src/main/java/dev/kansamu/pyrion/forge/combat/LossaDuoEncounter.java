package dev.kansamu.pyrion.forge.combat;

import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Forge-side shared encounter state for the two Lossa water bosses.
 *
 * The port keeps the pair relationship on the entities themselves so a world
 * reload cannot silently turn a two-body encounter into two unrelated mobs.
 * A partner is discovered only when both bosses are bound to the same arena.
 */
public final class LossaDuoEncounter {
    public static final int DUO_WINDOW_TICKS = 15 * 20;
    private static final float LOCKED_HEALTH = 1.0F;
    private static final String MISSING_TICKS = "pyrion:lossa_missing_partner_ticks";

    private LossaDuoEncounter() {
    }

    public static boolean isCandidate(PyrionBossEntity boss) {
        BossCombatController.Kind kind = boss.combatController().kind();
        return kind == BossCombatController.Kind.MARLIN
                || kind == BossCombatController.Kind.GUARDIAN;
    }

    public static void tick(PyrionBossEntity boss) {
        if (!(boss.level() instanceof ServerLevel level) || !boss.isAlive()
                || !isCandidate(boss) || boss.duoComplete()) {
            return;
        }
        PyrionBossEntity partner = resolvePartner(level, boss);
        if (partner == null && boss.duoPartner() == null) {
            partner = discoverPartner(level, boss);
            if (partner != null) {
                bind(boss, partner);
            }
        }
        if (partner == null) {
            if (boss.duoPartner() != null) {
                // Adjacent chunks may load separately. Only abandon a broken pair
                // after the whole arena has had five seconds to load its entities.
                var data = boss.getPersistentData();
                int missing = arenaLoaded(level, boss) ? data.getInt(MISSING_TICKS) + 1 : 0;
                data.putInt(MISSING_TICKS, missing);
                if (missing >= 100) boss.discard();
            }
            return;
        }
        boss.getPersistentData().remove(MISSING_TICKS);
        if (resetIfExpired(level, boss, partner)) return;
        if (boss.duoDown()) {
            boss.setHealth(LOCKED_HEALTH);
            boss.setDeltaMovement(Vec3.ZERO);
            boss.getNavigation().stop();
        } else if (partner.duoDown()) {
            boss.combatController().enterDuoEnrage();
        }
    }

    public static float clampIncomingDamage(PyrionBossEntity boss, DamageSource source, float amount) {
        if (!isCandidate(boss) || boss.duoComplete()) {
            return amount;
        }
        if (boss.duoDown()) {
            return 0.0F;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        if (boss.duoPartner() == null || !(boss.level() instanceof ServerLevel level)) {
            return amount;
        }
        PyrionBossEntity partner = resolvePartner(level, boss);
        if (partner == null || resetIfExpired(level, boss, partner)
                || !(source.getEntity() instanceof Player)) {
            return 0.0F;
        }
        // Only the first fish is protected. The survivor must reach vanilla die().
        return partner.duoDown() ? amount : Math.min(amount, Math.max(0.0F, boss.getHealth() - LOCKED_HEALTH));
    }

    public static void afterDamage(PyrionBossEntity boss, DamageSource source, boolean landed) {
        if (!landed || !isCandidate(boss) || boss.duoPartner() == null
                || !(boss.level() instanceof ServerLevel level)) {
            return;
        }
        PyrionBossEntity partner = resolvePartner(level, boss);
        if (partner == null) return;
        if (boss.duoComplete() && !boss.isAlive() && partner.duoDown()) {
            // onDeath runs before Forge drops. Here the original killing source
            // is available to settle the locked fish's normal loot as well.
            partner.setDuoDown(false);
            if (source.getEntity() instanceof Player player) partner.setLastHurtByPlayer(player);
            partner.setHealth(0.0F);
            partner.die(source);
            return;
        }
        if (!boss.isAlive() || boss.duoComplete() || partner.duoDown()
                || !(source.getEntity() instanceof Player)) return;
        // Vanilla armor can reduce the final blow after the controller has
        // clamped it. A small landing band keeps the lock deterministic.
        if (boss.getHealth() <= Math.max(LOCKED_HEALTH + .01F, 4.0F)) {
            enterDown(boss, partner, level);
        }
    }

    public static void onDeath(PyrionBossEntity boss) {
        if (!(boss.level() instanceof ServerLevel level) || boss.duoComplete()) {
            return;
        }
        PyrionBossEntity partner = resolvePartner(level, boss);
        if (partner != null && partner.duoDown() && level.getGameTime() < partner.duoDeadline()) {
            boss.setDuoComplete(true);
            partner.setDuoComplete(true);
            boss.setDuoDeadline(0L);
            partner.setDuoDeadline(0L);
            return;
        }
        if (partner != null && partner.isAlive()) {
            partner.setDuoPartner(null);
            partner.setDuoDown(false);
            partner.setDuoDeadline(0L);
            partner.combatController().clearDuoEnrage();
        }
    }

    private static void enterDown(PyrionBossEntity locked, PyrionBossEntity partner, ServerLevel level) {
        locked.setHealth(LOCKED_HEALTH);
        locked.setDeltaMovement(Vec3.ZERO);
        locked.getNavigation().stop();
        locked.setDuoDown(true);
        locked.setDuoDeadline(level.getGameTime() + DUO_WINDOW_TICKS);
        partner.setDuoDeadline(locked.duoDeadline());
        partner.combatController().enterDuoEnrage();
    }

    private static boolean resetIfExpired(ServerLevel level, PyrionBossEntity boss, PyrionBossEntity partner) {
        if (!boss.duoDown() && !partner.duoDown()) return false;
        PyrionBossEntity locked = boss.duoDown() ? boss : partner;
        if (boss.duoDown() != partner.duoDown() && level.getGameTime() < locked.duoDeadline()) {
            return false;
        }
        // Also recover old saves where both members were locked.
        for (PyrionBossEntity member : List.of(boss, partner)) {
            if (member.duoDown()) member.setHealth(member.getMaxHealth());
            member.setDuoDown(false);
            member.setDuoDeadline(0L);
            member.combatController().clearDuoEnrage();
        }
        return true;
    }

    private static boolean arenaLoaded(ServerLevel level, PyrionBossEntity boss) {
        var center = boss.arenaCenter();
        int radius = boss.arenaRadius();
        for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++) {
            for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++) {
                if (!level.hasChunk(x, z) || !level.areEntitiesLoaded(ChunkPos.asLong(x, z))) return false;
            }
        }
        return true;
    }

    private static void bind(PyrionBossEntity first, PyrionBossEntity second) {
        first.setDuoPartner(second.getUUID());
        second.setDuoPartner(first.getUUID());
        first.setDuoDeadline(0L);
        second.setDuoDeadline(0L);
    }

    private static PyrionBossEntity resolvePartner(ServerLevel level, PyrionBossEntity boss) {
        UUID partnerId = boss.duoPartner();
        if (partnerId == null) {
            return null;
        }
        if (level.getEntity(partnerId) instanceof PyrionBossEntity partner
                && partner != boss && partner.isAlive() && isCandidate(partner)
                && boss.getUUID().equals(partner.duoPartner())
                && sameArena(boss, partner)) {
            return partner;
        }
        return null;
    }

    private static PyrionBossEntity discoverPartner(ServerLevel level, PyrionBossEntity boss) {
        if (!boss.hasArena()) {
            return null;
        }
        AABB search = boss.getBoundingBox().inflate(24.0D);
        List<PyrionBossEntity> candidates = level.getEntitiesOfClass(
                PyrionBossEntity.class,
                search,
                other -> other != boss && other.isAlive() && isCandidate(other)
                        && other.duoPartner() == null && !other.duoComplete()
                        && sameArena(boss, other));
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private static boolean sameArena(PyrionBossEntity first, PyrionBossEntity second) {
        return first.hasArena() && second.hasArena()
                && first.arenaCenter().equals(second.arenaCenter())
                && first.arenaRadius() == second.arenaRadius();
    }
}
