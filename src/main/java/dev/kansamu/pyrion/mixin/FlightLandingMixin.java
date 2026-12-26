package dev.kansamu.pyrion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.kansamu.pyrion.PyrionArmor;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class FlightLandingMixin {
    // Keep mayFly intact for takeoff and movement. Only filter the landing exemption.
    @ModifyExpressionValue(method = "causeFallDamage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;mayFly()Z", remap = false))
    private boolean pyrion$flightLanding(boolean mayFly) {
        return PyrionArmor.flightProtectsLanding((Player) (Object) this, mayFly);
    }
}
