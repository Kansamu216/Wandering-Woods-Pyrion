package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge1201.audio.ForgeAudioEvents;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(PyrionIds.MOD_ID)
public final class PyrionForge {
    private static final Logger LOGGER = LoggerFactory.getLogger(PyrionIds.MOD_ID);

    public PyrionForge() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        PyrionForgeRegistries.ITEMS.register(modEventBus);
        PyrionForgeRegistries.BLOCKS.register(modEventBus);
        PyrionForgeRegistries.BLOCK_ENTITY_TYPES.register(modEventBus);
        PyrionForgeRegistries.MENU_TYPES.register(modEventBus);
        PyrionForgeRegistries.CREATIVE_TABS.register(modEventBus);
        PyrionForgeExtendedRegistries.ITEMS.register(modEventBus);
        PyrionForgeExtendedRegistries.BLOCKS.register(modEventBus);
        PyrionForgeExtendedRegistries.TABS.register(modEventBus);
        PyrionForgeContentCoverageRegistries.ITEMS.register(modEventBus);
        PyrionForgeContentCoverageRegistries.BLOCKS.register(modEventBus);
        PyrionForgeFluidRegistries.FLUID_TYPES.register(modEventBus);
        PyrionForgeFluidRegistries.FLUIDS.register(modEventBus);
        PyrionForgeWorldgenRegistries.BIOME_SOURCES.register(modEventBus);
        PyrionForgeRecipeRegistries.RECIPE_TYPES.register(modEventBus);
        PyrionForgeRecipeRegistries.RECIPE_SERIALIZERS.register(modEventBus);
        ForgeAudioEvents.register(modEventBus);
        PyrionForgeRecipeRegistries.verifyDefinitions();
        modEventBus.addListener(this::verifyRecipeRegistries);
        MinecraftForge.EVENT_BUS.addListener(PyrionForgeStarterItems::onPlayerLoggedIn);
        LOGGER.info("Loaded the Pyrion Forge 1.20.1 compatibility line");
    }

    private void verifyRecipeRegistries(FMLCommonSetupEvent event) {
        if (PyrionForgeRecipeRegistries.RESEARCH_TYPE.get() == null
                || PyrionForgeRecipeRegistries.RESEARCH_SERIALIZER.get() == null
                || PyrionForgeRecipeRegistries.FORGING_TYPE.get() == null
                || PyrionForgeRecipeRegistries.FORGING_SERIALIZER.get() == null) {
            throw new IllegalStateException("Pyrion recipe registries were not populated");
        }
    }
}
