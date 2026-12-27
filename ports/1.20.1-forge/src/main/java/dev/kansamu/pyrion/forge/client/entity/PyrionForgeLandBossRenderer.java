package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

final class PyrionForgeLandBossRenderer<T extends PyrionBossEntity>
        extends MobRenderer<T, PyrionForgeLandBossModel<T>> {
    private final ResourceLocation texture;

    PyrionForgeLandBossRenderer(EntityRendererProvider.Context context,
                                String textureName,
                                ResourceLocation fallback,
                                float shadow,
                                String glowName) {
        super(context,
                new PyrionForgeLandBossModel<>(context.bakeLayer(PyrionForgeClientModelLayers.BOSS)),
                shadow);
        texture = PyrionForgeEntityClientAssets.entityTexture(textureName, fallback);
        ResourceLocation glow = glowName == null
                ? null : PyrionForgeEntityClientAssets.optionalEntityTexture(glowName);
        if (glow != null) {
            addLayer(new BossGlowLayer<>(this, glow));
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }

    private static final class BossGlowLayer<T extends PyrionBossEntity>
            extends EyesLayer<T, PyrionForgeLandBossModel<T>> {
        private final RenderType renderType;

        private BossGlowLayer(RenderLayerParent<T, PyrionForgeLandBossModel<T>> parent,
                              ResourceLocation texture) {
            super(parent);
            renderType = RenderType.eyes(texture);
        }

        @Override
        public RenderType renderType() {
            return renderType;
        }
    }
}
