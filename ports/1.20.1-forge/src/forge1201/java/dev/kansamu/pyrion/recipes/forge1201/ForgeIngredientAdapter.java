package dev.kansamu.pyrion.recipes.forge1201;

import dev.kansamu.pyrion.recipes.domain.IngredientSpec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.LinkedHashSet;
import java.util.Set;

/** Converts a resolved 1.20.1 Ingredient into the shared matcher representation. */
public final class ForgeIngredientAdapter {
    public static IngredientSpec toDomain(Ingredient ingredient) {
        ItemStack[] alternatives = ingredient.getItems();
        if (alternatives.length == 0) {
            throw new IllegalArgumentException("recipe ingredient has no resolved item alternatives");
        }
        Set<String> itemIds = new LinkedHashSet<>();
        for (ItemStack alternative : alternatives) {
            itemIds.add(BuiltInRegistries.ITEM.getKey(alternative.getItem()).toString());
        }
        return new IngredientSpec(itemIds);
    }

    private ForgeIngredientAdapter() {
    }
}
