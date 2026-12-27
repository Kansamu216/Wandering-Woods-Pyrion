package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.integration.OptionalCompatibilityEntry;
import dev.kansamu.pyrion.forge.integration.OptionalCompatibilityRegistry;
import dev.kansamu.pyrion.forge.integration.PyrionOptionalIntegration;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Runtime checks for the optional compatibility layer.
 *
 * <p>The test suite intentionally works when all four optional mods are absent.
 * It validates Pyrion's internal entries and never references optional API
 * types directly.</p>
 */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeOptionalIntegrationGameTests {
    private static final Map<String, String> EXPECTED_ADAPTERS = Map.of(
            "create", "pyrion_create_compatibility",
            "flywheel", "pyrion_flywheel_compatibility",
            "curios", "pyrion_curios_compatibility",
            "jei", "pyrion_jei_compatibility");

    private PyrionForgeOptionalIntegrationGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_optional_integration")
    public static void optionalCompatibilityLayerInitializesSafely(GameTestHelper test) {
        PyrionOptionalIntegration.initialize();
        if (!PyrionOptionalIntegration.isInitialized()) {
            test.fail("Optional compatibility layer did not initialize");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_optional_integration")
    public static void optionalCompatibilityEntriesAreComplete(GameTestHelper test) {
        PyrionOptionalIntegration.initialize();
        Set<String> actualIds = OptionalCompatibilityRegistry.entries().stream()
                .map(OptionalCompatibilityEntry::modId)
                .collect(Collectors.toSet());
        if (!actualIds.equals(EXPECTED_ADAPTERS.keySet())) {
            test.fail("Unexpected optional compatibility IDs: " + actualIds);
        }
        for (OptionalCompatibilityEntry entry : OptionalCompatibilityRegistry.entries()) {
            String expectedAdapter = EXPECTED_ADAPTERS.get(entry.modId());
            if (!expectedAdapter.equals(entry.adapterId())) {
                test.fail("Unexpected adapter for " + entry.modId() + ": " + entry.adapterId());
            }
            if (entry.active() && !entry.modLoaded()) {
                test.fail("An active adapter must have a loaded mod: " + entry.modId());
            }
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_optional_integration")
    public static void absentOptionalApisRemainInactiveWithoutCrashing(GameTestHelper test) {
        PyrionOptionalIntegration.initialize();
        long invalidStateCount = OptionalCompatibilityRegistry.entries().stream()
                .filter(entry -> entry.active() && !entry.modLoaded())
                .count();
        if (invalidStateCount != 0) {
            test.fail("Optional compatibility state is inconsistent: " + invalidStateCount);
        }
        test.succeed();
    }
}
