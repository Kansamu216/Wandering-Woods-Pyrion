package dev.kansamu.pyrion.forge.integration;

/**
 * Flywheel compatibility-layer entry.
 *
 * <p>This adapter detects the Flywheel API namespace only. It does not install
 * Flywheel rendering, visuals or backend ownership.</p>
 */
public final class FlywheelCompatibility {
    public static final String MOD_ID = "flywheel";
    private static final String FLYWHEEL_CLASS = "dev.engine_room.flywheel.api.Flywheel";

    private FlywheelCompatibility() {
    }

    public static OptionalCompatibilityEntry registerIfAvailable() {
        boolean loaded = OptionalApiRuntimeProbe.isModLoaded(MOD_ID);
        boolean apiPresent = loaded
                && OptionalApiRuntimeProbe.hasClass(FLYWHEEL_CLASS)
                && OptionalApiRuntimeProbe.hasStaticField(FLYWHEEL_CLASS, "ID");
        return OptionalCompatibilityRegistry.register(
                MOD_ID,
                "pyrion_flywheel_compatibility",
                loaded,
                apiPresent,
                apiPresent ? "Flywheel API surface detected" : "Flywheel API surface unavailable");
    }
}
