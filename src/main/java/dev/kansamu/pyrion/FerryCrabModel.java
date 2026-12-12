package dev.kansamu.pyrion;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Ferry crab geometry in model units (16 per block, +Y up, -Z forward).
 * Each box names a tile on the entity sheet, followed by its corner and size.
 * Tile order is row-major. Resource reloads discard all cached geometry.
 */
public final class FerryCrabModel {
    static final ResourceLocation RESOURCE = ResourceLocation.fromNamespaceAndPath(Pyrion.ID, "ferry/model.json");
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Map<String, Part> cache;

    private FerryCrabModel() {
    }

    static Map<String, Part> parts() {
        Map<String, Part> local = cache;
        if (local == null) {
            local = load();
            cache = local;
        }
        return local;
    }

    static void clear() {
        cache = null;
    }

    private static Map<String, Part> load() {
        Minecraft minecraft = Minecraft.getInstance();
        ResourceManager resources = minecraft == null ? null : minecraft.getResourceManager();
        if (resources == null) return Map.of();
        Optional<Resource> resource = resources.getResource(RESOURCE);
        if (resource.isEmpty()) {
            LOGGER.warn("Ferry crab model {} is missing; the boss will render without parts until a resource reload", RESOURCE);
            return Map.of();
        }
        try (Reader reader = resource.get().openAsReader()) {
            JsonElement rootElement = JsonParser.parseReader(reader);
            if (!rootElement.isJsonObject()) {
                LOGGER.error("Ferry crab model {} must contain a JSON object", RESOURCE);
                return Map.of();
            }
            JsonObject root = rootElement.getAsJsonObject();
            JsonElement partsElement = root.get("parts");
            if (partsElement == null || !partsElement.isJsonArray()) {
                LOGGER.error("Ferry crab model {} has no parts array", RESOURCE);
                return Map.of();
            }
            JsonArray names = root.getAsJsonArray("materials");
            if (names == null || names.size() > 64) throw new IllegalArgumentException("Expected up to 64 tiles");
            Map<String, Integer> tiles = new LinkedHashMap<>();
            for (JsonElement name : names) {
                if (tiles.putIfAbsent(name.getAsString(), tiles.size()) != null) {
                    throw new IllegalArgumentException("Duplicate tile " + name);
                }
            }
            Map<String, Part> loaded = new LinkedHashMap<>();
            for (JsonElement element : partsElement.getAsJsonArray()) {
                Part part = readPart(element, tiles);
                if (part != null) loaded.put(part.name(), part);
            }
            LOGGER.info("Loaded ferry crab model {} with {} parts", RESOURCE, loaded.size());
            return Collections.unmodifiableMap(loaded);
        } catch (Exception exception) {
            LOGGER.error("Could not read ferry crab model {}", RESOURCE, exception);
            return Map.of();
        }
    }

    private static Part readPart(JsonElement element, Map<String, Integer> tiles) {
        if (!element.isJsonObject()) return null;
        JsonObject object = element.getAsJsonObject();
        JsonElement nameElement = object.get("name");
        if (nameElement == null || !nameElement.isJsonPrimitive()) return null;
        String name = nameElement.getAsString();
        float[] pivot = readFloats(object.get("pivot"), 3, new float[]{0.0F, 0.0F, 0.0F});
        float[] rotation = readFloats(object.get("rotation"), 3, new float[]{0.0F, 0.0F, 0.0F});
        JsonElement boxesElement = object.get("boxes");
        if (boxesElement == null || !boxesElement.isJsonArray()) return null;
        List<Box> boxes = new ArrayList<>();
        for (JsonElement boxElement : boxesElement.getAsJsonArray()) {
            Box box = readBox(boxElement, tiles);
            if (box != null) boxes.add(box);
        }
        return new Part(name, pivot[0], pivot[1], pivot[2], rotation[0], rotation[1], rotation[2], List.copyOf(boxes));
    }

    private static Box readBox(JsonElement element, Map<String, Integer> tiles) {
        if (!element.isJsonArray()) return null;
        JsonArray array = element.getAsJsonArray();
        if (array.size() < 7) {
            LOGGER.warn("Skipping ferry crab box with {} values (expected material,x,y,z,w,h,d)", array.size());
            return null;
        }
        String materialName = array.get(0).getAsString();
        Integer tile = tiles.get(materialName);
        if (tile == null) throw new IllegalArgumentException("Unknown ferry crab tile " + materialName);
        float x = array.get(1).getAsFloat();
        float y = array.get(2).getAsFloat();
        float z = array.get(3).getAsFloat();
        float width = array.get(4).getAsFloat();
        float height = array.get(5).getAsFloat();
        float depth = array.get(6).getAsFloat();
        if (width <= 0.0F || height <= 0.0F || depth <= 0.0F) {
            LOGGER.warn("Skipping ferry crab box with non-positive size on {} '{}'", materialName);
            return null;
        }
        return new Box(tile, x, y, z, width, height, depth);
    }

    private static float[] readFloats(JsonElement element, int expected, float[] fallback) {
        if (element == null || !element.isJsonArray()) return fallback;
        JsonArray array = element.getAsJsonArray();
        if (array.size() < expected) return fallback;
        float[] result = new float[expected];
        for (int i = 0; i < expected; i++) result[i] = array.get(i).getAsFloat();
        return result;
    }

    record Box(int tile, float x, float y, float z, float width, float height, float depth) {
    }

    record Part(String name, float pivotX, float pivotY, float pivotZ,
                float rotationX, float rotationY, float rotationZ, List<Box> boxes) {
    }

    static final class ReloadListener extends SimplePreparableReloadListener<Void> {
        @Override
        protected Void prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
            return null;
        }

        @Override
        protected void apply(Void value, ResourceManager resourceManager, ProfilerFiller profiler) {
            clear();
        }
    }
}
