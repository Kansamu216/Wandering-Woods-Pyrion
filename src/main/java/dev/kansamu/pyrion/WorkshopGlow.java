package dev.kansamu.pyrion;

import net.minecraft.client.renderer.LightTexture;

/** Local lightmap floors for hot surfaces, retaining both sky light and stronger light sources. */
final class WorkshopGlow {
    private WorkshopGlow() {}

    static int light(int ambient, float minimum) {
        int floor = Math.clamp(Math.round(minimum), 0, 15);
        return LightTexture.pack(Math.max(LightTexture.block(ambient), floor), LightTexture.sky(ambient));
    }

    static float decay(float age, float duration) {
        float remaining = Math.clamp(1 - age / duration, 0f, 1f);
        return remaining * remaining;
    }
}
