package dev.kansamu.pyrion.forge.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** Client-only resource access with a deterministic vanilla fallback. */
public final class PyrionForgeClientAssets {
    public static final ResourceLocation VANILLA_ZOMBIE =
            new ResourceLocation("minecraft", "textures/entity/zombie/zombie.png");
    public static final ResourceLocation VANILLA_SHEEP =
            new ResourceLocation("minecraft", "textures/entity/sheep/sheep.png");
    public static final ResourceLocation VANILLA_COD =
            new ResourceLocation("minecraft", "textures/entity/fish/cod.png");
    public static final ResourceLocation VANILLA_IRON_GOLEM =
            new ResourceLocation("minecraft", "textures/entity/iron_golem/iron_golem.png");

    private PyrionForgeClientAssets() {
    }

    public static ResourceLocation safeTexture(ResourceLocation requested, ResourceLocation fallback) {
        try {
            if (Minecraft.getInstance().getResourceManager().getResource(requested).isPresent()) {
                return requested;
            }
        } catch (RuntimeException ignored) {
            // Resource reloads can briefly expose an incomplete manager.
        }
        return fallback;
    }

    public static ResourceLocation entityTexture(String path, ResourceLocation fallback) {
        return safeTexture(new ResourceLocation("pyrion", "textures/entity/" + path + ".png"), fallback);
    }
}
