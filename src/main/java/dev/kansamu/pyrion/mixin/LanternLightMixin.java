package dev.kansamu.pyrion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.kansamu.pyrion.CarriedLight;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockLightEngine.class)
abstract class LanternLightMixin {
    @ModifyReturnValue(method = "getEmission", at = @At("RETURN"))
    private int pyrion$carriedLight(int emission, long pos) {
        return CarriedLight.emission(this, pos, emission);
    }
}
