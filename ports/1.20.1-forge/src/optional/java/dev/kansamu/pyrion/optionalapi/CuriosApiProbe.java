package dev.kansamu.pyrion.optionalapi;

import top.theillusivec4.curios.api.CuriosApi;

public final class CuriosApiProbe {
    public static final String MOD_ID = CuriosApi.MODID;

    public static boolean hasRingSlotApi() {
        return CuriosApi.getSlot("ring").isPresent();
    }

    private CuriosApiProbe() {
    }
}
