package dev.kansamu.pyrion;

/** Signed RPM, integrated analytically so a network only needs to send changes. */
record AxleMotion(long start, float degrees, float initialRpm, float targetRpm) {
    static final AxleMotion REST = new AxleMotion(0, 0, 0, 0);
    private static final float RAMP = 12f;

    float rpm(long now) {
        float t = Math.clamp((now - start) / RAMP, 0f, 1f);
        return initialRpm + (targetRpm - initialRpm) * t * t * (3 - 2 * t);
    }

    float angle(long now, float partial) {
        return angleAt(now + (double) partial);
    }

    float angleAt(double time) {
        double ticks = Math.max(0, time - start);
        double t = Math.min(1, ticks / RAMP);
        double integrated = RAMP * (initialRpm * t + (targetRpm - initialRpm) * t*t*t * (1 - t/2));
        integrated += Math.max(0, ticks - RAMP) * targetRpm;
        return (float) ((degrees + integrated * .3) % 360);
    }

    AxleMotion change(long now, float rpm, boolean blocked) {
        if (blocked) return targetRpm == 0 && initialRpm == 0 ? this : new AxleMotion(now, angle(now, 0), 0, 0);
        return rpm == targetRpm ? this : new AxleMotion(now, angle(now, 0), rpm(now), rpm);
    }
}
