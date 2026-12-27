package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

final class PyrionForgeAquaticBossRenderer<T extends PyrionBossEntity>
        extends MobRenderer<T, PyrionForgeAquaticBossModel<T>> {
    private final ResourceLocation texture;

    PyrionForgeAquaticBossRenderer(EntityRendererProvider.Context context,
                                   String textureName,
                                   ResourceLocation fallback,
                                   float shadow,
                                   String glowName) {
        super(context,
                new PyrionForgeAquaticBossModel<>(context.bakeLayer(PyrionForgeClientModelLayers.AQUATIC)),
                shadow);
        texture = PyrionForgeEntityClientAssets.entityTexture(textureName, fallback);
        ResourceLocation glow = glowName == null
                ? null : PyrionForgeEntityClientAssets.optionalEntityTexture(glowName);
        if (glow != null) {
            addLayer(new AquaticGlowLayer<>(this, glow));
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }

    private static final class AquaticGlowLayer<T extends PyrionBossEntity>
            extends EyesLayer<T, PyrionForgeAquaticBossModel<T>> {
        private final RenderType renderType;

        private AquaticGlowLayer(RenderLayerParent<T, PyrionForgeAquaticBossModel<T>> parent,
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
