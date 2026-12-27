package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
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
 * Shared Forge boss shell. The combat controller is the server-side owner of
 * encounter timing, phase changes, mechanism windows, and attack geometry.
 */
public abstract class PyrionBossEntity extends PyrionCombatEntity {
    private final ServerBossEvent bossBar;
    private BossCombatController combatController;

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

    /** Each existing registered entity supplies its own real encounter profile. */
    protected abstract BossCombatController.Kind combatKind();

    public final BossCombatController combatController() {
        if (combatController == null) {
            combatController = new BossCombatController(this, combatKind());
        }
        return combatController;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        combatController().tick();
        bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, getHealth() / getMaxHealth())));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float accepted = combatController().incomingDamage(source, amount);
        if (accepted <= 0) {
            return false;
        }
        boolean hurt = super.hurt(source, accepted);
        combatController().afterDamage(source, accepted, hurt);
        if (hurt && !level().isClientSide) {
            bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, getHealth() / getMaxHealth())));
        }
        return hurt;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        combatController().save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        combatController().load(tag);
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
