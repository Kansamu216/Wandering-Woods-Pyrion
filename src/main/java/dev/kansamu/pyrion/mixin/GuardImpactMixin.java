package dev.kansamu.pyrion.mixin;

import dev.kansamu.pyrion.ShieldMotion;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class GuardImpactMixin {
    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void pyrion$absorbImpact(byte event, CallbackInfo ci) {
        if (event == EntityEvent.ATTACK_BLOCKED && (Object) this instanceof AbstractClientPlayer player) {
            ShieldMotion.blocked(player);
        }
    }
}
