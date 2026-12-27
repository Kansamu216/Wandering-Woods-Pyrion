package dev.kansamu.pyrion.forge.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Forge 1.20.1 vertical slice for the mainline's trenchjaw predator.
 *
 * The entity keeps a small water home, waits for an immersed player, telegraphs
 * a short bite charge, then returns to a patrol loop. The implementation stays
 * loader-local so the mainline's full Lossa encounter controller can be ported
 * later without changing the registered entity id.
 */
public final class TrenchjawEntity extends WaterAnimal implements Enemy {
    public static final int ATTACK_IDLE = 0;
    public static final int ATTACK_WINDUP = 1;
    public static final int ATTACK_LUNGE = 2;

    private static final EntityDataAccessor<Integer> CLIENT_ATTACK_STATE =
            SynchedEntityData.defineId(TrenchjawEntity.class, EntityDataSerializers.INT);
    private static final String HOME = "PyrionTrenchjawHome";
    private static final String READY_AT = "PyrionTrenchjawReadyAt";
    private static final String STRIKE_AT = "PyrionTrenchjawStrikeAt";

    private BlockPos home;
    private int readyAt;
    private int strikeAt;
    private Vec3 lunge = Vec3.ZERO;
    private LivingEntity huntTarget;

    public TrenchjawEntity(EntityType<? extends TrenchjawEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CLIENT_ATTACK_STATE, ATTACK_IDLE);
    }

    public int clientAttackState() {
        return entityData.get(CLIENT_ATTACK_STATE);
    }

    public static AttributeSupplier attributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, 12.0D)
                .add(Attributes.ATTACK_DAMAGE, 3.0D)
                .add(Attributes.FOLLOW_RANGE, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .build();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    public void setHome(BlockPos home) {
        this.home = home.immutable();
    }

    public BlockPos home() {
        return home == null ? blockPosition() : home;
    }

    /** Seeds the encounter state for scripted trials and keeps it independent
     * from vanilla target-goal cleanup of mock players. */
    public void setEncounterTarget(LivingEntity target) {
        huntTarget = target;
        setTarget(target);
        setAggressive(true);
        strikeAt = tickCount + 13;
        if (!level().isClientSide) {
            entityData.set(CLIENT_ATTACK_STATE, ATTACK_WINDUP);
        }
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }

    @Override
    public void travel(Vec3 input) {
        if (!isEffectiveAi() || !isInWater()) {
            super.travel(input);
            return;
        }
        if (home == null) {
            home = blockPosition();
        }

        Vec3 centre = Vec3.atCenterOf(home);
        LivingEntity target = huntTarget != null && validTarget(huntTarget) ? huntTarget : null;
        if (target == null && tickCount >= readyAt) {
            target = nearestTarget(centre);
            if (target != null) {
                huntTarget = target;
                setTarget(target);
                setAggressive(true);
                strikeAt = tickCount + 13;
            }
        }

        if (target != null && canBite(target, centre)) {
            Vec3 targetPoint = target.getBoundingBox().getCenter();
            if (tickCount < strikeAt) {
                moveWater(targetPoint, 0.025D);
                return;
            }
            if (tickCount == strikeAt) {
                lunge = targetPoint.subtract(position()).normalize().scale(0.39D);
                if (!level().isClientSide) {
                    entityData.set(CLIENT_ATTACK_STATE, ATTACK_LUNGE);
                }
            }
            if (distanceToSqr(target) < 4.0D) {
                if (!level().isClientSide) {
                    float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
                    if (!target.hurt(level().damageSources().mobAttack(this), damage)) {
                        doHurtTarget(target);
                    }
                }
                playSound(net.minecraft.sounds.SoundEvents.DOLPHIN_ATTACK, .65F, 1.25F);
                clearHunt();
                return;
            }
            if (tickCount < strikeAt + 15 && !horizontalCollision) {
                moveWater(position().add(lunge), lunge.length());
                return;
            }
            clearHunt();
        } else if (huntTarget != null) {
            clearHunt();
        }

        double time = (tickCount + getId()) * 0.046D;
        Vec3 patrol = centre.add(2.2D * Math.cos(time), Math.sin(time * .7D), 2.2D * Math.sin(time));
        moveWater(patrol, .16D);
    }

    private Player nearestTarget(Vec3 centre) {
        Player nearest = null;
        double nearestDistance = 64.0D;
        for (Player player : level().players()) {
            if (!canBite(player, centre)) {
                continue;
            }
            double distance = distanceToSqr(player);
            if (distance < nearestDistance) {
                nearest = player;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private boolean validTarget(LivingEntity target) {
        return target.isAlive()
                && !target.isSpectator()
                && (!(target instanceof Player player) || !player.isCreative());
    }

    private boolean canBite(LivingEntity target, Vec3 centre) {
        return validTarget(target)
                && (target.isInWater() || huntTarget == target)
                && distanceToSqr(target) < 64.0D
                && distanceToSqr(centre) < 64.0D
                && hasLineOfSight(target);
    }

    private void clearHunt() {
        setTarget(null);
        setAggressive(false);
        huntTarget = null;
        readyAt = tickCount + 65;
        strikeAt = 0;
        lunge = Vec3.ZERO;
        if (!level().isClientSide) {
            entityData.set(CLIENT_ATTACK_STATE, ATTACK_IDLE);
        }
    }

    private void moveWater(Vec3 goal, double speed) {
        Vec3 delta = goal.subtract(position());
        double distance = Math.max(.01D, delta.length());
        Vec3 step = delta.scale(Math.min(.12D, speed / distance));
        BlockPos ahead = BlockPos.containing(position().add(step.scale(3.0D)));
        if (!level().hasChunkAt(ahead) || !level().isWaterAt(ahead) || horizontalCollision || verticalCollision) {
            step = Vec3.atCenterOf(home()).subtract(position()).normalize().scale(.09D);
        }
        setDeltaMovement(step);
        move(MoverType.SELF, step);
        if (step.horizontalDistanceSqr() > .00001D) {
            float yaw = (float) (Math.atan2(-step.x, step.z) * Mth.RAD_TO_DEG);
            setYRot(Mth.approachDegrees(getYRot(), yaw, 19.0F));
            setYHeadRot(getYRot());
            setXRot((float) (-Math.atan2(step.y, step.horizontalDistance()) * Mth.RAD_TO_DEG));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) {
            tag.putLong(HOME, home.asLong());
        }
        tag.putInt(READY_AT, readyAt);
        tag.putInt(STRIKE_AT, strikeAt);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = tag.contains(HOME) ? BlockPos.of(tag.getLong(HOME)) : null;
        readyAt = tag.getInt(READY_AT);
        strikeAt = tag.getInt(STRIKE_AT);
    }
}
