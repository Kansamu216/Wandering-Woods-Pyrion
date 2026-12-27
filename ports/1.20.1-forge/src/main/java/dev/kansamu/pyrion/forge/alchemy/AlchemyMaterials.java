package dev.kansamu.pyrion.forge.alchemy;

import net.minecraft.world.item.Item;

/**
 * Basic alchemy materials used by the portable brewing slice.
 */
public final class AlchemyMaterials {
    private AlchemyMaterials() {
    }

    public static Item pyrionInk() {
        return new Item(new Item.Properties());
    }

    public static Item windLeather() {
        return new Item(new Item.Properties());
    }
}
