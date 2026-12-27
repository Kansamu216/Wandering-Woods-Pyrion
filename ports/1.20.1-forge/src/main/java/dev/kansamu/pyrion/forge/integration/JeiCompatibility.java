package dev.kansamu.pyrion.forge.integration;

/**
 * JEI compatibility-layer entry.
 *
 * <p>The opt-in JEI probe still verifies compilation against the JEI API. This
 * runtime adapter only detects the plugin contract and records availability.
 * It does not claim to provide a complete JEI category or recipe takeover.</p>
 */
public final class JeiCompatibility {
    public static final String MOD_ID = "jei";
    private static final String JEI_PLUGIN_CLASS = "mezz.jei.api.IModPlugin";
    private static final String JEI_ANNOTATION_CLASS = "mezz.jei.api.JeiPlugin";

    private JeiCompatibility() {
    }

    public static OptionalCompatibilityEntry registerIfAvailable() {
        boolean loaded = OptionalApiRuntimeProbe.isModLoaded(MOD_ID);
        boolean apiPresent = loaded
                && OptionalApiRuntimeProbe.hasClass(JEI_PLUGIN_CLASS)
                && OptionalApiRuntimeProbe.hasClass(JEI_ANNOTATION_CLASS);
        return OptionalCompatibilityRegistry.register(
                MOD_ID,
                "pyrion_jei_compatibility",
                loaded,
                apiPresent,
                apiPresent ? "JEI plugin API surface detected" : "JEI plugin API surface unavailable");
    }
}
