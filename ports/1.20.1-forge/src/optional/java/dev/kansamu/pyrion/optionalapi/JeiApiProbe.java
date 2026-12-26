package dev.kansamu.pyrion.optionalapi;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class JeiApiProbe implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation("pyrion", "optional_api_probe");
    }
}
