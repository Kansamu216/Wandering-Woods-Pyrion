package dev.kansamu.pyrion.forge.client.renderer;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientAssets;
import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.client.model.PyrionBossModel;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class PyrionBossRenderer<T extends PyrionBossEntity>
        extends MobRenderer<T, PyrionBossModel<T>> {
    private final ResourceLocation texture;

    public PyrionBossRenderer(EntityRendererProvider.Context context, String textureName, float shadow) {
        super(context, new PyrionBossModel<>(context.bakeLayer(PyrionForgeClientModelLayers.BOSS)), shadow);
        texture = new ResourceLocation("pyrion", "textures/entity/" + textureName + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return PyrionForgeClientAssets.safeTexture(texture, PyrionForgeClientAssets.VANILLA_ZOMBIE);
    }
}
