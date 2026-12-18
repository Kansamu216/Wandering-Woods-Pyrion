package dev.kansamu.pyrion;

import java.util.ArrayList;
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

        Alchemy.Tool tool() {
            return product instanceof SampleVial vial && vial.essence != null ? vial.essence.tool : null;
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

    static final List<Item> CARRIERS = List.of(Items.STRING, Items.GLASS, Items.DIRT);

    // Canonical examples for both the journal and JEI. Both kettles accept these reactions.
    static List<Batch> commonRecipes() {
        var recipes = new ArrayList<>(batches());
        var vial = Pyrion.VIAL.get();
        recipes.add(new Batch("ink", Items.INK_SAC, Items.AIR, AlchemyMaterials.INK.get()));
        recipes.add(new Batch("glow", Items.GLOW_BERRIES, vial, Pyrion.GLOW_VIAL.get()));
        for (var study : FieldStudy.ALL) {
            var region = study.infusion;
            if (region != null) {
                recipes.add(new Batch(study.key, region.sample.get().asItem(), vial, region.vial.get()));
            }
        }
        for (var source : Alchemy.recipes().sources) {
            recipes.add(new Batch("extract/" + source.key(), source.item(), vial, source.essence().vial.get()));
        }
        for (var property : Alchemy.ESSENCES) {
            var sample = property.vial.get();
            if (property.first != null) {
                recipes.add(new Batch("fusion/" + property.key(), property.first.vial.get(),
                        property.second.vial.get(), sample));
                continue;
            }
            for (var carrier : CARRIERS) {
                var product = Alchemy.recipes().product(new ItemStack(sample), new ItemStack(carrier), null);
                if (product != null) recipes.add(new Batch("apply/" + carrier.getDescriptionId(), sample, carrier, product));
            }
        }
        return List.copyOf(recipes);
    }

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

    // Per reaction. A fusion keeps the receiver's bottle for the resulting sample.
    static int returnedVials(Item source, Item receiver, Item result) {
        int bottles = source instanceof SampleVial ? 1 : 0;
        if (receiver instanceof SampleVial && !(result instanceof SampleVial)) bottles++;
        return bottles;
    }

    static String key(Item result) {
        for (var batch : batches()) if (batch.product() == result) return batch.key();
        return null;
    }
}
