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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class LossaMarlin extends LossaBehavior {
    static final float DUO_SIZE = 1.28f;
    private static final int LOCK_TICKS = 16;
    private static final Cue BILL = new Cue(0, 0, 0, Move.DASH.ticks, new Pattern.Arc(0, 1), LossaGuardian.Kind.MARLIN.attack, 1);
    private static final Cue RISE = new Cue(0, 0, 0, Move.BREACH.ticks, new Pattern.Arc(0, 1), 19, 1);
    private static final Cue RAGE_BILL = new Cue(0, 0, 0, Move.DASH.ticks, new Pattern.Arc(0, 1), 21, 1);
    private static final Cue PRESSURE = new Cue(0, 0, 6, 13, new Pattern.Arc(0, 4), 12, 2.6);
    private final LossaGuardian boss;
    final LossaDuet duet;
    private boolean brake;
    private boolean returning;
    private Breach breach;
    private final Vec3[] wake = new Vec3[13];
    private float speed, oldSpeed, roll, oldRoll;

    float cruise(float partial) { return Mth.lerp(partial, oldSpeed, speed); }
    float bank(float partial) { return Mth.lerp(partial, oldRoll, roll); }
    Vec3 wake(double age) {
        int i = Mth.clamp((int)age, 0, wake.length - 2);
        return wake[i].lerp(wake[i + 1], age - i);
    }
    boolean trailReady() { return wake[wake.length - 1] != null; }

    LossaMarlin(LossaGuardian boss) {
        this.boss = boss;
        duet = new LossaDuet(boss);
    }

    @Override Move nextMove() {
        return switch (boss.move()) {
            case SWIM -> {
                returning = false;
                breach = null;
                if (boss.duoEnraged()) {
                    yield switch (Math.floorMod(boss.cycle, 3)) {
                        case 0 -> Move.AIM;
                        case 1 -> Move.DIVE;
                        default -> Move.WAVE;
                    };
                }
                yield boss.cycle % 2 == 0 ? Move.AIM : Move.DIVE;
            }
            case AIM -> Move.DASH;
            case DIVE -> {
                breach = planBreach();
                yield breach == null ? Move.DASH : Move.BREACH;
            }
            case DASH -> {
                if ((boss.enraged() || boss.duoEnraged()) && !returning) {
                    returning = true;
                    yield Move.AIM;
                }
                yield Move.RECOVER;
            }
            case WAVE -> {
                returning = false;
                yield Move.PRESS;
            }
            case PRESS -> Move.DASH;
            case STUN, RECOVER -> Move.SWIM;
            default -> Move.RECOVER;
        };
    }

    @Override void engage(ServerLevel world, Player target, int age, Vec3 offset) {
        brake = false;
        switch (boss.move()) {
            case SWIM -> {
                float turn = boss.duo() ? (boss.duoSlot() == 0 ? 1.2f : -1.2f)
                        : boss.cycle % 2 == 0 ? 1.2f : -1.2f;
                var side = new Vec3(offset.x, 0, offset.z).normalize().yRot(turn);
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
                double speed = .58 + .9 * burst;
                boss.setDeltaMovement(boss.heading.scale(boss.duoEnraged() ? speed * 1.15 : speed));
            }
            case BREACH -> {
                var step = breach.point(age + 1).subtract(boss.position());
                boss.heading = step.normalize();
                boss.setDeltaMovement(step);
            }
            case WAVE -> {
                boss.setDeltaMovement(Vec3.ZERO);
                if (age == LossaGuardian.RING_TICKS) boss.playSound(SoundEvents.TRIDENT_RETURN, 1, .8f);
                var ring = surge(age);
                boss.strike(world, ring, BossBalance.Hit.HEAVY, d -> ring.hits(age, d.x, d.z, d.y));
            }
            case PRESS -> {
                // Leave the last six ticks on a fixed bearing so a sideways dodge still works.
                if (age < 9 && offset.lengthSqr() > .01) boss.heading = offset.normalize();
                if (age == 9) boss.playSound(SoundEvents.TRIDENT_RETURN, 1, 1.55f);
                boss.setDeltaMovement(boss.heading.scale(2.1 * boss.getAttributeValue(Attributes.MOVEMENT_SPEED)));
                boss.strike(world, PRESSURE, BossBalance.Hit.HEAVY, d -> PRESSURE.hits(age, d.x, d.z, d.y));
            }
            case STUN -> boss.setDeltaMovement(boss.heading.scale(-.48 * (1 - Curve.ease(age, 0, 7))));
            case RECOVER -> {
                if (boss.duo()) duet.broadside(offset);
                boss.setDeltaMovement(Vec3.ZERO);
            }
            default -> boss.setDeltaMovement(Vec3.ZERO);
        }
        if (boss.duo() && boss.move() != Move.BREACH) {
            var step = boss.getDeltaMovement();
            if (boss.move() == Move.DASH) {
                double approach = offset.dot(boss.heading);
                if (approach > 0 && offset.lengthSqr() - approach * approach < LossaDuet.SPACE * LossaDuet.SPACE
                        && approach - step.length() < LossaDuet.SPACE) {
                    boss.setDeltaMovement(boss.heading.scale(Math.max(0, approach - LossaDuet.SPACE)));
                    brake = true;
                }
            } else if (boss.move() != Move.STUN) {
                duet.space(offset, step);
            }
        }
    }

    static Cue surge(int age) {
        int period = LossaGuardian.RING_TICKS;
        int pulse = age / period;
        int start = pulse * period;
        double radius = 1.8 + Math.max(0, age - start - 5) * 1.1;
        return new Cue(pulse, start, start + 5, start + period,
                new Pattern.Arc(radius - .9, radius + .9), 14, 1.4);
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
        boss.strike(world, rising ? RISE : boss.duoEnraged() ? RAGE_BILL : BILL, BossBalance.Hit.HEAVY,
                delta -> hits(delta, step, boss.heading, boss.duo() ? DUO_SIZE * 36 / 16 : 4.15));
        if (brake && boss.move() == Move.DASH) boss.begin(Move.RECOVER);
    }

    static boolean hits(Vec3 delta, Vec3 step, Vec3 heading) {
        return hits(delta, step, heading, 4.15);
    }

    private static boolean hits(Vec3 delta, Vec3 step, Vec3 heading, double length) {
        var point = delta.add(step);
        var tip = step.add(heading.scale(length));
        return Space3.swept(point.x, point.y, point.z, tip.x, tip.y, tip.z, .84)
                || Space3.swept(point.x, point.y, point.z, step.x, step.y, step.z, 1.18);
    }

    void updateBank() {
        oldRoll = roll;
        float bend = Mth.wrapDegrees(boss.getYRot() - boss.yRotO);
        roll += .16f * (Mth.clamp(bend * 3.6f, -21, 21) - roll);
    }

    @Override void effects(int age) {
        if (boss.sharedLife()) {
            var point = boss.position().add(LossaStroke.tip(boss, 1));
            if (wake[0] != null && wake[0].distanceToSqr(point) > 9) java.util.Arrays.fill(wake, null);
            System.arraycopy(wake, 0, wake, 1, wake.length - 1);
            wake[0] = point;
            oldSpeed = speed;
            speed += .17f * (Mth.clamp((float)boss.position().distanceTo(boss.getPosition(0)) * 1.35f, 0, 1) - speed);
            return;
        }
        var move = boss.move();
        if (boss.duoLocked() ? boss.tickCount % 4 == 0 : move == Move.STUN && age % 3 == 0) {
            var gills = boss.getBoundingBox().getCenter().add(boss.getLookAngle().scale(1.3));
            boss.level().addParticle(ParticleTypes.BUBBLE, gills.x, gills.y, gills.z, 0, .12, 0);
        } else if ((move == Move.DIVE || move == Move.AIM) && age >= move.ticks - LOCK_TICKS) {
            var point = boss.getBoundingBox().getCenter().add(boss.getLookAngle().scale(4.25));
            boss.level().addParticle(ParticleTypes.BUBBLE_COLUMN_UP, point.x, point.y, point.z, 0, .17, 0);
        } else if (move == Move.DASH || move == Move.BREACH && boss.getY() < Lossa.SEA) {
            var wake = boss.getBoundingBox().getCenter().subtract(boss.getLookAngle().scale(2.8));
            boss.level().addParticle(ParticleTypes.BUBBLE, wake.x, wake.y, wake.z, 0, .04, 0);
        } else if (move == Move.WAVE && age < Move.WAVE.ticks) {
            var origin = boss.getBoundingBox().getCenter();
            var wave = surge(age);
            double radius = ((Pattern.Arc)wave.shape()).outer() - .9;
            int count = 14 + (int)(radius * 2);
            for (int i = 0; i < count; i++) {
                double theta = (i + .5 * (age % 2)) * 2 * Math.PI / count;
                boss.level().addParticle(ParticleTypes.BUBBLE, origin.x + Math.cos(theta) * radius,
                        origin.y, origin.z + Math.sin(theta) * radius, 0, .025, 0);
            }
        } else if (move == Move.PRESS && age % 2 == 0) {
            var wake = boss.getBoundingBox().getCenter().subtract(boss.getLookAngle().scale(2.4));
            boss.level().addParticle(ParticleTypes.BUBBLE, wake.x, wake.y, wake.z, 0, .08, 0);
        }
    }
}
