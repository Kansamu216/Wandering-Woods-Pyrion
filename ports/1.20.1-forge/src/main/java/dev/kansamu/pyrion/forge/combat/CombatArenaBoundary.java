package dev.kansamu.pyrion.forge.combat;

import dev.kansamu.pyrion.forge.entity.PyrionCombatEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side boundary guard for the first playable encounter slice.
 *
 * Bosses still use their own arena data for movement and target selection. This
 * event closes the other direction, preventing a boss from damaging a player
 * after that player has left the encounter volume.
 */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CombatArenaBoundary {
    private static final int ARENA_LOOKUP_RADIUS = 512;

    private CombatArenaBoundary() {
    }

    /**
     * Blocks ordinary hostile mobs from entering any currently active Forge
     * combat arena. The registered Pyrion combat entities are the source of
     * truth for active arena volumes, so no separate world marker is needed.
     */
    @SubscribeEvent
    public static void finalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        Mob mob = event.getEntity();
        if (isOrdinaryHostile(mob) && activeArenaAt(event.getLevel(), mob.getPosition(1.0F)) != null) {
            event.setSpawnCancelled(true);
        }
    }

    @SubscribeEvent
    public static void incomingDamage(LivingHurtEvent event) {
        if (blocksDamage(event.getEntity(), event.getSource())
                || event.getSource().getEntity() instanceof PyrionCombatEntity attacker
                && !attacker.canDamageFromArena(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /**
     * Clears hostile targets on every living tick and evicts ordinary hostile
     * mobs that were already present when a challenge started or a chunk was
     * loaded. Bosses and tamed animals never enter this path.
     */
    @SubscribeEvent
    public static void livingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob)
                || !(mob.level() instanceof ServerLevel level)
                || !isOrdinaryHostile(mob)) {
            return;
        }

        if (mob.getTarget() instanceof Player player && isProtectedPlayer(player)) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }

        PyrionCombatEntity arenaOwner = activeArenaAt(level, mob.getPosition(1.0F));
        if (arenaOwner != null) {
            CombatArena.evict(level, mob, arenaOwner);
        }
    }

    /** Package-independent contract used by GameTests and by the Forge event handler. */
    public static boolean blocksDamage(Entity victim, net.minecraft.world.damagesource.DamageSource source) {
        if (!(victim instanceof Player player) || !isProtectedPlayer(player)) {
            return false;
        }
        return ordinaryHostileAttacker(source) != null;
    }

    /** Exposed for deterministic GameTests without constructing a full spawn loop. */
    public static boolean shouldBlockSpawn(ServerLevelAccessor level, Mob mob) {
        return isOrdinaryHostile(mob) && activeArenaAt(level, mob.getPosition(1.0F)) != null;
    }

    public static boolean isOrdinaryHostile(Entity entity) {
        return entity instanceof Mob mob
                && mob instanceof Enemy
                && !(mob instanceof PyrionCombatEntity)
                && !(mob instanceof TamableAnimal tame && tame.isTame());
    }

    private static boolean isProtectedPlayer(Player player) {
        return player.level() instanceof ServerLevel level
                && activeArenaAt(level, player) != null;
    }

    private static Entity ordinaryHostileAttacker(net.minecraft.world.damagesource.DamageSource source) {
        Entity direct = source.getDirectEntity();
        Entity owner = source.getEntity();
        if (isOrdinaryHostile(owner)) {
            return owner;
        }
        if (isOrdinaryHostile(direct)) {
            return direct;
        }
        if (direct instanceof Projectile projectile && isOrdinaryHostile(projectile.getOwner())) {
            return projectile.getOwner();
        }
        return null;
    }

    private static PyrionCombatEntity activeArenaAt(ServerLevelAccessor level, net.minecraft.world.phys.Vec3 position) {
        return activeArenaAt(level, position, null);
    }

    private static PyrionCombatEntity activeArenaAt(ServerLevelAccessor level, Entity entity) {
        return activeArenaAt(level, entity.getPosition(1.0F), entity);
    }

    private static PyrionCombatEntity activeArenaAt(
            ServerLevelAccessor level,
            net.minecraft.world.phys.Vec3 position,
            Entity entity) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        AABB search = new AABB(position, position).inflate(ARENA_LOOKUP_RADIUS, 256.0D, ARENA_LOOKUP_RADIUS);
        for (PyrionCombatEntity arenaOwner : serverLevel.getEntitiesOfClass(
                PyrionCombatEntity.class, search, owner -> owner.isAlive() && owner.hasArena())) {
            if (entity != null ? CombatArena.contains(arenaOwner, entity)
                    : CombatArena.contains(arenaOwner, position)) {
                return arenaOwner;
            }
        }
        return null;
    }

}
