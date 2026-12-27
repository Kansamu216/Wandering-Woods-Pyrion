package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.entity.TrenchjawEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

final class PyrionForgeTrenchjawClientRenderer
        extends MobRenderer<TrenchjawEntity, PyrionForgeTrenchjawClientModel> {
    private final ResourceLocation texture;

    PyrionForgeTrenchjawClientRenderer(EntityRendererProvider.Context context) {
        super(context,
                new PyrionForgeTrenchjawClientModel(context.bakeLayer(PyrionForgeClientModelLayers.TRENCHJAW)),
                .28F);
        texture = PyrionForgeEntityClientAssets.entityTexture(
                "trenchjaw", PyrionForgeEntityClientAssets.VANILLA_COD);
    }

    @Override
    public ResourceLocation getTextureLocation(TrenchjawEntity entity) {
        return texture;
    }
}
