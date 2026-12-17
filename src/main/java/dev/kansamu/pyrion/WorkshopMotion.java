package dev.kansamu.pyrion;

/** Four lifting cycles per standard batch, with a fixed five-tick gravity stroke. */
final class WorkshopMotion {
    private static final int STROKES = 4;
    private static final int FALL_TICKS = 5;
    private WorkshopMotion() {}

    // A model's positive X points into the machine. Native shafts rotate about positive world X or Z.
    static float localInputAngle(net.minecraft.core.Direction outward, float degrees) {
        return -outward.getAxisDirection().getStep() * degrees;
    }

    // In the side elevation, the crankpin orbits (z=8, y=8) and the slider runs at z=11.
    record Bellows(float pinZ, float pinY, float sliderY) {}

    static Bellows bellows(float degrees) {
        double radians = Math.toRadians(degrees);
        double z = 8 + 2.75 * Math.sin(radians);
        double y = 8 + 2.75 * Math.cos(radians);
        double offset = 11 - z;
        double slider = y + Math.sqrt(13 * 13 - offset * offset);
        return new Bellows((float) z, (float) y, (float) slider);
    }

    // Keep the handle on the exposed end when the crank was placed on the floor.
    static net.minecraft.core.Direction handleDirection(net.minecraft.core.Direction facing,
                                                       boolean inFront, boolean behind) {
        return inFront && !behind ? facing.getOpposite() : facing;
    }

    // The sliding dog clears the drive plate at release. It returns as the hammer seats.
    static float clutchTravel(float phase, int duration, boolean working) {
        if (!working || duration < 40 || phase >= 1) return 0;
        float work = phase * duration;
        int stroke = Math.min(STROKES - 1, (int) work * STROKES / duration);
        float elapsed = work - boundary(stroke, duration);
        float toRelease = boundary(stroke + 1, duration) - FALL_TICKS - work;
        float engaged = Math.clamp(Math.min(elapsed, toRelease) / 1.5f, 0f, 1f);
        return engaged * engaged * (3 - 2 * engaged);
    }

    // The nozzle meets the billet after the bell seats. Closing it cuts the moving stream immediately.
    static float injection(float phase, boolean running) {
        if (!running || phase <= .32f || phase >= .74f) return 0;
        return Math.min(1f, Math.min((phase - .32f) / .04f, (.74f - phase) / .06f));
    }

    static float infusedWidth(float phase) {
        return 3f * Math.clamp((phase - .36f) / .32f, 0f, 1f);
    }

    private static int boundary(int stroke, int duration) {
        return Math.ceilDiv(stroke * duration, STROKES);
    }

    private static int nextHit(int work, int duration) {
        return boundary(work * STROKES / duration + 1, duration);
    }

    // Fixed-point lift work. Stop precisely at the latch even at high shaft speeds.
    static final int UNIT = 1000;
    static int step(int work, int fraction, int duration, float rpm) {
        if (released(work, duration)) return UNIT;
        if (!Float.isFinite(rpm) || rpm == 0) return 0;
        if (duration < 40) return UNIT;
        int next = nextHit(work, duration);
        int toLatch = (next - FALL_TICKS - work) * UNIT - fraction;
        int lift = Math.clamp(Math.round(Math.abs(rpm) * (UNIT / 10f)), 1, 2 * UNIT);
        return Math.min(lift, toLatch);
    }

    static boolean strikesAfter(int work, int duration) {
        return work + 1 == nextHit(work, duration);
    }

    static boolean released(int work, int duration) {
        return duration >= 40 && nextHit(work, duration) - work <= FALL_TICKS;
    }

    // Model units, from the front-left corner of the entire three-wide machine.
    static final float BILLET_X = 32.5f, BILLET_Y = 19.75f, BILLET_Z = 16;
    static final float ANVIL_Y = 19.01f, REST = 17f;

    static net.minecraft.world.phys.Vec3 impact(net.minecraft.core.BlockPos root, net.minecraft.core.Direction front) {
        return root.getCenter().relative(front.getClockWise(), (BILLET_X - 24) / 16)
                .relative(front.getOpposite(), (BILLET_Z - 8) / 16).add(0, (BILLET_Y - 8) / 16, 0);
    }

    static final int PIN_X = 9, PIN_Y = 24;
    // The die rocks on a wrist pin at the end of the haft. It seats flat for the last few degrees.
    static final int WRIST_X = 27;
    static final float CONTACT = (float) Math.toDegrees(Math.asin((BILLET_Y - 19.0) / (WRIST_X - PIN_X)));

    static float wristCorrection(float angle) {
        // Ease the shoe onto its stop before it touches the blank, then let the haft keep moving.
        float blend = Math.clamp((angle - 12f) / 12f, 0f, 1f);
        return -angle * (1 - blend * blend * (3 - 2 * blend));
    }
    static final float PEAK = 40.5f;

    // A rocker keyed to the cross pin drives a rigid connecting rod on the front of the trestle.
    static final float HUB_X = 3.3f, HUB_Y = 8, THROW = 2.15f, ROD_LENGTH = 14.05f;
    record Linkage(float heelX, float heelY, float crankX, float crankY) {}

    static Linkage linkage(float angle) {
        double radians = Math.toRadians(angle);
        double x = PIN_X - 6 * Math.cos(radians);
        double y = PIN_Y - 6 * Math.sin(radians);
        double dx = x - HUB_X, dy = y - HUB_Y;
        double distance = Math.hypot(dx, dy);
        // Intersect the eccentric circle with the rod circle. Keep the pin on the outboard branch.
        double along = (distance * distance + THROW * THROW - ROD_LENGTH * ROD_LENGTH) / (2 * distance);
        double side = Math.sqrt(Math.max(0, THROW * THROW - along * along));
        return new Linkage((float) x, (float) y,
                (float) (HUB_X + (along * dx - side * dy) / distance),
                (float) (HUB_Y + (along * dy + side * dx) / distance));
    }

    // Each outline is a struck shape. Model units are sixteenths of a block.
    record Billet(float width, float depth, float height, float bevel) {}
    private static final Billet[] STEEL = {
            new Billet(6.5f, 4.5f, 3.5f, .85f),
            new Billet(7.6f, 5.3f, 2.65f, .73f),
            new Billet(8.8f, 6.1f, 1.92f, .55f),
            new Billet(10.1f, 7.1f, 1.28f, .35f),
            new Billet(11.5f, 8.2f, .72f, .17f)
    };

    static Billet billet(int strikes) { return STEEL[Math.clamp(strikes, 0, STROKES)]; }

    static Billet forming(int stage, float elapsed) {
        var target = billet(stage);
        if (stage == 0 || elapsed >= 1) return target;
        var from = billet(stage - 1);
        float t = 1 - (1 - elapsed) * (1 - elapsed);
        return new Billet(from.width + (target.width - from.width) * t,
                from.depth + (target.depth - from.depth) * t,
                from.height + (target.height - from.height) * t,
                from.bevel + (target.bevel - from.bevel) * t);
    }

    static float contactAngle(float thickness) {
        return (float)Math.toDegrees(Math.asin((ANVIL_Y + thickness - 19.0) / (WRIST_X - PIN_X)));
    }

    static float forgingAngle(float phase, int duration, float thickness) {
        float elapsed = phase * duration;
        float rise = boundary(1, duration) - FALL_TICKS;
        if (rise > 0 && elapsed < rise) {
            return REST + (PEAK - REST) * smooth(elapsed / (.86f * rise));
        }
        float contact = contactAngle(thickness);
        return contact + (PEAK - contact) * lift(phase, duration);
    }

    static float recovery(float ticks, float thickness) {
        float contact = contactAngle(thickness);
        float rebound = Math.clamp((ticks - .65f) / 2.3f, 0f, 1f);
        return contact + 8 * rebound * (1 - rebound) + (REST - contact) * smooth((ticks - 3) / 6);
    }

    private static float smooth(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    static int strikes(float phase, int duration) {
        if (duration <= 0) return 0;
        float elapsed = phase * duration;
        int work = (int) (elapsed + Math.ulp(elapsed));
        int completed = 0;
        while (completed < STROKES && work >= boundary(completed + 1, duration)) completed++;
        return completed;
    }


    static float lift(float phase, int duration) {
        if (duration <= 0 || phase <= 0 || phase >= 1) return 0;
        float work = phase * duration;
        // Recover exact tick boundaries after the renderer normalizes work to a float.
        int nearest = Math.round(work);
        if (Math.abs(work - nearest) <= Math.ulp(work)) work = nearest;
        if (work >= duration) return 0;
        int stroke = (int) work * STROKES / duration;
        int start = boundary(stroke, duration);
        int period = boundary(stroke + 1, duration) - start;
        float tick = work - start;
        float drop = duration >= 40 ? FALL_TICKS : Math.min(FALL_TICKS, period * .45f);
        float rise = period - drop;
        if (tick >= rise) {
            float t = (tick - rise) / drop;
            return 1 - t * t * (.55f + .45f * t);
        }
        // Seat the die, let the haft flex once, then engage the hoist.
        float hold = Math.min(1, rise * .08f);
        float pickup = Math.min(3.2f, rise * .28f);
        if (tick <= hold) return 0;
        if (tick < pickup) {
            float t = (tick - hold) / (pickup - hold);
            return .19f * t * (1 - t);
        }
        float t = Math.min(1, (tick - pickup) / (rise * .84f - pickup));
        return t * t * (3 - 2 * t);
    }
}
