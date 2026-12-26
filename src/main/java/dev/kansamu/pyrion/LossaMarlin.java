package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.boss.Space3;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class LossaMarlin extends LossaBehavior {
    private static final int LOCK_TICKS = 16;
    private static final Cue BILL = new Cue(0, 0, 0, Move.DASH.ticks, new Pattern.Arc(0, 1), LossaGuardian.Kind.MARLIN.attack, 1);
    private static final Cue RISE = new Cue(0, 0, 0, Move.BREACH.ticks, new Pattern.Arc(0, 1), 19, 1);
    private final LossaGuardian boss;
    private boolean returning;
    private Breach breach;

    LossaMarlin(LossaGuardian boss) {
        this.boss = boss;
    }

    @Override Move nextMove() {
        return switch (boss.move()) {
            case SWIM -> {
                returning = false;
                breach = null;
                yield boss.cycle % 2 == 0 ? Move.AIM : Move.DIVE;
            }
            case AIM -> Move.DASH;
            case DIVE -> {
                breach = planBreach();
                yield breach == null ? Move.DASH : Move.BREACH;
            }
            case DASH -> {
                if (boss.enraged() && !returning) {
                    returning = true;
                    yield Move.AIM;
                }
                yield Move.RECOVER;
            }
            case STUN, RECOVER -> Move.SWIM;
            default -> Move.RECOVER;
        };
    }

    @Override void engage(ServerLevel world, Player target, int age, Vec3 offset) {
        switch (boss.move()) {
            case SWIM -> {
                var side = new Vec3(offset.x, 0, offset.z).normalize().yRot(boss.cycle % 2 == 0 ? 1.2f : -1.2f);
                var goal = target.getBoundingBox().getCenter().subtract(side.scale(8));
                boss.steer(goal.subtract(boss.getBoundingBox().getCenter()), .34);
            }
            case AIM -> aim(age, Move.AIM.ticks - LOCK_TICKS, offset);
            case DIVE -> {
                int turn = Move.DIVE.ticks - LOCK_TICKS;
                if (age < turn - 6) {
                    // Keep enough lateral separation to turn the bill up under a swimming target.
                    var point = target.getBoundingBox().getCenter();
                    double depth = Math.max(boss.bottom() + 5, point.y - 8);
                    var side = new Vec3(offset.x, 0, offset.z).normalize().scale(1.75);
                    var goal = new Vec3(point.x, depth, point.z).subtract(side);
                    boss.steer(goal.subtract(boss.position()), .76);
                } else aim(age, turn, offset);
            }
            case DASH -> {
                float burst = Curve.hold(age, -1, 3, 10, 14);
                boss.setDeltaMovement(boss.heading.scale(.58 + .9 * burst));
            }
            case BREACH -> {
                var step = breach.point(age + 1).subtract(boss.position());
                boss.heading = step.normalize();
                boss.setDeltaMovement(step);
            }
            case STUN -> boss.setDeltaMovement(boss.heading.scale(-.48 * (1 - Curve.ease(age, 0, 7))));
            default -> boss.setDeltaMovement(Vec3.ZERO);
        }
    }

    private void aim(int age, int lockAt, Vec3 offset) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age > lockAt) return;
        if (offset.lengthSqr() > .01) {
            // The tail bends into the turn before the blade settles on its final bearing.
            float yaw = (float)(-Math.atan2(offset.x, offset.z) * Mth.RAD_TO_DEG);
            float pitch = (float)(-Math.atan2(offset.y, offset.horizontalDistance()) * Mth.RAD_TO_DEG);
            boss.heading = age == lockAt ? offset.normalize() : Vec3.directionFromRotation(
                    Mth.approachDegrees(boss.getXRot(), pitch, 27), Mth.approachDegrees(boss.getYRot(), yaw, 28));
        }
        if (age == lockAt) boss.playSound(SoundEvents.TRIDENT_RETURN, 1, 1.35f);
    }

    // The underwater part follows the original locked bearing. Gravity only bends the exposed arc.
    record Breach(Vec3 start, Vec3 step, int ascent) {
        static final int FLIGHT = 18;

        Vec3 point(int age) {
            if (age <= ascent) return start.add(step.scale(age));
            var takeoff = start.add(step.scale(ascent));
            int air = age - ascent;
            var drift = new Vec3(step.x, 0, step.z);
            if (air <= FLIGHT) {
                double lift = .052 * air * (FLIGHT - air);
                return takeoff.add(drift.scale(air)).add(0, lift, 0);
            }
            int left = Move.BREACH.ticks - ascent - FLIGHT;
            double t = Math.min(1, (air - FLIGHT) / (double)left);
            double dive = 1 - (1 - t) * (1 - t);
            return takeoff.add(drift.scale(FLIGHT + 4 * dive)).add(0, -5 * dive, 0);
        }
    }

    private Breach planBreach() {
        if (boss.heading.y < .84 || boss.top() != Lossa.SEA - 1) return null;
        double rise = Lossa.SEA - boss.getY();
        int ascent = Mth.ceil(rise / (1.32 * boss.heading.y));
        if (ascent < 3 || ascent > 21) return null;
        var leap = new Breach(boss.position(), boss.heading.scale(rise / (boss.heading.y * ascent)), ascent);
        if (leap.point(Move.BREACH.ticks).subtract(boss.center.getCenter()).horizontalDistance() > boss.radius() - 2) {
            return null;
        }
        // Check the swept volume once per leap. A roof or a shallow landing keeps this a submerged thrust.
        var previous = boss.position();
        for (int age = 1; age <= Move.BREACH.ticks; age++) {
            var point = leap.point(age);
            var box = boss.getBoundingBox().move(previous.subtract(boss.position())).expandTowards(point.subtract(previous));
            if (!boss.level().noCollision(boss, box)) return null;
            if (age < ascent || age > ascent + Breach.FLIGHT) {
                if (!boss.level().isWaterAt(BlockPos.containing(point))) return null;
            }
            previous = point;
        }
        return leap;
    }

    @Override void afterMove(ServerLevel world, Vec3 previousCenter, boolean blocked) {
        boolean rising = boss.move() == Move.BREACH;
        if (!rising && boss.move() != Move.DASH) return;
        var centre = boss.getBoundingBox().getCenter();
        var step = centre.subtract(previousCenter);
        if (blocked) {
            if (rising && boss.getY() >= Lossa.SEA) return;
            boss.begin(Move.STUN);
            boss.playSound(SoundEvents.TRIDENT_HIT_GROUND, 1.35f, .65f);
            world.sendParticles(ParticleTypes.BUBBLE, centre.x, centre.y, centre.z, 28, .6, .6, .6, .13);
            return;
        }
        if (rising) {
            int age = (int)boss.elapsed(0);
            if (age == breach.ascent - 1 || age == breach.ascent + Breach.FLIGHT) {
                world.sendParticles(ParticleTypes.SPLASH, centre.x, Lossa.SEA, centre.z, 38, 1, .18, 1, .23);
                boss.playSound(SoundEvents.DOLPHIN_SPLASH, 1.6f, age < breach.ascent ? 1.25f : .73f);
            }
            if (age >= breach.ascent - 1) return;
        }
        boss.strike(world, rising ? RISE : BILL, BossBalance.Hit.HEAVY, delta -> hits(delta, step, boss.heading));
    }

    static boolean hits(Vec3 delta, Vec3 step, Vec3 heading) {
        var point = delta.add(step);
        var tip = step.add(heading.scale(4.15));
        return Space3.swept(point.x, point.y, point.z, tip.x, tip.y, tip.z, .84)
                || Space3.swept(point.x, point.y, point.z, step.x, step.y, step.z, 1.18);
    }

    @Override void effects(int age) {
        var move = boss.move();
        if (move == Move.STUN && age % 3 == 0) {
            var gills = boss.getBoundingBox().getCenter().add(boss.getLookAngle().scale(1.3));
            boss.level().addParticle(ParticleTypes.BUBBLE, gills.x, gills.y, gills.z, 0, .12, 0);
        } else if ((move == Move.DIVE || move == Move.AIM) && age >= move.ticks - LOCK_TICKS) {
            var point = boss.getBoundingBox().getCenter().add(boss.getLookAngle().scale(4.25));
            boss.level().addParticle(ParticleTypes.BUBBLE_COLUMN_UP, point.x, point.y, point.z, 0, .17, 0);
        } else if (move == Move.DASH || move == Move.BREACH && boss.getY() < Lossa.SEA) {
            var wake = boss.getBoundingBox().getCenter().subtract(boss.getLookAngle().scale(2.8));
            boss.level().addParticle(ParticleTypes.BUBBLE, wake.x, wake.y, wake.z, 0, .04, 0);
        }
    }
}
