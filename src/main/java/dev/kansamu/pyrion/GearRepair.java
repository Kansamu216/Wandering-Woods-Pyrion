package dev.kansamu.pyrion;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.GrindstoneEvent;

@EventBusSubscriber(modid = Pyrion.ID)
public final class GearRepair {
    private GearRepair() {}

    public static boolean hasGearData(ItemStack stack) {
        // Crafting rebuilds the item. Anvils can transfer enchantments and grindstones remove them deliberately.
        return losesComponents(stack) || GearCharge.accepts(stack) && stack.isEnchanted();
    }

    private static boolean losesComponents(ItemStack stack) {
        if (stack.getItem() instanceof HuntingGear.Crossbow && CrossbowItem.isCharged(stack)) return true;
        if (stack.has(DataComponents.TRIM) && stack.getItem() instanceof ArmorItem armor && SteelGear.isSteelArmor(armor)) return true;
        if (stack.has(Pyrion.MODULE.get())) return true;
        return GearCharge.accepts(stack) && (stack.has(DataComponents.CUSTOM_NAME) || GearCharge.reinforced(stack)
                || GearCharge.stored(stack) > 0);
    }

    // Both menus copy the primary item, consuming only the donor's components.
    private static boolean losesDonorData(ItemStack primary, ItemStack donor) {
        return !donor.isEmpty() && primary.is(donor.getItem()) && losesComponents(donor);
    }

    @SubscribeEvent
    static void anvil(AnvilUpdateEvent event) {
        if (losesDonorData(event.getLeft(), event.getRight())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void grindstone(GrindstoneEvent.OnPlaceItem event) {
        if (losesDonorData(event.getTopItem(), event.getBottomItem())) event.setCanceled(true);
    }
}
