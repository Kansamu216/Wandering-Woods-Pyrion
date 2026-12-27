package dev.kansamu.pyrion.forge.integration;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bootstrap for the Forge 1.20.1 optional compatibility layer.
 *
 * <p>Each adapter is deliberately small. The bootstrap records availability in
 * a Pyrion-owned registry and never assumes that an optional mod is installed.
 * It does not implement complete Create, Flywheel, Curios or JEI integration.</p>
 */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PyrionOptionalIntegration {
    private static final Logger LOGGER = LoggerFactory.getLogger(PyrionIds.MOD_ID + ".integration");
    private static boolean initialized;

    private PyrionOptionalIntegration() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(PyrionOptionalIntegration::initialize);
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }

        CreateCompatibility.registerIfAvailable();
        FlywheelCompatibility.registerIfAvailable();
        CuriosCompatibility.registerIfAvailable();
        JeiCompatibility.registerIfAvailable();
        initialized = true;

        for (OptionalCompatibilityEntry entry : OptionalCompatibilityRegistry.entries()) {
            LOGGER.info("Optional compatibility layer {} for {}", status(entry), entry.modId());
        }
    }

    public static synchronized boolean isInitialized() {
        return initialized;
    }

    private static String status(OptionalCompatibilityEntry entry) {
        if (entry.active()) {
            return "active";
        }
        if (!entry.modLoaded()) {
            return "inactive, optional mod absent";
        }
        return "inactive, API surface unavailable";
    }
}
