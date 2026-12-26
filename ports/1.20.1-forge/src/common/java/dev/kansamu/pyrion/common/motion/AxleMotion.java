package dev.kansamu.pyrion.common.motion;

/**
 * Signed RPM, integrated analytically so a network only needs to send changes.
 *
 * <p>This class intentionally contains no Minecraft or loader types. A platform
 * block entity can store it and render it through its own client adapter.</p>
 */
public record AxleMotion(long start, float degrees, float initialRpm, float targetRpm) {
    public static final AxleMotion REST = new AxleMotion(0, 0, 0, 0);
    private static final float RAMP = 12f;

    public float rpm(long now) {
        float t = clamp((now - start) / RAMP, 0f, 1f);
        return initialRpm + (targetRpm - initialRpm) * t * t * (3 - 2 * t);
    }

    public float angle(long now, float partial) {
        return angleAt(now + (double) partial);
    }

    public float angleAt(double time) {
        double ticks = Math.max(0, time - start);
        double t = Math.min(1, ticks / RAMP);
        double integrated = RAMP * (initialRpm * t
                + (targetRpm - initialRpm) * t * t * t * (1 - t / 2));
        integrated += Math.max(0, ticks - RAMP) * targetRpm;
        return (float) ((degrees + integrated * .3) % 360);
    }

    public AxleMotion change(long now, float rpm, boolean blocked) {
        if (blocked) {
            return targetRpm == 0 && initialRpm == 0
                    ? this
                    : new AxleMotion(now, angle(now, 0), 0, 0);
        }
        return rpm == targetRpm
                ? this
                : new AxleMotion(now, angle(now, 0), rpm(now), rpm);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
