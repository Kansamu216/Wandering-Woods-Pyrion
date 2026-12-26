package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class CanopyGlider extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> SPREAD = SynchedEntityData.defineId(CanopyGlider.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FRUIT = SynchedEntityData.defineId(CanopyGlider.class, EntityDataSerializers.BOOLEAN);
    private BlockPos landing;
    private int flight, rest = 45;

    CanopyGlider(EntityType<? extends CanopyGlider> type, Level world) { super(type, world); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(SPREAD, false);
        data.define(FRUIT, false);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, .75) {
            @Override public boolean canUse() {
                return landing == null && !branch(level().getBlockState(blockPosition().below())) && super.canUse();
            }
        });
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    boolean spread() { return entityData.get(SPREAD); }
    boolean carrying() { return entityData.get(FRUIT); }
    @Override public boolean causeFallDamage(float distance, float factor, net.minecraft.world.damagesource.DamageSource source) { return false; }

    static boolean branch(BlockState state) {
        return Driftfruit.host(state) || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS);
    }

    private boolean perch(BlockPos feet) {
        return level().isLoaded(feet) && level().isEmptyBlock(feet) && branch(level().getBlockState(feet.below()));
    }

    private boolean clearGlide(BlockPos end) {
        var delta = Vec3.atBottomCenterOf(end).subtract(position());
        int steps = (int)Math.ceil(delta.horizontalDistance() * 2);
        for (int i = 1; i < steps; i++) {
            double progress = i / (double)steps;
            var point = position().add(delta.scale(progress)).add(0, Math.sin(progress * Math.PI), 0);
            var sample = BlockPos.containing(point);
            if (!level().isLoaded(sample) || !level().isEmptyBlock(sample)) return false;
        }
        return true;
    }

    private void takeOff() {
        var start = blockPosition();
        if (!branch(level().getBlockState(start.below()))) return;
        for (int i = 0; i < 24; i++) {
            int x = random.nextInt(15) - 7, z = random.nextInt(15) - 7;
            if (x*x + z*z < 12 || x*x + z*z > 64) continue;
            for (int y = 0; y >= -4; y--) {
                var end = start.offset(x, y, z);
                if (!perch(end) || !clearGlide(end)) continue;
                landing = end;
                flight = 0;
                getNavigation().stop();
                if (!spread()) playSound(PyrionSounds.ANIMAL_GLIDE.get(), .52f, 1);
                entityData.set(SPREAD, true);
                // The seed is cosmetic. Shearing is the only harvest interaction.
                for (var p : BlockPos.betweenClosed(start.offset(-2,-3,-2), start.offset(2,1,2))) {
                    if (!level().isLoaded(p)) continue;
                    var fruit = level().getBlockState(p);
                    if (fruit.is(Pyrion.DRIFTFRUIT.get()) && fruit.getValue(Driftfruit.STAGE) == Driftfruit.OPEN) {
                        entityData.set(FRUIT, true);
                        break;
                    }
                }
                return;
            }
        }
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world) || !isAlive() || isNoAi()) return;
        if (landing != null && (!perch(landing) || ++flight > 52 || horizontalCollision || isInWater())) landing = null;
        if (landing != null) {
            Vec3 delta = Vec3.atBottomCenterOf(landing).subtract(position());
            double distance = delta.horizontalDistance();
            if (distance > .18 && (flight < 5 || !onGround())) {
                double speed = Math.min(.235, distance);
                double rise = flight <= 4 ? .26 : Math.clamp(delta.y * speed / distance + .018, -.25, .09);
                setDeltaMovement(delta.x * speed / distance, rise, delta.z * speed / distance);
                setYRot((float)Math.toDegrees(Math.atan2(-delta.x, delta.z)));
                setYBodyRot(getYRot());
                return;
            }
            landing = null;
        }
        if (!onGround() && !isInWater()) {
            if (getDeltaMovement().y < -.17) {
                entityData.set(SPREAD, true);
                setDeltaMovement(getDeltaMovement().multiply(.86, 0, .86).add(0,-.17,0));
            }
            return;
        }
        if (spread()) {
            entityData.set(SPREAD, false);
            if (carrying()) {
                world.sendParticles(Pyrion.DRIFT_SEED.get(), getX(), getY()+.48, getZ(), 1, .06, .02, .06, 0);
                entityData.set(FRUIT, false);
            }
            rest = 65 + random.nextInt(95);
        }
        if (--rest <= 0) {
            rest = 40 + random.nextInt(40);
            if (!isInWater() && world.hasNearbyAlivePlayer(getX(), getY(), getZ(), 48)) takeOff();
        }
    }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return PyrionSounds.ANIMAL_GLIDER.get();
    }

    @Override public int getAmbientSoundInterval() { return 660; }
}
