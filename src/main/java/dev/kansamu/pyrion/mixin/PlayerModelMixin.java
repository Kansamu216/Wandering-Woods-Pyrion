package dev.kansamu.pyrion.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.pyrion.ThirdPersonWeaponPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @Unique private final ThirdPersonWeaponPose pyrion$weapons = new ThirdPersonWeaponPose();

    // Finish the skeleton before PlayerModel copies it to the sleeves, jacket and pants.
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lnet/minecraft/client/model/HumanoidModel;setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"))
    private void pyrion$pose(LivingEntity entity, float walk, float speed, float age,
                             float yaw, float pitch, CallbackInfo ci) {
        pyrion$weapons.animate((PlayerModel<?>) (Object) this, entity, walk, speed, age);
    }

    @Inject(method = "translateToHand", at = @At("HEAD"), cancellable = true)
    private void pyrion$shield(HumanoidArm arm, PoseStack pose, CallbackInfo ci) {
        if (pyrion$weapons.slingShield((PlayerModel<?>) (Object) this, arm, pose)) ci.cancel();
    }

    @Inject(method = "translateToHand", at = @At("TAIL"))
    private void pyrion$grip(HumanoidArm arm, PoseStack pose, CallbackInfo ci) {
        pyrion$weapons.grip(arm, pose);
    }
}
