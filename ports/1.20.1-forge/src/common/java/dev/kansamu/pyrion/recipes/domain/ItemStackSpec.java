package dev.kansamu.pyrion.recipes.domain;

/** A small item stack value object used by the shared recipe matcher. */
public record ItemStackSpec(String itemId, int count) {
    public static final ItemStackSpec EMPTY = new ItemStackSpec("", 0);

    public ItemStackSpec {
        if (itemId == null) {
            throw new IllegalArgumentException("item id must not be null");
        }
        if (count < 0) {
            throw new IllegalArgumentException("item count must not be negative");
        }
        if (itemId.isBlank() && count != 0) {
            throw new IllegalArgumentException("empty item id can only have count zero");
        }
    }

    public boolean isEmpty() {
        return itemId.isBlank() || count == 0;
    }
}
