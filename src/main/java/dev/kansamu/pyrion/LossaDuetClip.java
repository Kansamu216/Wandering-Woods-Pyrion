package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.world.phys.Vec3;

/** Authored duet clips shared by pose, contact, wave and camera sampling. */
final class LossaDuetClip {
    record Sample(float clasp, float orbit, float release, float emphasis) {}
    record Shot(Vec3 focus, double width, double azimuth, double elevation, double roll) {}

    private LossaDuetClip() {}

    static Sample sample(Move move, float age) {
        if (move == Move.PAS) {
            float orbit = Curve.hold(age, 28, 39, 74, 86);
            float release = Curve.hold(age, 72, 82, 106, 112);
            return new Sample(grip(move,age), orbit, release, .78f + .22f * Curve.hold(age, 0, 8, 22, 34));
        }
        if (move == Move.REPRISE) {
            float release = Curve.hold(age, 0, 8, 23, 34);
            return new Sample(grip(move,age), 0, release,
                    .84f + .16f * Curve.hold(age, 24, 36, 53, 64));
        }
        if (move == Move.SPIRAL) {
            float emphasis = Curve.hold(age, 0, 12, 24, 45);
            return new Sample(0, emphasis, 0, emphasis);
        }
        if (move.blades()>0 || move == Move.TAIL_SWEEP) {
            float emphasis = Curve.hold(age, 0, 10, move.blades()>0 ? 63 : 58, move.ticks);
            return new Sample(0, 0, 0, emphasis);
        }
        return new Sample(0, 0, 0, 0);
    }

    static float gather(Move move, float age) {
        return move == Move.PAS
                ? Math.max(Curve.hold(age, 0, 7, 25, 39), Curve.hold(age, 72, 85, 96, 109))
                : move == Move.REPRISE ? Curve.hold(age, 24, 40, 54, 64) : 0;
    }

    static float grip(Move move, float age) {
        return move == Move.PAS
                ? Math.max(Curve.hold(age, 4, 9, 25, 30), Curve.hold(age, 80, 87, 96, 101))
                : move == Move.REPRISE ? Curve.hold(age, 36, 43, 54, 59) : 0;
    }

    static float turn(Move move, float age) {
        return move == Move.PAS ? Curve.hold(age, 34, 46, 72, 84) : 0;
    }

    static int bladeRelease(int index) {
        return 14 + Math.max(0, Math.min(2, index)) * 11;
    }

    // Both ribbons meet at the clasp, then share this same lip on the locked hit plane.
    // u goes from each outside hand (0) to the common centre (1).
    static Vec3 crest(Vec3 rim, Vec3 normal, double u, double after, boolean cut) {
        double curl = Math.sin(u * Math.PI * .5);
        double lift = (cut ? .28 : .56) * curl * (.88 + .12 * Math.cos(9*(1-u) - after*.5));
        return rim.add(normal.scale(lift));
    }

    /** Offline camera. Let the pair pass each other in the wide turns. Follow the
     * line between them on close holds, without a tangent reversal at the swap. */
    static Shot shot(double tick) {
        Vec3 a = LossaDuet.path(0, tick), b = LossaDuet.path(1, tick);
        Vec3 delta = b.subtract(a);
        float t = (float)((tick % LossaDuet.PERIOD + LossaDuet.PERIOD) % LossaDuet.PERIOD);
        double orbit = Curve.hold(t, 24, 39, 72, 88);
        double returnTurn = Curve.hold(t, 334, 348, 365, 382);
        double solo = Curve.hold(t, 112, 166, 322, 355);
        double close = Math.max(Curve.hold(t, 0, 10, 21, 36),
                Math.max(Curve.hold(t, 70, 86, 93, 107), Curve.hold(t, 366, 380, 389, 400)));
        double pass = Curve.ease(t, 32, 77);
        double offset = .32 * Math.sin(tick * Math.TAU / 80) * (1 - solo)
                + .7 * solo - Math.TAU * pass;
        double az = Math.atan2(-delta.z, delta.x) + offset;
        double el = .19 + .46*orbit + .35*returnTurn + .075*close - .065*solo;
        // Project separation onto the camera axes. Include head/foot room as well
        // as the horizontal margin so the outer caster stays visible at full reach.
        double x = delta.x*Math.cos(az) - delta.z*Math.sin(az);
        double y = delta.y*Math.cos(el) - Math.sin(el)*(delta.x*Math.sin(az) + delta.z*Math.cos(az));
        double minWidth = Math.max(Math.abs(x)+3.4, (Math.abs(y)+3.0)*16/9);
        double base = 7.15 - 1.22*close + 2.25*orbit + 9.35*solo;
        double width = (base + minWidth + Math.hypot(base-minWidth,.95))*.5;
        Vec3 focus = a.lerp(b,.5).add(0,.07 + .08*close,0);
        return new Shot(focus, width, az, el, .32 * Math.sin(offset) * orbit);
    }
}
