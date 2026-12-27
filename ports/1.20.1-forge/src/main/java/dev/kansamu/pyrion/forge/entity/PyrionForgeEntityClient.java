package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.client.entity.PyrionForgeEntityClientRegistration;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Compatibility hook kept at the original package location. The concrete
 * renderers now live under the client package with the screen, particle and
 * block-entity registrations.
 */
@Mod.EventBusSubscriber(
        modid = PyrionIds.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PyrionForgeEntityClient {
    private PyrionForgeEntityClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        PyrionForgeEntityClientRegistration.registerRenderers(event);
    }
}
