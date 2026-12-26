package dev.kansamu.pyrion.optionalapi;

import com.simibubi.create.Create;
import net.minecraft.resources.ResourceLocation;

public final class CreateApiProbe {
    public static final String MOD_ID = Create.ID;

    public static ResourceLocation probeResource() {
        return Create.asResource("optional_api_probe");
    }

    private CreateApiProbe() {
    }
}
