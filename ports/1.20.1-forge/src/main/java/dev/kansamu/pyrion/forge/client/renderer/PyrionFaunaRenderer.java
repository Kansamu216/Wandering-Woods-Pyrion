package dev.kansamu.pyrion.forge.client.renderer;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientAssets;
import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.client.model.PyrionFaunaModel;
import dev.kansamu.pyrion.forge.entity.WoodlandFaunaEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class PyrionFaunaRenderer extends MobRenderer<WoodlandFaunaEntity, PyrionFaunaModel> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("pyrion", "textures/entity/woodland_fauna.png");

    public PyrionFaunaRenderer(EntityRendererProvider.Context context) {
        super(context, new PyrionFaunaModel(context.bakeLayer(PyrionForgeClientModelLayers.FAUNA)), .45F);
    }

    @Override
    public ResourceLocation getTextureLocation(WoodlandFaunaEntity entity) {
        return PyrionForgeClientAssets.safeTexture(TEXTURE, PyrionForgeClientAssets.VANILLA_SHEEP);
    }
}
