package dev.kansamu.pyrion;

import net.minecraft.world.phys.Vec3;

/** Server-only. Record displacement during telegraphs, before impact or knockback.
 * Side is relative to the warned lane, even when a new attack comes from the other bank. */
final class LossaFootwork {
    private int player = -1, samples, high, low, still;
    private long last, readAt, expiry;
    private Vec3 previous, start, side, speed = Vec3.ZERO;
    private int vertical, lateral;
    private boolean watchingDash;
    private double dashSide;
    private long dashExpiry;

    void reset() {
        player = -1;
        samples = high = low = still = vertical = lateral = 0;
        watchingDash = false;
        dashSide = 0;
        start = previous = null;
        speed = Vec3.ZERO;
    }

    void observe(long tick, int id, Vec3 position, double height) {
        if (player != id || last + 1 != tick || previous == null || previous.distanceToSqr(position) > 9) reset();
        player = id;
        last = tick;
        if (previous != null) {
            Vec3 step = position.subtract(previous);
            speed = speed.lerp(step, .18);
            still = step.lengthSqr() < .0036 ? Math.min(still+1, 40) : Math.max(0, still-3);
        }
        previous = position;
        samples = Math.min(40, samples + 1);
        high = height > 1.25 ? Math.min(24, high+1) : Math.max(0, high-2);
        low = height < -1.25 ? Math.min(24, low+1) : Math.max(0, low-2);
        if (tick >= expiry) vertical = lateral = 0;
        if (start != null && tick >= readAt) {
            var delta = position.subtract(start);
            if (watchingDash) {
                // A dive and a fan require different escapes. Never treat one as evidence for the other.
                double shift = delta.dot(side);
                dashSide = Math.abs(shift) >= .8 ? Math.clamp(shift * .95, -2.25, 2.25) : 0;
                dashExpiry = tick + 540;
            } else {
                vertical = trend(vertical, delta.y);
                lateral = trend(lateral, delta.dot(side));
                expiry = tick + 440;
            }
            start = null;
        }
    }

    void warnDash(Vec3 axis) {
        warning(axis, 14);
        watchingDash = true;
    }

    Vec3 intercept(Vec3 axis, double limit) {
        if (last < dashExpiry && dashSide != 0)
            return LossaDuet.across(axis).scale(Math.clamp(dashSide, -limit, limit));
        return moving() ? LossaDuet.limit(speed.scale(9), limit) : Vec3.ZERO;
    }

    void warning(Vec3 axis, int span) {
        watchingDash = false;
        if (previous == null) return;
        start = previous;
        side = LossaDuet.across(axis);
        readAt = last + span;
    }

    private static int trend(int old, double delta) {
        if (Math.abs(delta) < .75) return 0;
        int sign = delta > 0 ? 1 : -1;
        return sign * (old * sign > 0 ? 2 : 1);
    }

    int depth() { return vertical / 2; }
    int strafe() { return lateral / 2; }
    boolean hovering() { return still >= 14; }
    boolean aboveOrBelow() { return high >= 12 || low >= 12; }
    boolean moving() { return samples >= 12 && speed.lengthSqr() > .009; }
    boolean watching(int id) { return player == id && samples >= 12; }

    Vec3 lead(Vec3 axis, double limit) {
        if (samples < 12) return Vec3.ZERO;
        var bias = LossaDuet.across(axis).scale(strafe()).add(0, depth(), 0);
        return LossaDuet.limit(bias.lengthSqr() > 0 ? bias.scale(limit) : moving() ? speed.scale(9) : Vec3.ZERO, limit);
    }
}
