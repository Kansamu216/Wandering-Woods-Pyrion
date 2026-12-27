package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.PyrionForgeEntityRegistries;
import dev.kansamu.pyrion.forge.entity.PyrionForgeEntityClientContracts;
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

        event.registerEntityRenderer(PyrionForgeEntityRegistries.WOODLAND_FAUNA, WoodlandRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.CROWN_STAG, CrownStagRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.FORGE_GOLEM, ForgeGolemRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.LOSSA_EEL,
                context -> new LossaRenderer<>(context, MainlineSkins.EEL));
        event.registerEntityRenderer(PyrionForgeEntityRegistries.LOSSA_MARLIN,
                context -> new LossaRenderer<>(context, MainlineSkins.MARLIN));
        event.registerEntityRenderer(PyrionForgeEntityRegistries.LOSSA_GUARDIAN,
                context -> new LossaRenderer<>(context, MainlineSkins.GUARD));
        event.registerEntityRenderer(PyrionForgeEntityRegistries.TRENCHJAW, TrenchjawRenderer::new);
    }
}
