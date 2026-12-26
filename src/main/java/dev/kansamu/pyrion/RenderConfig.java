package dev.kansamu.pyrion;

import dev.kansamu.fx.FxFields;
import dev.kansamu.fx.Quality;
import net.neoforged.neoforge.common.ModConfigSpec;

final class RenderConfig {
    enum GolemRender { AUTO, INSTANCED, BATCHED }
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<GolemRender> GOLEM;
    static final ModConfigSpec.EnumValue<FxFields.Style> TIDE_STYLE;
    static final ModConfigSpec.EnumValue<Quality> QUALITY;

    static {
        var builder = new ModConfigSpec.Builder();
        QUALITY = builder.comment("AUTO adapts to the GPU and active shader pack. LOW reduces distant detail.",
                "ULTRA retains full geometry and original animation rates. Does not override Flywheel.")
                .defineEnum("renderQuality", Quality.AUTO);
        GOLEM = builder.comment("Forge golem only. AUTO batches the model under shader packs.",
                "INSTANCED requires an active Flywheel backend. BATCHED uses the native atlas.")
                .defineEnum("golemRender", GolemRender.AUTO);
        TIDE_STYLE = builder.comment("Lossa spirit materials. PIXEL uses local pixel grids and cubic spray.",
                "FLOW keeps the soft water shader. Both use the same timing and hit volumes.")
                .defineEnum("tideEffectStyle", FxFields.Style.PIXEL);
        SPEC = builder.build();
    }
}
