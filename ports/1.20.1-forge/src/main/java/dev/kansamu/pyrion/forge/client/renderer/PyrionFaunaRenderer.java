package dev.kansamu.pyrion.forge.client.renderer;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.client.PyrionForgeClientAssets;
import dev.kansamu.pyrion.forge.client.model.PyrionFaunaModel;
import dev.kansamu.pyrion.forge.entity.WoodlandFaunaEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class PyrionFaunaRenderer extends MobRenderer<WoodlandFaunaEntity, PyrionFaunaModel> {
    public PyrionFaunaRenderer(EntityRendererProvider.Context context) {
        super(context, new PyrionFaunaModel(context.bakeLayer(PyrionForgeClientModelLayers.FAUNA)), .45F);
    }

    @Override
    public ResourceLocation getTextureLocation(WoodlandFaunaEntity entity) {
        return PyrionForgeClientAssets.entityTexture("woodland_fauna", PyrionForgeClientAssets.VANILLA_SHEEP);
    }
}
