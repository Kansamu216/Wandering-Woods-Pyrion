package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;

/** Stable layer ids shared by the Forge entity renderers. */
public final class PyrionForgeClientModelLayers {
    public static final ModelLayerLocation BOSS = layer("boss");
    public static final ModelLayerLocation AQUATIC = layer("aquatic");
    public static final ModelLayerLocation FAUNA = layer("fauna");
    public static final ModelLayerLocation TRENCHJAW = layer("trenchjaw");

    private PyrionForgeClientModelLayers() {
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(new ResourceLocation(PyrionIds.MOD_ID, name), "main");
    }
}
