package dev.kansamu.pyrion.forge.client.renderer;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.client.model.PyrionBossModel;
import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.entity.ForgeGolemEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class PyrionBossRenderer<T extends PyrionBossEntity>
        extends MobRenderer<T, PyrionBossModel<T>> {
    private static final ResourceLocation BARK_BOAR =
            new ResourceLocation("pyrion", "textures/entity/bark_boar.png");
    private static final ResourceLocation LOSSA_GUARD =
            new ResourceLocation("pyrion", "textures/entity/lossa_guard.png");
    private final ResourceLocation texture;

    public PyrionBossRenderer(EntityRendererProvider.Context context, String textureName, float shadow) {
        super(context, new PyrionBossModel<>(context.bakeLayer(PyrionForgeClientModelLayers.BOSS)), shadow);
        texture = new ResourceLocation("pyrion", "textures/entity/" + textureName + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        if (entity instanceof CrownStagEntity) {
            return BARK_BOAR;
        }
        if (entity instanceof ForgeGolemEntity) {
            return LOSSA_GUARD;
        }
        return texture;
    }
}
