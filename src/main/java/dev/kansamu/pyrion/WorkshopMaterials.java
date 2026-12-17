package dev.kansamu.pyrion;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class WorkshopMaterials {
    static final Supplier<Item> GLUE = Pyrion.ITEMS.registerSimpleItem("amber_glue");
    static final Supplier<Item> THREAD = Pyrion.ITEMS.registerSimpleItem("tough_thread");
    static final Supplier<Item> SAND = Pyrion.ITEMS.registerSimpleItem("chime_sand");

    static void register() {}

    record Batch(String key, Item source, Item receiver, Item product, Item base, int dose) {
        Batch(String key, Item source, Item receiver, Item product) {
            this(key, source, receiver, product, Items.AIR, Apothecary.DOSE);
        }
    }

    // Plank items are available only after the block and item registries have loaded.
    private static final class Holder {
        static final List<Batch> BATCHES = List.of(
                new Batch("glue", WorkshopTrees.JADEVEIN.planks.get().asItem(), Items.CLAY_BALL, GLUE.get()),
                new Batch("thread", WorkshopTrees.REDHEART.planks.get().asItem(), Items.STRING, THREAD.get()),
                new Batch("leather", WorkshopTrees.REDHEART.planks.get().asItem(), Items.LEATHER, AlchemyMaterials.LEATHER.get()),
                new Batch("sand", Items.AMETHYST_SHARD, Items.REDSTONE, SAND.get()));
    }

    static List<Batch> batches() { return Holder.BATCHES; }

    static Item product(ItemStack source, ItemStack receiver) {
        for (var batch : batches()) {
            if (source.is(batch.source()) && receiver.is(batch.receiver())) return batch.product();
        }
        return null;
    }

    static boolean source(ItemStack stack) {
        for (var batch : batches()) if (stack.is(batch.source())) return true;
        return false;
    }

    static boolean receiver(ItemStack stack) {
        for (var batch : batches()) if (stack.is(batch.receiver())) return true;
        return false;
    }

    static int yieldCount(Item result) {
        if (result == AlchemyMaterials.INK.get()) return 4;
        return key(result) == null ? 1 : 2;
    }

    static String key(Item result) {
        for (var batch : batches()) if (batch.product() == result) return batch.key();
        return null;
    }
}
