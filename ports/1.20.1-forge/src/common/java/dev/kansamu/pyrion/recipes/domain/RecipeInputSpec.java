package dev.kansamu.pyrion.recipes.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Fixed-slot input view shared by Forge containers and deterministic tests. */
public record RecipeInputSpec(List<ItemStackSpec> slots) {
    public RecipeInputSpec {
        if (slots == null) {
            throw new IllegalArgumentException("recipe slots must not be null");
        }
        List<ItemStackSpec> copy = new ArrayList<>(slots.size());
        for (ItemStackSpec slot : slots) {
            copy.add(slot == null ? ItemStackSpec.EMPTY : slot);
        }
        slots = Collections.unmodifiableList(copy);
    }

    public static RecipeInputSpec ofSize(int size) {
        if (size < 0) {
            throw new IllegalArgumentException("slot size must not be negative");
        }
        return new RecipeInputSpec(Collections.nCopies(size, ItemStackSpec.EMPTY));
    }

    public ItemStackSpec getItem(int index) {
        return slots.get(index);
    }

    public int size() {
        return slots.size();
    }

    public boolean hasInputs() {
        return slots.stream().anyMatch(slot -> !slot.isEmpty());
    }
}
