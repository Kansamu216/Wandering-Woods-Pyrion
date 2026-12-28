package dev.kansamu.pyrion.forge.alchemy;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;

/** Material reactions shared by the manual pot's input filters and batch settlement. */
public final class WorkshopMaterials {
    private WorkshopMaterials() {}

    private record Batch(Item source, Item receiver, Item result) {}

    // Resolve block items only after registration.
    private static final class Holder {
        static final List<Batch> BATCHES = List.of(
                new Batch(JADEVEIN_PLANKS.get().asItem(), Items.CLAY_BALL, AMBER_GLUE.get()),
                new Batch(REDHEART_PLANKS.get().asItem(), Items.STRING, TOUGH_THREAD.get()),
                new Batch(Items.AMETHYST_SHARD, Items.REDSTONE, CHIME_SAND.get()));
    }

    private static Item ingredient(ItemStack stack) {
        if (stack.is(ESSENCE_BOND.get())) return Items.CLAY_BALL;
        if (stack.is(ESSENCE_CRYSTAL.get())) return Items.AMETHYST_SHARD;
        if (stack.is(ESSENCE_CONDUCT.get())) return Items.REDSTONE;
        return stack.getItem();
    }

    public static boolean source(ItemStack stack) {
        Item item = ingredient(stack);
        for (var batch : Holder.BATCHES) if (batch.source() == item) return true;
        return false;
    }

    public static boolean receiver(ItemStack stack) {
        Item item = ingredient(stack);
        for (var batch : Holder.BATCHES) if (batch.receiver() == item) return true;
        return false;
    }

    public static Item product(ItemStack source, ItemStack receiver) {
        Item first = ingredient(source);
        Item second = ingredient(receiver);
        for (var batch : Holder.BATCHES) {
            if (batch.source() == first && batch.receiver() == second) return batch.result();
        }
        return null;
    }

    public static int yieldCount(Item result) {
        for (var batch : Holder.BATCHES) if (batch.result() == result) return 2;
        return 1;
    }

    public static int returnedVials(ItemStack source, ItemStack receiver) {
        return (ingredient(source) == source.getItem() ? 0 : 1)
                + (ingredient(receiver) == receiver.getItem() ? 0 : 1);
    }
}
