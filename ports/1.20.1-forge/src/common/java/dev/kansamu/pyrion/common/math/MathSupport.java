package dev.kansamu.pyrion.common.math;

/** Small loader-neutral mathematical helpers shared by deterministic models. */
public final class MathSupport {
    private MathSupport() {
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Cubic smoothstep over the inclusive interval {@code [start, end]}.
     *
     * <p>The clamping and polynomial match the original world model's fade
     * function while keeping the shared layer independent of Minecraft's
     * {@code Mth} class.</p>
     */
    public static double fade(double value, double start, double end) {
        double t = clamp((value - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
