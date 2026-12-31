package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Reef fish share a turning point, so a school survives unloading or losing a member. */
final class Goldsail extends AbstractFish {
    static final int SCHOOL_SIZE = 7;
    private BlockPos reef;
    private int slot;
    private Vec3 escape = Vec3.ZERO;
    private int dashTicks;
    private int calmTicks;

    Goldsail(EntityType<? extends Goldsail> type, Level level) {
        super(type, level);
    }

    static boolean openShelf(ServerLevelAccessor world, BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        if (pos.getY() < 26 || pos.getY() > Lossa.SEA - 4 || RegionMap.at(x, z) != RegionMap.Region.LOSSA
                || LossaTrials.reserved(x, z) || Horizons.deepChannel(x, z) || ArenaBoundary.contains(pos)) return false;
        for (int i = -2; i <= 2; i++) {
            if (!world.getBlockState(pos.offset(0, i, 0)).is(Blocks.WATER)) return false;
        }
        return true;
    }

    private static final class Shoal implements SpawnGroupData {
        private final BlockPos centre;
        private int next;
        Shoal(BlockPos centre) { this.centre = centre.immutable(); }
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty,
                                                  MobSpawnType reason, SpawnGroupData group) {
        var data = super.finalizeSpawn(world, difficulty, reason, group);
        if (reason != MobSpawnType.NATURAL || world.getLevel().dimension() != GroveTravel.WOODS) return data;
        // Wild schools count toward the normal cap. Only hand-placed ruin shoals are persistent.
        var shoal = group instanceof Shoal s && s.centre.closerThan(blockPosition(), 7) ? s : new Shoal(blockPosition());
        reef = shoal.centre;
        slot = shoal.next++;
        return shoal;
    }

    void settle(BlockPos centre, int slot) {
        reef = centre.immutable();
        this.slot = slot;
        setPersistenceRequired();
    }

    @Override protected void registerGoals() {
        // A released fish uses normal aquarium swimming. Reef residents steer together in travel().
        goalSelector.addGoal(4, new RandomSwimmingGoal(this, 1, 40) {
            @Override public boolean canUse() {
                return reef == null && super.canUse();
            }
        });
    }

    @Override public void travel(Vec3 input) {
        if (reef == null || !isEffectiveAi() || !isInWater()) {
            super.travel(input);
            return;
        }
        if (calmTicks > 0) calmTicks--;
        if (calmTicks == 0 && (tickCount + getId()) % 6 == 0) {
            var diver = level().getNearestPlayer(getX(), getY(), getZ(), 3.6, EntitySelector.NO_SPECTATORS);
            if (diver != null && diver.isInWater() && hasLineOfSight(diver)) {
                startleSchool(diver.getEyePosition());
            }
        }

        boolean dashing = dashTicks > 0;
        Vec3 drift;
        if (dashing) {
            dashTicks--;
            drift = escape.scale(.09 + dashTicks * .009);
        } else drift = orbit();
        Vec3 motion = getDeltaMovement().lerp(drift, dashing ? .4 : .16);
        if (!level().isWaterAt(BlockPos.containing(position().add(motion.scale(3))))) {
            dashTicks = 0;
            motion = orbit();
        }
        if (motion.horizontalDistanceSqr() > 1.0E-5) {
            float yaw = (float)(Math.atan2(-motion.x, motion.z) * Mth.RAD_TO_DEG);
            setYRot(Mth.approachDegrees(getYRot(), yaw, dashing ? 31 : 12));
            setYHeadRot(getYRot());
            setXRot((float)(-Math.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG));
        }
        setDeltaMovement(motion);
        move(MoverType.SELF, motion);
        if (horizontalCollision || verticalCollision) dashTicks = 0;
    }

    private Vec3 orbit() {
        double time = level().getGameTime() * .036;
        // Stagger the outer fish in the tangent/vertical plane as the school turns.
        double lane = slot * (2 * Math.PI / (SCHOOL_SIZE - 1)) + .19 * time;
        double along = slot == 0 ? 0 : 1.72 * Math.sin(lane);
        double rise = slot == 0 ? 0 : 1.12 * Math.cos(lane);
        double radius = 2.35 + .45 * Math.cos(lane * 2 + time * .4);
        double sin = Math.sin(time), cos = Math.cos(time);
        Vec3 goal = Vec3.atCenterOf(reef).add(radius * cos - along * sin,
                rise + .24 * Math.sin(time * 1.5 + slot),
                .76 * radius * sin + along * cos);
        Vec3 delta = goal.subtract(position());
        return delta.scale(Math.min(.24, .122 / Math.max(.01, delta.length())));
    }

    private void startleSchool(Vec3 threat) {
        for (var fish : level().getEntitiesOfClass(Goldsail.class, getBoundingBox().inflate(8))) {
            if (!reef.equals(fish.reef) || fish.calmTicks > 0) continue;
            Vec3 away = fish.position().subtract(threat);
            fish.escape = new Vec3(away.x, Mth.clamp(away.y, -.8, .8), away.z)
                    .normalize().yRot(random.nextFloat() * 1.9f - .95f);
            fish.dashTicks = 14 + random.nextInt(7);
            fish.calmTicks = 100 + random.nextInt(40);
        }
    }

    @Override public ItemStack getBucketItemStack() {
        return new ItemStack(WoodlandFauna.GOLDSAIL_BUCKET.get());
    }

    @Override protected SoundEvent getFlopSound() { return SoundEvents.TROPICAL_FISH_FLOP; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.TROPICAL_FISH_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.TROPICAL_FISH_DEATH; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (reef != null) {
            tag.putLong("Reef", reef.asLong());
            tag.putInt("ShoalSlot", slot);
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        reef = tag.contains("Reef") ? BlockPos.of(tag.getLong("Reef")) : null;
        slot = tag.getInt("ShoalSlot");
    }
}
