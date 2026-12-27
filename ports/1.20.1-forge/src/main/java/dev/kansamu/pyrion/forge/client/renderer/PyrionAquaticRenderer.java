package dev.kansamu.pyrion.forge.client.renderer;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientAssets;
import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.client.model.PyrionAquaticModel;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class PyrionAquaticRenderer<T extends PyrionBossEntity>
        extends MobRenderer<T, PyrionAquaticModel<T>> {
    private final ResourceLocation texture;

    public PyrionAquaticRenderer(EntityRendererProvider.Context context, String textureName, float shadow) {
        super(context, new PyrionAquaticModel<>(context.bakeLayer(PyrionForgeClientModelLayers.AQUATIC)), shadow);
        texture = new ResourceLocation("pyrion", "textures/entity/" + textureName + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return PyrionForgeClientAssets.safeTexture(texture, PyrionForgeClientAssets.VANILLA_COD);
    }
}
