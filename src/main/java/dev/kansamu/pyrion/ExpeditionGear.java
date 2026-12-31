package dev.kansamu.pyrion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

final class ExpeditionGear {
    private ExpeditionGear() {}

    static final int EMERGENCY_AIR = 60;

    // Called after the fuel check. Let NeoForge decide applicability once, including mod overrides.
    static boolean supplyAir(ServerPlayer player, ItemStack helmet) {
        boolean tide = InlayCore.TIDE.active(helmet);
        if (tide || InlayCore.AMPLIFY.active(helmet)) {
            if (player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,
                    tide ? 36 * 20 : 100, 0, false, false))) return true;
        }
        // A rejected effect must not disable the base helmet's emergency refill.
        return player.getAirSupply() <= EMERGENCY_AIR;
    }
}
