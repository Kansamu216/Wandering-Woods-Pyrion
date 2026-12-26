package dev.kansamu.pyrion.recipes.forge1201;

import dev.kansamu.pyrion.recipes.domain.ItemStackSpec;
import dev.kansamu.pyrion.recipes.domain.RecipeInputSpec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;

/** Adapts the 1.20.1 Container contract to the loader-neutral recipe input. */
public final class ForgeRecipeContainerAdapter {
    public static RecipeInputSpec toDomain(Container container) {
        ArrayList<ItemStackSpec> slots = new ArrayList<>(container.getContainerSize());
        for (int index = 0; index < container.getContainerSize(); index++) {
            ItemStack stack = container.getItem(index);
            if (stack.isEmpty()) {
                slots.add(ItemStackSpec.EMPTY);
            } else {
                slots.add(new ItemStackSpec(
                        BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                        stack.getCount()));
            }
        }
        return new RecipeInputSpec(slots);
    }

    private ForgeRecipeContainerAdapter() {
    }
}
