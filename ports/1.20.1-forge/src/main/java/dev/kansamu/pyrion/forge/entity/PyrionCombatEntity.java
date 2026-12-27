package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.combat.CombatArena;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Common Forge 1.20.1 combat entity.
 *
 * It deliberately contains only Minecraft-side responsibilities. Boss-specific
 * timing and attack patterns live in subclasses so the port can later connect
 * to the shared combat module without changing registry or arena semantics.
 */
public abstract class PyrionCombatEntity extends PathfinderMob {
    private static final String ARENA_BOUND = "PyrionArenaBound";
    private static final String ARENA_CENTER = "PyrionArenaCenter";
    private static final String ARENA_RADIUS = "PyrionArenaRadius";
    private static final String ARENA_MIN_Y = "PyrionArenaMinY";
    private static final String ARENA_MAX_Y = "PyrionArenaMaxY";

    private BlockPos arenaCenter = BlockPos.ZERO;
    private int arenaRadius = 16;
    private int arenaMinY = -64;
    private int arenaMaxY = 320;
    private boolean arenaBound;

    protected PyrionCombatEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        // Boss movement is owned by BossCombatController. A generic stroll
        // goal would compete with attack trajectories and cause visible drift.
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public final void setArena(BlockPos center, int radius, int minY, int maxY) {
        arenaCenter = center.immutable();
        arenaRadius = Math.max(2, radius);
        arenaMinY = Math.min(minY, maxY);
        arenaMaxY = Math.max(minY, maxY);
        arenaBound = true;
    }

    public final boolean hasArena() {
        return arenaBound;
    }

    public final BlockPos arenaCenter() {
        return arenaCenter;
    }

    public final int arenaRadius() {
        return arenaRadius;
    }

    public final boolean isInsideArena(Player player) {
        return !arenaBound || CombatArena.validParticipant(
                player, arenaCenter, arenaRadius, arenaMinY, arenaMaxY);
    }

    public final boolean canDamageFromArena(net.minecraft.world.entity.Entity target) {
        if (!arenaBound || !(target instanceof Player player)) {
            return true;
        }
        return isInsideArena(player);
    }

    protected final boolean validCombatTarget(Player player) {
        return isInsideArena(player) && player.isAlive() && !player.isSpectator();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && arenaBound) {
            CombatArena.keepInside(this, arenaCenter, arenaRadius, arenaMinY, arenaMaxY);
            if (getTarget() instanceof Player player && !validCombatTarget(player)) {
                setTarget(null);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Player player = source.getEntity() instanceof Player attacking
                ? attacking
                : source.getDirectEntity() instanceof Player attacking ? attacking : null;
        if (player != null && !isInsideArena(player)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(ARENA_BOUND, arenaBound);
        if (arenaBound) {
            tag.putLong(ARENA_CENTER, arenaCenter.asLong());
            tag.putInt(ARENA_RADIUS, arenaRadius);
            tag.putInt(ARENA_MIN_Y, arenaMinY);
            tag.putInt(ARENA_MAX_Y, arenaMaxY);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arenaBound = tag.getBoolean(ARENA_BOUND);
        if (arenaBound) {
            arenaCenter = BlockPos.of(tag.getLong(ARENA_CENTER));
            arenaRadius = Math.max(2, tag.getInt(ARENA_RADIUS));
            arenaMinY = tag.contains(ARENA_MIN_Y) ? tag.getInt(ARENA_MIN_Y) : -64;
            arenaMaxY = tag.contains(ARENA_MAX_Y) ? tag.getInt(ARENA_MAX_Y) : 320;
        }
    }
}
