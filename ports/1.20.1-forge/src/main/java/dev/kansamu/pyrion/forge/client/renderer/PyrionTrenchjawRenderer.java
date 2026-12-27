package dev.kansamu.pyrion.forge.client.renderer;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientAssets;
import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.client.model.PyrionTrenchjawModel;
import dev.kansamu.pyrion.forge.entity.TrenchjawEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class PyrionTrenchjawRenderer extends MobRenderer<TrenchjawEntity, PyrionTrenchjawModel> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("pyrion", "textures/entity/trenchjaw.png");

    public PyrionTrenchjawRenderer(EntityRendererProvider.Context context) {
        super(context, new PyrionTrenchjawModel(context.bakeLayer(PyrionForgeClientModelLayers.TRENCHJAW)), .28F);
    }

    @Override
    public ResourceLocation getTextureLocation(TrenchjawEntity entity) {
        return PyrionForgeClientAssets.safeTexture(TEXTURE, PyrionForgeClientAssets.VANILLA_COD);
    }
}
