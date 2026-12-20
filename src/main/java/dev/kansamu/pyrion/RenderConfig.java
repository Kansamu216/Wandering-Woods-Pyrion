package dev.kansamu.pyrion;

import net.neoforged.neoforge.common.ModConfigSpec;

final class RenderConfig {
    enum Quality {
        AUTO(0, 0, 1), LOW(14, 32, 3), BALANCED(24, 48, 2), HIGH(36, 72, 1), ULTRA(0, 0, 1);

        final int near, far, stride;

        Quality(int near, int far, int stride) {
            this.near = near;
            this.far = far;
            this.stride = stride;
        }

        int detail(double distanceSq, int previous) {
            if (this == ULTRA || this == AUTO) return 0;
            // Hysteresis prevents recreating instances at every small camera movement.
            int outer = far - (previous == 2 ? 3 : 0);
            int inner = near - (previous > 0 ? 3 : 0);
            return distanceSq >= outer * outer ? 2 : distanceSq >= inner * inner ? 1 : 0;
        }
    }

    static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<Quality> QUALITY;

    static {
        var builder = new ModConfigSpec.Builder();
        QUALITY = builder.comment("AUTO adapts to the GPU and active shader pack. LOW reduces distant detail.",
                "ULTRA retains full geometry and original animation rates. Does not override Flywheel.")
                .defineEnum("renderQuality", Quality.AUTO);
        SPEC = builder.build();
    }
}
