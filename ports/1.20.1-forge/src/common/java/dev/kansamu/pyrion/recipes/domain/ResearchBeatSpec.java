package dev.kansamu.pyrion.recipes.domain;

public record ResearchBeatSpec(int tick, int cell, String motion, int duration) {
    public static final int MAX_MOTION_LENGTH = 64;

    public ResearchBeatSpec {
        if (tick < 0 || tick > 400) {
            throw new IllegalArgumentException("research beat tick must be between 0 and 400");
        }
        if (cell < 0 || cell > 31) {
            throw new IllegalArgumentException("research beat cell must be between 0 and 31");
        }
        if (motion == null || motion.isBlank()) {
            throw new IllegalArgumentException("research beat motion must be non-empty");
        }
        if (motion.length() > MAX_MOTION_LENGTH) {
            throw new IllegalArgumentException("research beat motion must be at most " + MAX_MOTION_LENGTH + " characters");
        }
        if (duration < 1 || duration > 63) {
            throw new IllegalArgumentException("research beat duration must be between 1 and 63");
        }
    }
}
