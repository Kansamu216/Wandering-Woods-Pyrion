package dev.kansamu.pyrion.forge.integration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small, Pyrion-owned registry for optional compatibility state.
 *
 * <p>The registry is an internal compatibility layer. It does not replace or
 * take ownership of any optional mod's registries, lifecycle or rendering
 * implementation.</p>
 */
public final class OptionalCompatibilityRegistry {
    private static final Map<String, OptionalCompatibilityEntry> ENTRIES = new LinkedHashMap<>();

    private OptionalCompatibilityRegistry() {
    }

    public static synchronized OptionalCompatibilityEntry register(
            String modId,
            String adapterId,
            boolean modLoaded,
            boolean apiPresent,
            String detail) {
        OptionalCompatibilityEntry entry = new OptionalCompatibilityEntry(
                modId, adapterId, modLoaded, apiPresent, detail);
        ENTRIES.put(modId, entry);
        return entry;
    }

    public static synchronized OptionalCompatibilityEntry entry(String modId) {
        return ENTRIES.get(modId);
    }

    public static synchronized List<OptionalCompatibilityEntry> entries() {
        return Collections.unmodifiableList(new ArrayList<>(ENTRIES.values()));
    }
}
