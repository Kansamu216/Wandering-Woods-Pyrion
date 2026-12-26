package dev.kansamu.pyrion.recipes.domain;

import java.util.List;
import java.util.Optional;

/** A research cell with its grid position and optional Pyrion drain. */
public record ResearchCellSpec(
        int forward,
        int right,
        IngredientSpec ingredient,
        boolean consume,
        int pyrion) {
    public ResearchCellSpec {
        if (forward < -8 || forward > 8 || right < -8 || right > 8) {
            throw new IllegalArgumentException("research cell coordinates must be between -8 and 8");
        }
        if (ingredient == null) {
            throw new IllegalArgumentException("research cell ingredient must not be null");
        }
        if (pyrion < 0 || pyrion > 1000) {
            throw new IllegalArgumentException("research cell pyrion must be between 0 and 1000");
        }
    }

    public boolean accepts(ItemStackSpec stack) {
        return stack != null && !stack.isEmpty() && ingredient.matches(stack.itemId());
    }
}
