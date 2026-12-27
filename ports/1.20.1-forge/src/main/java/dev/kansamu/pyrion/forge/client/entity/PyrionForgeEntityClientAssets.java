package dev.kansamu.pyrion.forge.client.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** Client-side entity textures with a deterministic vanilla fallback. */
final class PyrionForgeEntityClientAssets {
    static final ResourceLocation VANILLA_ZOMBIE =
            new ResourceLocation("minecraft", "textures/entity/zombie/zombie.png");
    static final ResourceLocation VANILLA_COD =
            new ResourceLocation("minecraft", "textures/entity/fish/cod.png");
    static final ResourceLocation VANILLA_IRON_GOLEM =
            new ResourceLocation("minecraft", "textures/entity/iron_golem/iron_golem.png");

    private PyrionForgeEntityClientAssets() {
    }

    static ResourceLocation entityTexture(String name, ResourceLocation fallback) {
        return safeTexture(new ResourceLocation("pyrion", "textures/entity/" + name + ".png"), fallback);
    }

    static ResourceLocation optionalEntityTexture(String name) {
        ResourceLocation requested = new ResourceLocation("pyrion", "textures/entity/" + name + ".png");
        try {
            return Minecraft.getInstance().getResourceManager().getResource(requested).isPresent()
                    ? requested : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static ResourceLocation safeTexture(ResourceLocation requested, ResourceLocation fallback) {
        try {
            if (Minecraft.getInstance().getResourceManager().getResource(requested).isPresent()) {
                return requested;
            }
        } catch (RuntimeException ignored) {
            // Resource reloads can briefly expose an incomplete manager.
        }
        return fallback;
    }
}
