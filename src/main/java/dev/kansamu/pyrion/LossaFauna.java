package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.phys.Vec3;

/** Resident cuttles rest under sea trees. Trenchjaws share their short, home-bound swim. */
class LossaFauna extends WaterAnimal {
    private BlockPos home;
    private int nextInk;
    private boolean hiding;
    private Vec3 escape = Vec3.ZERO;

    LossaFauna(EntityType<? extends LossaFauna> type, Level level) {
        super(type, level);
    }

    static void populate(WorldGenLevel world, ChunkPos chunk, BlockPos root, boolean garden) {
        if (root != null && root.getY() >= 14 && (garden || (RootWalk.siteKey(world.getSeed(), chunk.x, chunk.z) & 15) == 0)) {
            for (var side : Direction.Plane.HORIZONTAL) {
                BlockPos nook = root.relative(side, 3).above(2);
                if (spawn(world, WoodlandFauna.VEIL_CUTTLE.get(), nook)) break;
            }
        }
        // Only the two chunks holding these open-water ledges can create a predator.
        int u = chunk.getMiddleBlockX() - Lossa.X;
        int v = chunk.getMiddleBlockZ() - Lossa.Z;
        if (u == 8 && v == 54 || u == -8 && v == 70) {
            BlockPos ledge = new BlockPos(Lossa.X + u, -23, Lossa.Z + v);
            if (Trenchjaw.huntingGround(ledge, world.getDifficulty())) spawn(world, WoodlandFauna.TRENCHJAW.get(), ledge);
        }
    }

    private static boolean spawn(WorldGenLevel world, EntityType<? extends LossaFauna> type, BlockPos pos) {
        if (LossaTrials.reserved(pos.getX(), pos.getZ())) return false;
        if (!Tidewillow.water(world.getBlockState(pos)) || !Tidewillow.water(world.getBlockState(pos.above()))) return false;
        LossaFauna animal = type.create(world.getLevel());
        if (animal == null) return false;
        animal.home = pos;
        animal.moveTo(pos.getX() + .5, pos.getY() + .2, pos.getZ() + .5, 0, 0);
        animal.setPersistenceRequired();
        return world.addFreshEntity(animal);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("LossaRoost", home.asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = tag.contains("LossaRoost") ? BlockPos.of(tag.getLong("LossaRoost")) : null;
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        if (!super.hurt(source, damage)) return false;
        if (this instanceof Enemy || !isAlive() || !(level() instanceof ServerLevel server)
                || !isInWater() || tickCount < nextInk || !(source.getDirectEntity() instanceof LivingEntity attacker)
                || distanceToSqr(attacker) > 9 || !EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(attacker)) return true;
        nextInk = tickCount + 100;
        escape = position().subtract(attacker.position()).add(0, .25, 0).normalize();
        server.sendParticles(ParticleTypes.SQUID_INK, getX(), getEyeY(), getZ(), 18, .4, .2, .4, .04);
        playSound(SoundEvents.SQUID_SQUIRT, .7f, 1.2f);
        attacker.push(-escape.x * .18, 0, -escape.z * .18);
        attacker.hurtMarked = true;
        return true;
    }

    @Override public void travel(Vec3 input) {
        if (!isEffectiveAi() || !isInWater()) {
            super.travel(input);
            return;
        }
        if (home == null) home = blockPosition();
        Vec3 centre = Vec3.atCenterOf(home);
        Vec3 drift = steer(centre);
        Vec3 motion = getDeltaMovement().lerp(drift, .28);
        BlockPos ahead = BlockPos.containing(position().add(motion.scale(3)));
        if (!level().hasChunkAt(ahead) || !level().isWaterAt(ahead) || horizontalCollision || verticalCollision) {
            motion = centre.subtract(position()).normalize().scale(.09);
        }
        if (motion.horizontalDistanceSqr() > .00001) {
            float yaw = (float)(Math.atan2(-motion.x, motion.z) * Mth.RAD_TO_DEG);
            setYRot(Mth.approachDegrees(getYRot(), yaw, 19));
            setYHeadRot(getYRot());
            setXRot((float)(-Math.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG));
        }
        setDeltaMovement(motion);
        move(MoverType.SELF, motion);
    }

    Vec3 steer(Vec3 centre) {
        if (tickCount < nextInk - 86) return escape.scale(.26);
        double time = (tickCount + getId()) * .043;
        // Tuck into the roots as a diver approaches, then fan out again.
        if ((tickCount + getId()) % 12 == 0) hiding = level().getNearestPlayer(this, 3) != null;
        double reach = hiding ? .25 : 1.65;
        return approach(centre.add(reach * Math.sin(time), .45 * Math.sin(time * .64), reach * Math.cos(time)), .12);
    }

    Vec3 approach(Vec3 goal, double speed) {
        Vec3 delta = goal.subtract(position());
        return delta.scale(Math.min(.12, speed / Math.max(.01, delta.length())));
    }

    static final class Trenchjaw extends LossaFauna implements Enemy {
        private int readyAt;
        private int strikeAt;
        private Vec3 lunge = Vec3.ZERO;

        Trenchjaw(EntityType<? extends Trenchjaw> type, Level level) {
            super(type, level);
        }

        @Override protected boolean shouldDespawnInPeaceful() { return true; }

        static boolean huntingGround(BlockPos pos, Difficulty difficulty) {
            int v = pos.getZ() - Lossa.Z;
            return difficulty != Difficulty.PEACEFUL && pos.getY() <= -12 && v >= 49 && v <= 96
                    && Math.abs(pos.getX() - Lossa.X) <= 20 && !LossaTrials.reserved(pos.getX(), pos.getZ());
        }

        private boolean canBite(LivingEntity diver, Vec3 centre) {
            return diver instanceof Player && diver.isAlive() && diver.isInWater()
                    && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(diver)
                    && huntingGround(diver.blockPosition(), level().getDifficulty())
                    && diver.distanceToSqr(centre) < 64 && hasLineOfSight(diver);
        }

        @Override Vec3 steer(Vec3 centre) {
            if (tickCount >= readyAt && level().dimension() == GroveTravel.WOODS
                    && huntingGround(blockPosition(), level().getDifficulty())) {
                if (getTarget() == null && (tickCount + getId()) % 10 == 0) {
                    var diver = level().getNearestPlayer(getX(), getY(), getZ(), 6, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
                    if (canBite(diver, centre)) {
                        setTarget(diver);
                        setAggressive(true);
                        strikeAt = tickCount + 13;
                        playSound(SoundEvents.PUFFER_FISH_BLOW_UP, .65f, .7f);
                    }
                }
                var target = getTarget();
                if (canBite(target, centre)) {
                    if (tickCount < strikeAt) return approach(target.getBoundingBox().getCenter(), .025);
                    if (tickCount == strikeAt) {
                        lunge = target.getBoundingBox().getCenter().subtract(position()).normalize().scale(.39);
                    }
                    if (distanceToSqr(target) < 1.6) {
                        doHurtTarget(target);
                        playSound(SoundEvents.DOLPHIN_ATTACK, .65f, 1.25f);
                    } else if (tickCount < strikeAt + 15 && !horizontalCollision) return lunge;
                }
            }
            if (isAggressive() || getTarget() != null) {
                setTarget(null);
                setAggressive(false);
                readyAt = tickCount + 65;
            }
            double time = (tickCount + getId()) * .046;
            return approach(centre.add(2.2 * Math.cos(time), Math.sin(time * .7), 2.2 * Math.sin(time)), .16);
        }
    }
}
