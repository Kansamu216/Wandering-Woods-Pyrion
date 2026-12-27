package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.forge.PyrionForgeEntityRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Non-fatal client parity audit. It records missing optional presentation
 * assets and keeps the client alive through partial resource packs.
 */
public final class PyrionForgeClientParityChecks {
    private static final Logger LOGGER = LoggerFactory.getLogger(PyrionIds.MOD_ID + ".client");

    private PyrionForgeClientParityChecks() {
    }

    public static void logStartupReport() {
        try {
            String report = run();
            LOGGER.info("Pyrion Forge client parity: {}", report);
        } catch (RuntimeException exception) {
            LOGGER.warn("Pyrion Forge client parity audit was skipped during resource reload", exception);
        }
    }

    public static String run() {
        int registrySlots = 0;
        registrySlots += present(PyrionForgeEntityRegistries.WOODLAND_FAUNA);
        registrySlots += present(PyrionForgeEntityRegistries.CROWN_STAG);
        registrySlots += present(PyrionForgeEntityRegistries.FORGE_GOLEM);
        registrySlots += present(PyrionForgeEntityRegistries.LOSSA_EEL);
        registrySlots += present(PyrionForgeEntityRegistries.LOSSA_MARLIN);
        registrySlots += present(PyrionForgeEntityRegistries.LOSSA_GUARDIAN);
        registrySlots += present(PyrionForgeEntityRegistries.TRENCHJAW);
        registrySlots += present(PyrionForgeMachineRegistries.KILN_BLOCK_ENTITY);
        registrySlots += present(PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY);
        registrySlots += present(PyrionForgeMachineRegistries.FORGING_TABLE_BLOCK_ENTITY);
        registrySlots += present(PyrionForgeMachineRegistries.ASSEMBLY_TABLE_BLOCK_ENTITY);
        registrySlots += present(PyrionForgeMachineRegistries.BREW_POT_BLOCK_ENTITY);
        registrySlots += present(PyrionForgeRegistries.TANK_BLOCK_ENTITY.get());

        int textures = 0;
        textures += resource("textures/entity/woodland_fauna.png");
        textures += resource("textures/entity/bark_boar.png");
        textures += resource("textures/entity/lossa_guard.png");
        textures += resource("textures/entity/rift_eel.png");
        textures += resource("textures/entity/sunfin_marlin.png");
        textures += resource("textures/entity/trenchjaw.png");

        int particleJson = 0;
        for (String id : new String[]{
                "condensate", "pipe_glint", "forge_spark", "blade_wave", "veil_moth",
                "fruit_ascent", "rising_fruit", "drift_seed", "grove_firefly", "cap_spore"}) {
            particleJson += resource("particles/" + id + ".json");
        }
        return "registrations=" + registrySlots + "/13, textures=" + textures + "/6, particle_json="
                + particleJson + "/10, fallback=enabled";
    }

    private static int present(Object value) {
        return value == null ? 0 : 1;
    }

    private static int resource(String path) {
        try {
            ResourceLocation location = new ResourceLocation(PyrionIds.MOD_ID, path);
            return Minecraft.getInstance().getResourceManager().getResource(location).isPresent() ? 1 : 0;
        } catch (RuntimeException exception) {
            return 0;
        }
    }
}
