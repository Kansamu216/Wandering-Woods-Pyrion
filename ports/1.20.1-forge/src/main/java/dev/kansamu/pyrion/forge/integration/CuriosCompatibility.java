package dev.kansamu.pyrion.forge.integration;

/**
 * Curios compatibility-layer entry.
 *
 * <p>The entry checks the Curios slot API without linking Curios classes into
 * the base mod. Slot contents and capability behavior remain owned by Curios.</p>
 */
public final class CuriosCompatibility {
    public static final String MOD_ID = "curios";
    private static final String CURIOS_API_CLASS = "top.theillusivec4.curios.api.CuriosApi";

    private CuriosCompatibility() {
    }

    public static OptionalCompatibilityEntry registerIfAvailable() {
        boolean loaded = OptionalApiRuntimeProbe.isModLoaded(MOD_ID);
        boolean apiPresent = loaded
                && OptionalApiRuntimeProbe.hasClass(CURIOS_API_CLASS)
                && OptionalApiRuntimeProbe.hasStaticField(CURIOS_API_CLASS, "MODID")
                && OptionalApiRuntimeProbe.hasMethod(CURIOS_API_CLASS, "getSlot", String.class);
        return OptionalCompatibilityRegistry.register(
                MOD_ID,
                "pyrion_curios_compatibility",
                loaded,
                apiPresent,
                apiPresent ? "Curios slot API surface detected" : "Curios slot API surface unavailable");
    }
}
