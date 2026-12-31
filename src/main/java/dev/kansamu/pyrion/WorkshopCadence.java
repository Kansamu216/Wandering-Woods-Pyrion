package dev.kansamu.pyrion;

/** Client-side reduction between a Create shaft and the visible workshop mechanism. */
final class WorkshopCadence {
    private static final double KNEE = 32, LIMIT = 72, RAMP_TICKS = 4;
    private double start, degrees, initial, target;

    static double visualRpm(float rpm) {
        if (!Float.isFinite(rpm)) return 0;
        double excess = Math.abs(rpm) - KNEE;
        if (excess <= 0) return rpm;
        double range = LIMIT - KNEE;
        return Math.copySign(KNEE + range * (excess / (excess + range)), rpm);
    }

    WorkshopCadence(double time, float angle, float rpm) {
        start = time;
        degrees = angle;
        initial = target = visualRpm(rpm);
    }

    // Integrate the ramp analytically. Shadow, Flywheel and direct passes may sample the
    // same pose more than once. Neither frame count nor absolute world age affects speed.
    float sample(double time, float rpm) {
        double elapsed = Math.max(0, time - start);
        double ramp = Math.min(elapsed, RAMP_TICKS);
        double speed = initial + (target - initial) * (ramp / RAMP_TICKS);
        double travel = (initial + speed) * .5 * ramp + target * (elapsed - ramp);
        double angle = (degrees + travel * .3) % 360;
        double next = visualRpm(rpm);
        if (next != target) {
            start = time;
            degrees = angle;
            initial = speed;
            target = next;
        }
        return (float) angle;
    }
}
