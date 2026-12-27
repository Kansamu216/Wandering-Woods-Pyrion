package dev.kansamu.pyrion.forge.equipment;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;

public final class PyrionShield extends ShieldItem {
    public PyrionShield(int durability) {
        super(new Properties().durability(durability));
    }

    @Override
    public boolean isValidRepairItem(ItemStack shield, ItemStack repair) {
        return repair.is(Items.IRON_INGOT) || repair.is(Items.IRON_BLOCK);
    }
}
