package dev.kansamu.pyrion.forge.alchemy;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Small deterministic brewing helper used by the port GameTests and future
 * machine adapters. The actual first slice uses normal data-pack recipes.
 */
public final class AdvancedBrewing {
    private AdvancedBrewing() {
    }

    public static boolean canBrew(ItemStack base, ItemStack catalyst) {
        return base.is(Items.GLASS_BOTTLE)
                && (catalyst.is(Items.GLOWSTONE_DUST) || catalyst.is(Items.PRISMARINE_CRYSTALS));
    }
}
