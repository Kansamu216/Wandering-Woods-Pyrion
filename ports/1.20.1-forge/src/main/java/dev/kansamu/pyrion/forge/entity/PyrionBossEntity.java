package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import dev.kansamu.pyrion.forge.combat.LossaDuoEncounter;

import java.util.UUID;

/**
 * Shared Forge boss shell. The combat controller is the server-side owner of
 * encounter timing, phase changes, mechanism windows, and attack geometry.
 */
public abstract class PyrionBossEntity extends PyrionCombatEntity {
    private static final EntityDataAccessor<Integer> CLIENT_MOVE =
            SynchedEntityData.defineId(PyrionBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CLIENT_MOVE_AGE =
            SynchedEntityData.defineId(PyrionBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CLIENT_PHASE =
            SynchedEntityData.defineId(PyrionBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CLIENT_MECHANISM =
            SynchedEntityData.defineId(PyrionBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> CLIENT_SHIELD =
            SynchedEntityData.defineId(PyrionBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> CLIENT_ENRAGED =
            SynchedEntityData.defineId(PyrionBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CLIENT_DUO_DOWN =
            SynchedEntityData.defineId(PyrionBossEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String DUO_PARTNER = "PyrionDuoPartner";
    private static final String DUO_DOWN = "PyrionDuoDown";
    private static final String DUO_DEADLINE = "PyrionDuoDeadline";
    private static final String DUO_COMPLETE = "PyrionDuoComplete";
    private final ServerBossEvent bossBar;
    private BossCombatController combatController;
    private UUID duoPartner;
    private boolean duoDown;
    private long duoDeadline;
    private boolean duoComplete;

    protected PyrionBossEntity(EntityType<? extends PyrionBossEntity> type, Level level, String title) {
        super(type, level);
        bossBar = new ServerBossEvent(
                Component.literal(title),
                BossEvent.BossBarColor.BLUE,
                BossEvent.BossBarOverlay.PROGRESS);
        bossBar.setDarkenScreen(false);
        xpReward = 35;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CLIENT_MOVE, BossCombatController.Move.IDLE.ordinal());
        entityData.define(CLIENT_MOVE_AGE, 0);
        entityData.define(CLIENT_PHASE, 0);
        entityData.define(CLIENT_MECHANISM, 0);
        entityData.define(CLIENT_SHIELD, 0.0F);
        entityData.define(CLIENT_ENRAGED, false);
        entityData.define(CLIENT_DUO_DOWN, false);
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

    /** State consumed by the client model and renderer. The server remains the owner. */
    public final BossCombatController.Move clientMove() {
        int ordinal = Math.max(0, Math.min(BossCombatController.Move.values().length - 1,
                entityData.get(CLIENT_MOVE)));
        return BossCombatController.Move.values()[ordinal];
    }

    public final int clientMoveAge() {
        return entityData.get(CLIENT_MOVE_AGE);
    }

    public final int clientPhase() {
        return entityData.get(CLIENT_PHASE);
    }

    public final int clientMechanismProgress() {
        return entityData.get(CLIENT_MECHANISM);
    }

    public final float clientShield() {
        return entityData.get(CLIENT_SHIELD);
    }

    public final boolean clientEnraged() {
        return entityData.get(CLIENT_ENRAGED);
    }

    public final boolean clientDuoDown() {
        return entityData.get(CLIENT_DUO_DOWN);
    }

    private void publishClientCombatState() {
        BossCombatController controller = combatController();
        entityData.set(CLIENT_MOVE, controller.move().ordinal());
        entityData.set(CLIENT_MOVE_AGE, controller.moveAge());
        entityData.set(CLIENT_PHASE, controller.phase());
        entityData.set(CLIENT_MECHANISM, controller.mechanismProgress());
        entityData.set(CLIENT_SHIELD, controller.shield());
        entityData.set(CLIENT_ENRAGED, controller.enraged());
        entityData.set(CLIENT_DUO_DOWN, duoDown);
    }

    public final UUID duoPartner() {
        return duoPartner;
    }

    public final void setDuoPartner(UUID partner) {
        duoPartner = partner;
    }

    public final boolean duoDown() {
        return duoDown;
    }

    public final void setDuoDown(boolean down) {
        duoDown = down;
    }

    public final long duoDeadline() {
        return duoDeadline;
    }

    public final void setDuoDeadline(long deadline) {
        duoDeadline = Math.max(0L, deadline);
    }

    public final boolean duoComplete() {
        return duoComplete;
    }

    public final void setDuoComplete(boolean complete) {
        duoComplete = complete;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        LossaDuoEncounter.tick(this);
        if (duoDown) {
            bossBar.setProgress(1.0F / Math.max(1.0F, getMaxHealth()));
            publishClientCombatState();
            return;
        }
        combatController().tick();
        publishClientCombatState();
        bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, getHealth() / getMaxHealth())));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (duoDown) {
            return false;
        }
        float accepted = combatController().incomingDamage(source, amount);
        accepted = LossaDuoEncounter.clampIncomingDamage(this, source, accepted);
        if (accepted <= 0) {
            return false;
        }
        boolean hurt = super.hurt(source, accepted);
        combatController().afterDamage(source, accepted, hurt);
        LossaDuoEncounter.afterDamage(this, source, hurt);
        if (hurt && !level().isClientSide) {
            bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, getHealth() / getMaxHealth())));
        }
        return hurt;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        combatController().save(tag);
        if (duoPartner != null) {
            tag.putUUID(DUO_PARTNER, duoPartner);
        }
        tag.putBoolean(DUO_DOWN, duoDown);
        tag.putLong(DUO_DEADLINE, duoDeadline);
        tag.putBoolean(DUO_COMPLETE, duoComplete);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        combatController().load(tag);
        duoPartner = tag.hasUUID(DUO_PARTNER) ? tag.getUUID(DUO_PARTNER) : null;
        duoDown = tag.getBoolean(DUO_DOWN);
        duoDeadline = Math.max(0L, tag.getLong(DUO_DEADLINE));
        duoComplete = tag.getBoolean(DUO_COMPLETE);
    }

    public final void creditLinkedKill(Player player) {
        setLastHurtByPlayer(player);
        // The 1.20.1 setter uses tickCount, which can be zero on the spawn tick.
        lastHurtByPlayerTime = 100;
    }

    @Override
    public void die(DamageSource source) {
        LossaDuoEncounter.onDeath(this);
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
