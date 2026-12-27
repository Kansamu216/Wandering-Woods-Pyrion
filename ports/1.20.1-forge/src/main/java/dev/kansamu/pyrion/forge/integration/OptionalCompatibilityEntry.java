package dev.kansamu.pyrion.forge.integration;

import java.util.Objects;

/**
 * Internal record of a detected optional compatibility adapter.
 *
 * <p>This entry is owned by Pyrion. It is deliberately not a Create, Flywheel,
 * Curios or JEI registration object.</p>
 */
public record OptionalCompatibilityEntry(
        String modId,
        String adapterId,
        boolean modLoaded,
        boolean apiPresent,
        String detail) {

    public OptionalCompatibilityEntry {
        Objects.requireNonNull(modId, "modId");
        Objects.requireNonNull(adapterId, "adapterId");
        Objects.requireNonNull(detail, "detail");
        if (modId.isBlank() || adapterId.isBlank()) {
            throw new IllegalArgumentException("Optional compatibility identifiers must not be blank");
        }
    }

    public boolean active() {
        return modLoaded && apiPresent;
    }
}
