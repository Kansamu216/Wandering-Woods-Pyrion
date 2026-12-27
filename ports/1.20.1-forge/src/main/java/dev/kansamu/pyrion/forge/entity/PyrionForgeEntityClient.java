package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.PyrionForgeEntityRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Minimal client registration so the server-side slice is also visible in a
 * normal client. The first pass deliberately reuses a vanilla humanoid model
 * while the port's dedicated models are migrated.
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
        event.registerEntityRenderer(PyrionForgeEntityRegistries.WOODLAND_FAUNA, FaunaRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.CROWN_STAG, BossRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.FORGE_GOLEM, BossRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.LOSSA_EEL, BossRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.LOSSA_MARLIN, BossRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.LOSSA_GUARDIAN, BossRenderer::new);
        event.registerEntityRenderer(PyrionForgeEntityRegistries.TRENCHJAW, TrenchjawRenderer::new);
    }

    private static final class BossRenderer
            extends HumanoidMobRenderer<PyrionBossEntity, HumanoidModel<PyrionBossEntity>> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation("minecraft", "textures/entity/zombie/zombie.png");

        private BossRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.65F);
        }

        @Override
        public ResourceLocation getTextureLocation(PyrionBossEntity entity) {
            return TEXTURE;
        }
    }

    private static final class FaunaRenderer
            extends HumanoidMobRenderer<WoodlandFaunaEntity, HumanoidModel<WoodlandFaunaEntity>> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation("minecraft", "textures/entity/sheep/sheep.png");

        private FaunaRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.4F);
        }

        @Override
        public ResourceLocation getTextureLocation(WoodlandFaunaEntity entity) {
            return TEXTURE;
        }
    }

    private static final class TrenchjawRenderer
            extends HumanoidMobRenderer<TrenchjawEntity, HumanoidModel<TrenchjawEntity>> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation("minecraft", "textures/entity/fish/pufferfish.png");

        private TrenchjawRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.25F);
        }

        @Override
        public ResourceLocation getTextureLocation(TrenchjawEntity entity) {
            return TEXTURE;
        }
    }
}
