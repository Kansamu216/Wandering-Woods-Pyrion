package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.PyrionForgeEntityRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.client.renderer.PyrionBrewPotRenderer;
import dev.kansamu.pyrion.forge.client.renderer.PyrionFaunaRenderer;
import dev.kansamu.pyrion.forge.client.renderer.PyrionTankBlockEntityRenderer;
import dev.kansamu.pyrion.forge.client.renderer.PyrionWorkshopMachineRenderer;
import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.entity.ForgeGolemEntity;
import dev.kansamu.pyrion.forge.entity.LossaEelEntity;
import dev.kansamu.pyrion.forge.entity.LossaGuardianEntity;
import dev.kansamu.pyrion.forge.entity.LossaMarlinEntity;
import dev.kansamu.pyrion.forge.entity.PyrionForgeEntityClientContracts;
import dev.kansamu.pyrion.forge.entity.TrenchjawEntity;
import dev.kansamu.pyrion.forge.entity.WoodlandFaunaEntity;
import net.minecraftforge.client.event.EntityRenderersEvent;

import java.util.List;

/** Single client registration path for the entity slice. */
public final class PyrionForgeEntityClientRegistration {
    private PyrionForgeEntityClientRegistration() {
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        List<net.minecraft.world.entity.EntityType<?>> registered = List.of(
                PyrionForgeEntityRegistries.WOODLAND_FAUNA,
                PyrionForgeEntityRegistries.CROWN_STAG,
                PyrionForgeEntityRegistries.FORGE_GOLEM,
                PyrionForgeEntityRegistries.LOSSA_EEL,
                PyrionForgeEntityRegistries.LOSSA_MARLIN,
                PyrionForgeEntityRegistries.LOSSA_GUARDIAN,
                PyrionForgeEntityRegistries.TRENCHJAW);
        PyrionForgeEntityClientContracts.validate(registered);
        PyrionForgeEntityClientContracts.validateBossBindings(registered);

        event.registerEntityRenderer(PyrionForgeEntityRegistries.WOODLAND_FAUNA,
                PyrionFaunaRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.CROWN_STAG,
                context -> new PyrionForgeLandBossRenderer<CrownStagEntity>(
                        context, "bark_boar", PyrionForgeEntityClientAssets.VANILLA_ZOMBIE, .72F, null));
        event.registerEntityRenderer(PyrionForgeEntityRegistries.FORGE_GOLEM,
                context -> new PyrionForgeLandBossRenderer<ForgeGolemEntity>(
                        context, "lossa_guard", PyrionForgeEntityClientAssets.VANILLA_IRON_GOLEM,
                        .9F, "lossa_guard_glow"));
        event.registerEntityRenderer(PyrionForgeEntityRegistries.LOSSA_EEL,
                context -> new PyrionForgeAquaticBossRenderer<LossaEelEntity>(
                        context, "rift_eel", PyrionForgeEntityClientAssets.VANILLA_COD, .42F,
                        "rift_eel_glow"));
        event.registerEntityRenderer(PyrionForgeEntityRegistries.LOSSA_MARLIN,
                context -> new PyrionForgeAquaticBossRenderer<LossaMarlinEntity>(
                        context, "sunfin_marlin", PyrionForgeEntityClientAssets.VANILLA_COD, .38F,
                        "sunfin_marlin_glow"));
        event.registerEntityRenderer(PyrionForgeEntityRegistries.LOSSA_GUARDIAN,
                context -> new PyrionForgeAquaticBossRenderer<LossaGuardianEntity>(
                        context, "lossa_guard", PyrionForgeEntityClientAssets.VANILLA_COD, .55F,
                        "lossa_guard_glow"));
        event.registerEntityRenderer(PyrionForgeEntityRegistries.TRENCHJAW,
                PyrionForgeTrenchjawClientRenderer::new);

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
}
