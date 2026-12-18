package dev.kansamu.pyrion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.kansamu.pyrion.GearRepair;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RepairItemRecipe.class)
abstract class RepairItemRecipeMixin {
    // Both matches and assemble use this check. Crafting makes a fresh stack and discards both inputs' gear data.
    @ModifyReturnValue(method = "canCombine", at = @At("RETURN"))
    private static boolean pyrion$protectGear(boolean allowed, ItemStack first, ItemStack second) {
        return allowed && !GearRepair.hasGearData(first) && !GearRepair.hasGearData(second);
    }
}
