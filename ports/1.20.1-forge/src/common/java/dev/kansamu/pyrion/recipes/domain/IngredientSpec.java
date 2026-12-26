package dev.kansamu.pyrion.recipes.domain;

import java.util.Set;
import java.util.TreeSet;

/** Loader-neutral resolved ingredient. The Forge adapter expands tags before creating this value. */
public record IngredientSpec(Set<String> itemIds) {
    public IngredientSpec {
        if (itemIds == null || itemIds.isEmpty()) {
            throw new IllegalArgumentException("ingredient must accept at least one item");
        }
        TreeSet<String> sorted = new TreeSet<>();
        for (String itemId : itemIds) {
            if (itemId == null || itemId.isBlank()) {
                throw new IllegalArgumentException("ingredient item id must be non-empty");
            }
            sorted.add(itemId);
        }
        itemIds = Set.copyOf(sorted);
    }

    public boolean matches(String itemId) {
        return itemId != null && itemIds.contains(itemId);
    }

    public String canonicalKey() {
        return String.join(",", new TreeSet<>(itemIds));
    }
}
