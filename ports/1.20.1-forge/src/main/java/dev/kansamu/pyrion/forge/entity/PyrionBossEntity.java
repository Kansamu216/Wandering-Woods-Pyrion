package dev.kansamu.pyrion.forge.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Minimal boss shell shared by the five first Forge encounter types.
 *
 * The shell supplies a boss bar, arena-safe target handling, a readable attack
 * cadence and a single deterministic special pulse. Individual bosses override
 * the pulse shape and timing.
 */
public abstract class PyrionBossEntity extends PyrionCombatEntity {
    private final ServerBossEvent bossBar;
    private int specialCooldown;

    protected PyrionBossEntity(EntityType<? extends PyrionBossEntity> type, Level level, String title) {
        super(type, level);
        bossBar = new ServerBossEvent(
                Component.literal(title),
                BossEvent.BossBarColor.BLUE,
                BossEvent.BossBarOverlay.PROGRESS);
        bossBar.setDarkenScreen(false);
        xpReward = 35;
    }

    public static AttributeSupplier.Builder baseAttributes(double health, double attack, double speed) {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, attack)
                .add(Attributes.ARMOR, 4.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.75D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.MOVEMENT_SPEED, speed);
    }

    protected int specialInterval() {
        return 45;
    }

    protected float specialRange() {
        return 4.5F;
    }

    protected float specialDamage() {
        return 6.0F;
    }

    protected float specialKnockback() {
        return 0.35F;
    }

    protected boolean specialHits(Player player) {
        return distanceToSqr(player) <= specialRange() * specialRange()
                && hasLineOfSight(player)
                && validCombatTarget(player);
    }

    protected void specialAttack() {
        for (Player player : level().players()) {
            if (specialHits(player)) {
                player.hurt(damageSources().mobAttack(this), specialDamage());
                player.knockback(
                        specialKnockback(),
                        getX() - player.getX(),
                        getZ() - player.getZ());
            }
        }
    }

    protected void onSpecialAttack() {
        specialAttack();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, getHealth() / getMaxHealth())));
        if (specialCooldown > 0) {
            specialCooldown--;
        } else if (getTarget() instanceof Player player && validCombatTarget(player)) {
            onSpecialAttack();
            specialCooldown = Math.max(1, specialInterval());
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && level().isClientSide == false) {
            bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, getHealth() / getMaxHealth())));
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        bossBar.removeAllPlayers();
        super.die(source);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }
}
