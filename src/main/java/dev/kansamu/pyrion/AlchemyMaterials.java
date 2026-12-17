package dev.kansamu.pyrion;

import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

final class AlchemyMaterials {
    static final Supplier<Item> INK = Pyrion.ITEMS.registerSimpleItem("pyrion_ink");
    static final Supplier<Item> LEATHER = Pyrion.ITEMS.registerSimpleItem("wind_leather");

    static void register() {}

    static void display(CreativeModeTab.Output output) {
        output.accept(INK.get());
        output.accept(LEATHER.get());
    }
}
