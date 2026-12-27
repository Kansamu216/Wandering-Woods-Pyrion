package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.client.model.PyrionAquaticModel;
import dev.kansamu.pyrion.forge.client.model.PyrionBossModel;
import dev.kansamu.pyrion.forge.client.model.PyrionFaunaModel;
import dev.kansamu.pyrion.forge.client.model.PyrionTrenchjawModel;
import dev.kansamu.pyrion.forge.client.particle.PyrionForgeParticle;
import dev.kansamu.pyrion.forge.client.renderer.PyrionBrewPotRenderer;
import dev.kansamu.pyrion.forge.client.renderer.PyrionTankBlockEntityRenderer;
import dev.kansamu.pyrion.forge.client.renderer.PyrionWorkshopMachineRenderer;
import dev.kansamu.pyrion.forge.research.ResearchTableMenuRegistry;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;


@Mod.EventBusSubscriber(
        modid = PyrionIds.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PyrionForgeClient {
    private PyrionForgeClient() {
    }

    @SubscribeEvent
    public static void registerMenuScreens(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(PyrionForgeRegistries.TANK_MENU.get(), PyrionTankScreen::new);
            MenuScreens.register(
                    PyrionForgeMachineRegistries.WORKSHOP_MACHINE_MENU,
                    PyrionWorkshopMachineScreen::new);
            MenuScreens.register(
                    ResearchTableMenuRegistry.RESEARCH_TABLE_MENU,
                    PyrionResearchTableScreen::new);
            PyrionForgeClientParityChecks.logStartupReport();
        });
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(PyrionForgeClientModelLayers.BOSS, PyrionBossModel::createBodyLayer);
        event.registerLayerDefinition(PyrionForgeClientModelLayers.AQUATIC, PyrionAquaticModel::createBodyLayer);
        event.registerLayerDefinition(PyrionForgeClientModelLayers.FAUNA, PyrionFaunaModel::createBodyLayer);
        event.registerLayerDefinition(PyrionForgeClientModelLayers.TRENCHJAW, PyrionTrenchjawModel::createBodyLayer);
    }

    /** Block-entity renderers are registered here. Entity renderers have one dedicated subscriber. */
    @SubscribeEvent
    public static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PyrionForgeRegistries.TANK_BLOCK_ENTITY.get(),
                PyrionTankBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(PyrionForgeMachineRegistries.KILN_BLOCK_ENTITY,
                PyrionWorkshopMachineRenderer::new);
        event.registerBlockEntityRenderer(PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY,
                PyrionWorkshopMachineRenderer::new);
        event.registerBlockEntityRenderer(PyrionForgeMachineRegistries.FORGING_TABLE_BLOCK_ENTITY,
                PyrionWorkshopMachineRenderer::new);
        event.registerBlockEntityRenderer(PyrionForgeMachineRegistries.ASSEMBLY_TABLE_BLOCK_ENTITY,
                PyrionWorkshopMachineRenderer::new);
        event.registerBlockEntityRenderer(PyrionForgeMachineRegistries.BREW_POT_BLOCK_ENTITY,
                PyrionBrewPotRenderer::new);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(PyrionForgeParticleRegistries.CONDENSATE,
                sprites -> new PyrionForgeParticle.Provider(sprites, .42F, .88F, .98F));
        event.registerSpriteSet(PyrionForgeParticleRegistries.PIPE_GLINT,
                sprites -> new PyrionForgeParticle.Provider(sprites, .78F, .94F, .86F));
        event.registerSpriteSet(PyrionForgeParticleRegistries.FORGE_SPARK,
                sprites -> new PyrionForgeParticle.Provider(sprites, 1.0F, .45F, .12F));
        event.registerSpriteSet(PyrionForgeParticleRegistries.BLADE_WAVE,
                sprites -> new PyrionForgeParticle.Provider(sprites, .38F, .86F, 1.0F));
        event.registerSpriteSet(PyrionForgeParticleRegistries.VEIL_MOTH,
                sprites -> new PyrionForgeParticle.Provider(sprites, .86F, .72F, 1.0F));
        event.registerSpriteSet(PyrionForgeParticleRegistries.FRUIT_ASCENT,
                sprites -> new PyrionForgeParticle.Provider(sprites, .78F, 1.0F, .42F));
        event.registerSpriteSet(PyrionForgeParticleRegistries.RISING_FRUIT,
                sprites -> new PyrionForgeParticle.Provider(sprites, .78F, 1.0F, .42F));
        event.registerSpriteSet(PyrionForgeParticleRegistries.DRIFT_SEED,
                sprites -> new PyrionForgeParticle.Provider(sprites, .42F, 1.0F, .78F));
        event.registerSpriteSet(PyrionForgeParticleRegistries.GROVE_FIREFLY,
                sprites -> new PyrionForgeParticle.Provider(sprites, 1.0F, .84F, .38F));
        event.registerSpriteSet(PyrionForgeParticleRegistries.CAP_SPORE,
                sprites -> new PyrionForgeParticle.Provider(sprites, .94F, .48F, .86F));
    }
}
