/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.neoforged.neoforge.common.ModConfigSpec
 *  net.neoforged.neoforge.common.ModConfigSpec$Builder
 *  net.neoforged.neoforge.common.ModConfigSpec$EnumValue
 */
package dev.kansamu.pyrion;

import net.neoforged.neoforge.common.ModConfigSpec;

final class RenderConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<Quality> QUALITY;

    RenderConfig() {
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        QUALITY = builder.comment(new String[]{"AUTO adapts to the GPU and active shader pack. LOW reduces distant detail.", "ULTRA retains full geometry and original animation rates. Does not override Flywheel."}).defineEnum("renderQuality", (Enum)Quality.AUTO);
        SPEC = builder.build();
    }

    static enum Quality {
        AUTO(0, 0, 1),
        LOW(14, 32, 3),
        BALANCED(24, 48, 2),
        HIGH(36, 72, 1),
        ULTRA(0, 0, 1);

        final int near;
        final int far;
        final int stride;

        private Quality(int near, int far, int stride) {
            this.near = near;
            this.far = far;
            this.stride = stride;
        }

        int detail(double distanceSq, int previous) {
            if (this == ULTRA || this == AUTO) {
                return 0;
            }
            int outer = this.far - (previous == 2 ? 3 : 0);
            int inner = this.near - (previous > 0 ? 3 : 0);
            return distanceSq >= (double)(outer * outer) ? 2 : (distanceSq >= (double)(inner * inner) ? 1 : 0);
        }
    }
}

