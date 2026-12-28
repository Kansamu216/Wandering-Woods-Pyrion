package dev.kansamu.pyrion.forge.equipment;

import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.GrindstoneEvent;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = dev.kansamu.pyrion.shared.PyrionIds.MOD_ID)
public final class GearRepair {
    private GearRepair() {}

    public static boolean hasGearData(ItemStack stack) {
        if (stack.getItem() instanceof HuntingGear.Crossbow && CrossbowItem.isCharged(stack)) return true;
        if (stack.getItem() instanceof PyrionArmor && stack.hasTag() && stack.getTag().contains("Trim")) return true;
        if (!ForgeEquipmentState.canUse(stack)) return false;
        var state = ForgeEquipmentState.read(stack);
        return !state.modules().isEmpty() || state.reinforced() || state.charge().amount() > 0;
    }

    // Both menus copy the primary item, consuming only the donor's components.
    private static boolean losesDonorData(ItemStack primary, ItemStack donor) {
        return !donor.isEmpty() && primary.is(donor.getItem()) && hasGearData(donor);
    }

    @SubscribeEvent
    public static void anvil(AnvilUpdateEvent event) {
        if (losesDonorData(event.getLeft(), event.getRight())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void grindstone(GrindstoneEvent.OnPlaceItem event) {
        if (losesDonorData(event.getTopItem(), event.getBottomItem())) event.setCanceled(true);
    }
}
