package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.boss.Space3;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import static dev.kansamu.pyrion.LossaGuardian.RING_TICKS;

final class LossaGuardCombat extends LossaBehavior {
    static final int LOCK = 14, RELEASE = 26, LAND = 40, CHASE = 4, CATCH = 18;
    static final float HELD_TIP = 3;
    static final float CUT_REACH = 4;
    static final int CUT_START = 11, CUT_END = 20;
    private static final Cue SWEEP = new Cue(0, 0, CUT_START, CUT_END + 1, new Pattern.Strip(0, 0, 0, CUT_REACH, 2), 10, 1);
    private static final Cue CLEAVE = new Cue(0, 0, CUT_START, CUT_END + 1, new Pattern.Strip(0, 0, 0, CUT_REACH, 2), 13, 1.2);
    private static final Cue THRUST = new Cue(0, 0, 4, 11, new Pattern.Strip(0, .85, 0, HELD_TIP, 1.3), 11, .8);
    private static final Cue BLADE = new Cue(0, LOCK, RELEASE, LAND + 1, new Pattern.Strip(0, -1.4, 0, .2, 1.3), 8, .75);
    private static final Cue BASH = new Cue(0, 0, CHASE, CATCH, new Pattern.Strip(0, -.25, 0, 1.65, 2.15), 9, 1.05);
    private final LossaGuardian boss;
    final LossaTide tide;
    private Vec3 lastOffset = Vec3.ZERO;

    LossaGuardCombat(LossaGuardian boss) {
        this.boss = boss;
        tide = new LossaTide(boss);
    }

    @Override Move nextMove() {
        return switch (boss.move()) {
            case SWIM, PRESS -> {
                if (boss.cycle % 4 == 2) yield Move.TIDECALL;
                if (boss.cycle == 0) yield Move.SHELL;
                if (lastOffset.lengthSqr() > 49 || Math.abs(lastOffset.y) > 4) yield Move.THROW;
                if (boss.cycle % 4 == 0) yield Move.SHELL;
                yield lastOffset.lengthSqr() <= 25 && Math.abs(lastOffset.y) < 1.7 ? Move.SWEEP : Move.AIM;
            }
            case TIDECALL -> Move.FLOOD;
            case FLOOD, CLEAVE -> Move.RESET;
            case SWEEP -> boss.enraged() ? Move.CLEAVE : Move.RESET;
            case SHELL -> Move.WAVE;
            case WAVE -> {
                if ((boss.cycle & 1) != 0) yield Move.THROW;
                yield boss.doubleWave() ? Move.AIM : Move.RECOVER;
            }
            case AIM -> Move.DASH;
            case THROW -> Move.PURSUIT;
            case DASH, PURSUIT -> boss.cycle > 0 && lastOffset.lengthSqr() <= 25
                    ? Move.SWEEP : Move.RECOVER;
            case RECOVER, BROKEN, RESET -> Move.PRESS;
            default -> Move.RECOVER;
        };
    }

    @Override void engage(ServerLevel world, Player target, int age, Vec3 offset) {
        lastOffset = offset;
        switch (boss.move()) {
            case SWIM -> guardPosition(offset, .4);
            case PRESS -> guardPosition(offset, boss.enraged() ? .56 : .46);
            case SWEEP, CLEAVE -> cut(world, age, offset);
            case TIDECALL -> {
                boss.steer(boss.center.getCenter().subtract(boss.position()), .62);
                boss.heading = new Vec3(offset.x, 0, offset.z).normalize();
                tide.channel(world, target, age);
            }
            case FLOOD -> {
                if (age == 0) tide.flood(world.players());
            }
            case SHELL -> {
                if (age < 20) guardPosition(offset, .29);
                else boss.setDeltaMovement(Vec3.ZERO);
                if (age >= 12 && age <= 28 && age % 4 == 0) pullDivers(world);
            }
            case WAVE -> wave(world, age);
            case AIM -> aim(age, offset, 16);
            case DASH -> {
                double step = Curve.ease(age + 1, 3, 11) - Curve.ease(age, 3, 11);
                boss.setDeltaMovement(boss.heading.scale(step * boss.reach()));
            }
            case THROW -> {
                aim(age, offset, LOCK);
                if (age == LOCK - 1) {
                    float reach = throwDistance(world, offset.length());
                    if (reach < HELD_TIP + 1) {
                        boss.begin(Move.AIM);
                        return;
                    }
                    boss.reach(reach);
                }
                if (age == RELEASE) boss.playSound(SoundEvents.TRIDENT_THROW.value(), 1.2f, .75f);
                if (age == LAND) boss.playSound(SoundEvents.TRIDENT_HIT, 1, .7f);
                if (BLADE.live(age)) boss.strike(world, BLADE, BossBalance.Hit.NORMAL, this::halberdHits);
            }
            case PURSUIT -> {
                float step = pursuit(age + 1, boss.reach()) - pursuit(age, boss.reach());
                boss.setDeltaMovement(boss.heading.scale(step));
                if (age == CATCH) boss.playSound(SoundEvents.TRIDENT_RETURN, .85f, .85f);
            }
            default -> {}
        }
    }

    // Close to polearm range while matching the swimmer's depth.
    private void guardPosition(Vec3 offset, double speed) {
        double height = Mth.clamp(offset.y, boss.bottom() - boss.getY(), boss.top() + 1 - boss.getY() - boss.getBbHeight());
        var forward = new Vec3(offset.x, 0, offset.z).normalize();
        var delta = forward.scale(Math.max(0, offset.horizontalDistance() - 3.4)).add(0, height, 0);
        var drift = delta.scale(Math.min(.2, speed / Math.max(.01, delta.length())));
        boss.setDeltaMovement(boss.getDeltaMovement().lerp(drift, .4));
        boss.heading = forward;
    }

    static float cutAngle(Move move, float age) {
        float swing = Curve.ease(age, CUT_START, CUT_END);
        return move == Move.SWEEP ? Mth.lerp(swing, 100f, -96f) : Mth.lerp(swing, -84f, 66f);
    }

    static Vec3 cutTip(Move move, float yaw, float age) {
        float angle = cutAngle(move, age);
        var axis = move == Move.SWEEP ? Space3.forward(yaw + angle, 0) : Space3.forward(yaw, angle);
        return new Vec3(axis.x(), axis.y(), axis.z()).scale(CUT_REACH);
    }

    static boolean cutHits(Move move, float yaw, int age, Vec3 delta) {
        // Subsample the blade between ticks so a fast swing cannot skip a swimmer.
        for (int sample = 0; sample <= 2; sample++) {
            var tip = cutTip(move, yaw, age - sample * .5f);
            if (Space3.swept(delta.x, delta.y, delta.z, tip.x, tip.y, tip.z, 1)) return true;
        }
        return false;
    }

    private void cut(ServerLevel world, int age, Vec3 offset) {
        var move = boss.move();
        if (age < 7) {
            guardPosition(offset, .18);
            return;
        }
        if (age == 7) boss.heading = Vec3.directionFromRotation(0, boss.getYRot());
        float step = Curve.ease(age + 1, 8, 16) - Curve.ease(age, 8, 16);
        boss.setDeltaMovement(boss.heading.scale(step * .9));
        if (age == CUT_START) boss.playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.25f, move == Move.SWEEP ? 1.2f : .7f);
        var cue = move == Move.SWEEP ? SWEEP : CLEAVE;
        if (cue.live(age)) boss.strike(world, cue, move == Move.SWEEP ? BossBalance.Hit.NORMAL : BossBalance.Hit.HEAVY,
                delta -> cutHits(move, boss.getYRot(), age, delta));
    }

    private void pullDivers(ServerLevel world) {
        var center = boss.getBoundingBox().getCenter();
        for (var diver : world.players()) {
            if (!boss.participant(diver) || !boss.canAttack(diver)) continue;
            var motion = diver.getKnownMovement();
            var pull = undertow(center.subtract(diver.getBoundingBox().getCenter()), motion);
            if (pull.lengthSqr() == 0 || !boss.hasLineOfSight(diver)) continue;
            diver.setDeltaMovement(motion.add(pull));
            diver.hurtMarked = true;
        }
    }

    static Vec3 undertow(Vec3 towardGuard, Vec3 motion) {
        if (towardGuard.lengthSqr() < 4 || towardGuard.lengthSqr() > 36) return Vec3.ZERO;
        var inward = towardGuard.normalize();
        double speed = motion.dot(inward);
        if (speed < -.025 || speed >= .11) return Vec3.ZERO;
        return inward.scale(Math.min(.065, .11 - speed));
    }

    private void aim(int age, Vec3 offset, int lock) {
        if (age < lock) {
            boss.heading = offset.lengthSqr() > .01 ? offset.normalize() : Vec3.directionFromRotation(0, boss.getYRot());
            float pitch = (float)(-Math.atan2(boss.heading.y, boss.heading.horizontalDistance()) * Mth.RAD_TO_DEG);
            boss.guardPitch(age == lock - 1 ? pitch : Mth.approachDegrees(boss.guardPitch(), pitch, 12));
            if (age == lock - 1 && boss.move() == Move.AIM) boss.reach((float)Math.clamp(offset.length() - 2.1, 0, 4));
        }
        if (age == lock) boss.playSound(SoundEvents.TRIDENT_RETURN, .9f, 1.3f);
    }

    private float throwDistance(ServerLevel world, double distance) {
        var from = boss.getBoundingBox().getCenter();
        double reach = Math.max(6, distance + 1.5);
        // Intersect the throw ray with the arena wall, including throws back across the altar.
        var origin = from.subtract(boss.center.getCenter());
        double a = boss.heading.horizontalDistanceSqr();
        if (a > 1e-6) {
            double b = origin.x * boss.heading.x + origin.z * boss.heading.z;
            double c = origin.horizontalDistanceSqr() - boss.radius() * boss.radius();
            reach = Math.min(reach, (Math.sqrt(Math.max(0, b * b - a * c)) - b) / a);
        }
        if (boss.heading.y > 0) reach = Math.min(reach, (boss.top() + 1 - from.y) / boss.heading.y);
        if (boss.heading.y < 0) reach = Math.min(reach, (boss.bottom() - from.y) / boss.heading.y);
        if (reach < HELD_TIP + 1) return 0;
        var end = from.add(boss.heading.scale(reach));
        var hit = world.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
        return (float)from.distanceTo(hit.getLocation());
    }

    // The point stops in the water. The guard closes the gap until the haft is in reach again.
    static float pursuit(float age, float reach) {
        return (reach - HELD_TIP) * Curve.ease(age, CHASE, CATCH);
    }

    static float tip(Move move, float age, float reach) {
        if (move == Move.PURSUIT) return reach - pursuit(age, reach);
        return Mth.lerp(Mth.clamp((age - RELEASE) / (LAND - RELEASE), 0, 1), HELD_TIP, reach);
    }

    @Override void afterMove(ServerLevel world, Vec3 previousCenter, boolean blocked) {
        if (boss.move() != Move.DASH && boss.move() != Move.PURSUIT) return;
        if (blocked) {
            boss.begin(Move.RECOVER);
            return;
        }
        if (boss.move() == Move.DASH) {
            boss.strike(world, THRUST, BossBalance.Hit.HEAVY, this::halberdHits);
        } else {
            var back = previousCenter.subtract(boss.getBoundingBox().getCenter());
            boss.strike(world, BASH, BossBalance.Hit.HEAVY, delta -> halberdHits(delta)
                    || Space3.swept(delta.x, delta.y, delta.z, back.x, back.y, back.z, 1));
        }
    }

    boolean halberdHits(Vec3 delta) {
        float age = boss.elapsed(0);
        var direction = boss.heading;
        var axis = new Space3(direction.x, direction.y, direction.z);
        return switch (boss.move()) {
            case DASH -> axis.hits(THRUST, age, delta.x, delta.y, delta.z);
            case THROW -> {
                var atBlade = delta.subtract(direction.scale(tip(Move.THROW, age, boss.reach())));
                yield axis.hits(BLADE, age, atBlade.x, atBlade.y, atBlade.z);
            }
            case PURSUIT -> axis.hits(BASH, age, delta.x, delta.y, delta.z);
            default -> false;
        };
    }

    static float wavePitch(int age) {
        return age < RING_TICKS ? -11 : 20;
    }

    private static double waveRadius(int age) {
        // Keep the inner dodge timing, then cover the outer water without gaps between samples.
        int step = 1 + age % RING_TICKS;
        return .82 * step + Math.max(0, step - 10);
    }

    static Cue waveAt(int age, boolean second) {
        if (age < 0 || age >= Move.WAVE.ticks || age >= RING_TICKS && !second) return null;
        double radius = waveRadius(age);
        int pulse = age / RING_TICKS;
        return new Cue(pulse, 0, pulse * RING_TICKS, (pulse + 1) * RING_TICKS,
                new Pattern.Arc(Math.max(0, radius - .96), radius + .96), 9, 1.15);
    }

    private void wave(ServerLevel world, int age) {
        var ring = waveAt(age, boss.doubleWave());
        if (ring == null) return;
        if (age == RING_TICKS) boss.playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.2f, 1.15f);
        var plane = Space3.forward(boss.getYRot(), wavePitch(age));
        boss.strike(world, ring, BossBalance.Hit.UNBLOCKABLE, delta -> plane.hits(ring, age, delta.x, delta.y, delta.z));
    }

    @Override void effects(int age) {
        var origin = boss.getBoundingBox().getCenter();
        if (boss.move() == Move.WAVE && age % 2 == 0 && waveAt(age, boss.doubleWave()) != null) {
            var plane = Space3.forward(boss.getYRot(), wavePitch(age));
            double radius = waveRadius(age);
            int count = 10 + (int)(radius * 2);
            for (int i = 0; i < count; i++) {
                double angle = 2 * Math.PI * i / count;
                var p = plane.local(radius * Math.cos(angle), radius * Math.sin(angle), 0);
                boss.level().addParticle(ParticleTypes.BUBBLE, origin.x + p.x(), origin.y + p.y(), origin.z + p.z(), 0, .01, 0);
            }
        } else if (boss.move() == Move.SHELL && age >= 8 && age < 30) {
            var plane = Space3.forward(boss.getYRot(), wavePitch(0));
            var p = plane.local(3.6 * Math.cos(age * 2.4), 3.6 * Math.sin(age * 2.4), 0);
            boss.level().addParticle(ParticleTypes.BUBBLE, origin.x + p.x(), origin.y + p.y(), origin.z + p.z(),
                    -p.x() * .15, -p.y() * .15, -p.z() * .15);
        } else if ((boss.move() == Move.AIM && age >= 16) || (boss.move() == Move.THROW && age >= LOCK)) {
            var axis = Space3.forward(boss.getYRot(), boss.guardPitch());
            double distance = boss.move() == Move.THROW && age >= RELEASE ? tip(Move.THROW, age, boss.reach()) : 1.4;
            var p = axis.local(0, distance, 0);
            boss.level().addParticle(ParticleTypes.BUBBLE_COLUMN_UP, origin.x + p.x(), origin.y + p.y(), origin.z + p.z(), 0, .03, 0);
        }
    }
}
