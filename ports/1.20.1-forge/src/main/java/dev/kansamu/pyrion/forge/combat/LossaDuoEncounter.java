package dev.kansamu.pyrion.forge.combat;

import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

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

    private LossaDuoEncounter() {
    }

    public static boolean isCandidate(PyrionBossEntity boss) {
        BossCombatController.Kind kind = boss.combatController().kind();
        return kind == BossCombatController.Kind.MARLIN
                || kind == BossCombatController.Kind.GUARDIAN;
    }

    public static void tick(PyrionBossEntity boss) {
        if (!(boss.level() instanceof ServerLevel level) || !isCandidate(boss) || boss.duoComplete()) {
            return;
        }
        PyrionBossEntity partner = resolvePartner(level, boss);
        if (partner == null && boss.duoPartner() == null) {
            partner = discoverPartner(level, boss);
            if (partner != null) {
                bind(boss, partner);
            }
        }
        if (boss.duoDown()) {
            boss.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            boss.getNavigation().stop();
            if (level.getGameTime() >= boss.duoDeadline()) {
                resetAfterTimeout(boss, partner);
            }
            return;
        }
        if (partner != null && partner.duoDown()) {
            boss.combatController().enterDuoEnrage();
        }
    }

    public static float clampIncomingDamage(PyrionBossEntity boss, DamageSource source, float amount) {
        if (!isCandidate(boss) || boss.duoComplete() || boss.duoDown()) {
            return 0.0F;
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        if (boss.duoPartner() == null || !(boss.level() instanceof ServerLevel level)) {
            return amount;
        }
        if (!(source.getEntity() instanceof Player)) {
            return amount;
        }
        if (amount >= boss.getHealth()) {
            return Math.max(0.0F, boss.getHealth() - LOCKED_HEALTH);
        }
        return amount;
    }

    public static void afterDamage(PyrionBossEntity boss, DamageSource source, boolean landed) {
        if (!landed || !isCandidate(boss) || boss.duoComplete()
                || !(source.getEntity() instanceof Player)
                || boss.duoPartner() == null) {
            return;
        }
        // Vanilla armor can reduce the final blow after the controller has
        // clamped it. A small landing band keeps the lock deterministic.
        if (boss.getHealth() <= Math.max(LOCKED_HEALTH + .01F, 4.0F)) {
            enterDown(boss);
        }
    }

    public static void onDeath(PyrionBossEntity boss) {
        if (!(boss.level() instanceof ServerLevel level) || boss.duoComplete()) {
            return;
        }
        PyrionBossEntity partner = resolvePartner(level, boss);
        if (partner != null && partner.duoDown()) {
            boss.setDuoComplete(true);
            partner.setDuoComplete(true);
            partner.discard();
            return;
        }
        if (partner != null && partner.isAlive()) {
            partner.setDuoPartner(null);
            partner.setDuoDeadline(0L);
        }
    }

    private static void enterDown(PyrionBossEntity locked) {
        if (!(locked.level() instanceof ServerLevel level) || locked.duoDown()) {
            return;
        }
        locked.setHealth(LOCKED_HEALTH);
        locked.setDuoDown(true);
        locked.setDuoDeadline(level.getGameTime() + DUO_WINDOW_TICKS);
        PyrionBossEntity partner = resolvePartner(level, locked);
        if (partner != null && partner.isAlive()) {
            partner.combatController().enterDuoEnrage();
        }
    }

    private static void resetAfterTimeout(PyrionBossEntity locked, PyrionBossEntity partner) {
        if (!(locked.level() instanceof ServerLevel level)) {
            return;
        }
        if (partner == null) {
            partner = resolvePartner(level, locked);
        }
        float resetHealth = Math.max(1.0F, locked.getMaxHealth() * .45F);
        locked.setHealth(resetHealth);
        locked.setDuoDown(false);
        locked.setDuoDeadline(0L);
        locked.combatController().clearDuoEnrage();
        if (partner != null && partner.isAlive()) {
            partner.setHealth(Math.max(1.0F, partner.getMaxHealth() * .45F));
            partner.setDuoDown(false);
            partner.setDuoDeadline(0L);
            partner.combatController().clearDuoEnrage();
        }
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
                && partner.isAlive() && isCandidate(partner)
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
                        && sameArena(boss, other));
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private static boolean sameArena(PyrionBossEntity first, PyrionBossEntity second) {
        return first.hasArena() && second.hasArena()
                && first.arenaCenter().equals(second.arenaCenter())
                && first.arenaRadius() == second.arenaRadius();
    }
}
