package dev.kansamu.pyrion.forge.client.renderer;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.client.model.PyrionAquaticModel;
import dev.kansamu.pyrion.forge.entity.LossaEelEntity;
import dev.kansamu.pyrion.forge.entity.LossaGuardianEntity;
import dev.kansamu.pyrion.forge.entity.LossaMarlinEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public final class PyrionAquaticRenderer<T extends PyrionBossEntity>
        extends MobRenderer<T, PyrionAquaticModel<T>> {
    private final ResourceLocation texture;

    public PyrionAquaticRenderer(EntityRendererProvider.Context context, String textureName, float shadow) {
        super(context, new PyrionAquaticModel<>(context.bakeLayer(PyrionForgeClientModelLayers.AQUATIC)), shadow);
        texture = new ResourceLocation("pyrion", "textures/entity/" + textureName + ".png");
        if (textureName.equals("rift_eel") || textureName.equals("sunfin_marlin")
                || textureName.equals("lossa_guard")) {
            addLayer(new AquaticGlowLayer<>(this,
                    new ResourceLocation("pyrion", "textures/entity/" + textureName + "_glow.png")));
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        if (entity instanceof LossaEelEntity) {
            return new ResourceLocation("pyrion", "textures/entity/rift_eel.png");
        }
        if (entity instanceof LossaMarlinEntity) {
            return new ResourceLocation("pyrion", "textures/entity/sunfin_marlin.png");
        }
        if (entity instanceof LossaGuardianEntity) {
            return new ResourceLocation("pyrion", "textures/entity/lossa_guard.png");
        }
        return texture;
    }

    private static final class AquaticGlowLayer<T extends PyrionBossEntity>
            extends EyesLayer<T, PyrionAquaticModel<T>> {
        private final RenderType renderType;

        private AquaticGlowLayer(RenderLayerParent<T, PyrionAquaticModel<T>> parent, ResourceLocation texture) {
            super(parent);
            renderType = RenderType.eyes(texture);
        }

        @Override
        public RenderType renderType() {
            return renderType;
        }
    }
}
