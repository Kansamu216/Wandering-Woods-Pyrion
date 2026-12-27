package dev.kansamu.pyrion.forge.integration;

/**
 * Create compatibility-layer entry.
 *
 * <p>This adapter only records that the small Create API surface used by the
 * port is present. It does not replace Create machines, registries or Ponder.</p>
 */
public final class CreateCompatibility {
    public static final String MOD_ID = "create";
    private static final String CREATE_CLASS = "com.simibubi.create.Create";

    private CreateCompatibility() {
    }

    public static OptionalCompatibilityEntry registerIfAvailable() {
        boolean loaded = OptionalApiRuntimeProbe.isModLoaded(MOD_ID);
        boolean apiPresent = loaded
                && OptionalApiRuntimeProbe.hasClass(CREATE_CLASS)
                && OptionalApiRuntimeProbe.hasStaticField(CREATE_CLASS, "ID")
                && OptionalApiRuntimeProbe.hasMethod(CREATE_CLASS, "asResource", String.class);
        return OptionalCompatibilityRegistry.register(
                MOD_ID,
                "pyrion_create_compatibility",
                loaded,
                apiPresent,
                apiPresent ? "Create API surface detected" : "Create API surface unavailable");
    }
}
