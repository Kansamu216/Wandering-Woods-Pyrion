package dev.kansamu.pyrion.forge.anvil;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.item.ItemStack;

/** Read the actual package-private jobs, including the reloadable crushing tag. */
public record WorkshopJeiHammering(String name, List<ItemStack> inputs, ItemStack result, int hits) {
    public static List<WorkshopJeiHammering> jobs() {
        return Arrays.stream(BenchAnvil.Job.values()).map(job -> new WorkshopJeiHammering(
                job.name().toLowerCase(Locale.ROOT), Arrays.stream(job.ingredient().getItems())
                        .filter(stack -> BenchAnvil.Job.match(stack) == job).map(ItemStack::copy).toList(),
                new ItemStack(job.result), job.hits)).filter(job -> !job.inputs.isEmpty()).toList();
    }
}
