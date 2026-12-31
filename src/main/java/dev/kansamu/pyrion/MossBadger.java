package dev.kansamu.pyrion;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.neoforged.neoforge.event.EventHooks;

final class MossBadger extends PathfinderMob {
    private static final int MEAL_INTERVAL = 1600;
    private static final int CHEW_TICKS = 28;
    private static final int GLANCE_TICKS = 16;
    private static final EntityDataAccessor<Long> FED_UNTIL =
            SynchedEntityData.defineId(MossBadger.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> MEAL_POSE =
            SynchedEntityData.defineId(MossBadger.class, EntityDataSerializers.BOOLEAN);
    private UUID feeder;

    MossBadger(EntityType<? extends MossBadger> type, Level world) { super(type, world); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(FED_UNTIL, 0L);
        data.define(MEAL_POSE, false);
    }

    @Override protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, false));
        goalSelector.addGoal(2, new Goal() {
            { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
            @Override public boolean canUse() { return mealAge() < CHEW_TICKS && !isInWater(); }
            @Override public void start() { getNavigation().stop(); }
        });
        goalSelector.addGoal(3, new TemptGoal(this, 1, Ingredient.of(Pyrion.LANTERN_BED.get()), false) {
            @Override public boolean canUse() { return canEat() && super.canUse(); }
        });
        goalSelector.addGoal(4, new AvoidEntityGoal<>(this, Player.class, 4, 1, 1.25, other -> !trusts(other)));
        goalSelector.addGoal(5, new Forage());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, .82));
        goalSelector.addGoal(6, new Goal() {
            { setFlags(EnumSet.of(Flag.LOOK)); }
            @Override public boolean canUse() { return glanceTarget() != null; }
            @Override public void tick() {
                Player player = glanceTarget();
                if (player != null) getLookControl().setLookAt(player, 25, 15);
            }
        });
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    private boolean hungry() { return level().getGameTime() >= entityData.get(FED_UNTIL); }

    private boolean canEat() { return hungry() && getTarget() == null && hurtTime == 0 && isAlive(); }

    // Both sides derive the pose from the same meal, including when tracking starts mid-bite.
    private long mealAge() {
        if (!entityData.get(MEAL_POSE)) return Long.MAX_VALUE;
        return Math.max(0L, level().getGameTime() - entityData.get(FED_UNTIL) + MEAL_INTERVAL);
    }

    private Player glanceTarget() {
        long age = mealAge();
        if (feeder == null || age < CHEW_TICKS || age >= CHEW_TICKS + GLANCE_TICKS
                || getTarget() != null || hurtTime > 0 || isInWater()) return null;
        Player player = level().getPlayerByUUID(feeder);
        return player != null && player.isAlive() && !player.isSpectator() && distanceToSqr(player) <= 16
                && hasLineOfSight(player) ? player : null;
    }

    boolean trusts(LivingEntity other) { return !hungry() && other.getUUID().equals(feeder); }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!stack.is(Pyrion.LANTERN_BED.get().asItem()) || player.isSpectator() || !isAlive()) {
            return super.mobInteract(player, hand);
        }
        if (!canEat()) return InteractionResult.PASS;
        if (!level().isClientSide) {
            stack.consume(1, player);
            eatMeal(player.getUUID());
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void eatMeal(UUID player) {
        feeder = player;
        entityData.set(FED_UNTIL, level().getGameTime() + MEAL_INTERVAL);
        entityData.set(MEAL_POSE, true);
        getNavigation().stop();
        heal(2);
        playSound(PyrionSounds.ANIMAL_FORAGE.get(), .55f, .8f);
    }

    float mealPose(float partial) {
        float age = mealAge() + partial;
        return Math.max(0, Math.min(1, Math.min(age, CHEW_TICKS - age) / 5));
    }

    float chew(float partial) {
        float weight = mealPose(partial);
        return weight == 0 ? 0 : weight * (.38f + .09f * (float) Math.sin((CHEW_TICKS - mealAge() - partial) * .8f));
    }

    @Override public void setLastHurtByMob(LivingEntity attacker) {
        super.setLastHurtByMob(attacker);
        if (attacker != null) {
            feeder = null;
            entityData.set(MEAL_POSE, false);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!hungry()) {
            tag.putLong("FedUntil", entityData.get(FED_UNTIL));
            if (mealAge() < CHEW_TICKS + GLANCE_TICKS) tag.putBoolean("MealPose", true);
            if (feeder != null) tag.putUUID("Feeder", feeder);
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(FED_UNTIL, Math.min(tag.getLong("FedUntil"), level().getGameTime() + MEAL_INTERVAL));
        entityData.set(MEAL_POSE, !hungry() && tag.getBoolean("MealPose"));
        feeder = !hungry() && tag.hasUUID("Feeder") ? tag.getUUID("Feeder") : null;
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (entityData.get(MEAL_POSE) && mealAge() >= CHEW_TICKS + GLANCE_TICKS) {
            entityData.set(MEAL_POSE, false);
        }
        if (getTarget() != null && tickCount - getLastHurtByMobTimestamp() > 200) setTarget(null);
    }

    private final class Forage extends MoveToBlockGoal {
        Forage() { super(MossBadger.this, .85, 9, 3); }

        @Override public boolean canUse() { return canEat() && super.canUse(); }
        @Override public boolean canContinueToUse() { return canEat() && super.canContinueToUse(); }

        @Override protected boolean isValidTarget(LevelReader world, BlockPos ground) {
            return world.hasChunkAt(ground) && world.getBlockState(ground.above()) == GroveCutting.ripe(Pyrion.LANTERN_BED.get());
        }

        @Override public void tick() {
            super.tick();
            if (!isReachedTarget() || !canEat() || !isValidTarget(level(), blockPos)) return;
            if (EventHooks.canEntityGrief(level(), MossBadger.this)) {
                level().setBlockAndUpdate(blockPos.above(), Pyrion.LANTERN_BED.get().defaultBlockState().setValue(GroveCutting.AGE, 1));
            }
            eatMeal(null);
        }
    }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return PyrionSounds.ANIMAL_BADGER.get();
    }

    @Override public int getAmbientSoundInterval() { return 280; }
}
