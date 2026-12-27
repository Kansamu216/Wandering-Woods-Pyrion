package dev.kansamu.pyrion.forge.client.renderer;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.client.PyrionForgeClientAssets;
import dev.kansamu.pyrion.forge.client.model.PyrionBossModel;
import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.entity.ForgeGolemEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class PyrionBossRenderer<T extends PyrionBossEntity>
        extends MobRenderer<T, PyrionBossModel<T>> {
    private final String textureName;

    public PyrionBossRenderer(EntityRendererProvider.Context context, String textureName, float shadow) {
        super(context, new PyrionBossModel<>(context.bakeLayer(PyrionForgeClientModelLayers.BOSS)), shadow);
        this.textureName = textureName;
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        if (entity instanceof CrownStagEntity) {
            return PyrionForgeClientAssets.entityTexture("bark_boar", PyrionForgeClientAssets.VANILLA_ZOMBIE);
        }
        if (entity instanceof ForgeGolemEntity) {
            return PyrionForgeClientAssets.entityTexture("lossa_guard", PyrionForgeClientAssets.VANILLA_IRON_GOLEM);
        }
        return PyrionForgeClientAssets.entityTexture(textureName, PyrionForgeClientAssets.VANILLA_ZOMBIE);
    }
}
