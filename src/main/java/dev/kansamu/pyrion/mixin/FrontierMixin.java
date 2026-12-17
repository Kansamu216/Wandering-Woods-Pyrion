package dev.kansamu.pyrion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.kansamu.pyrion.ForestFrontier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class FrontierMixin {
    @ModifyReturnValue(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"))
    private Vec3 pyrion$clipFrontier(Vec3 movement) {
        return ForestFrontier.limit((Entity) (Object) this, movement);
    }
}
