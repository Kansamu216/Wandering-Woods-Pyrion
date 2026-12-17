package dev.kansamu.fx.minecraft;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.kansamu.fx.FxClip;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.GsonHelper;

/** JSON timelines share an atlas with the host's block textures. Sprites are resolved after stitching. */
public final class FxLibrary implements ResourceManagerReloadListener {
    private final String namespace;
    private volatile Map<ResourceLocation, FxClip<ResourceLocation>> clips = Map.of();

    public FxLibrary(String namespace) {
        this.namespace = namespace;
    }

    public void play(ResourceLocation id, FxCanvas canvas, float time, float opacity) {
        var clip = clips.get(id);
        if (clip != null) clip.play(time, opacity, canvas.stride(), canvas);
    }

    @Override public void onResourceManagerReload(ResourceManager resources) {
        var next = new HashMap<ResourceLocation, FxClip<ResourceLocation>>();
        var files = resources.listResources("fx", id -> id.getNamespace().equals(namespace) && id.getPath().endsWith(".json"));
        files.forEach((file, resource) -> {
            String path = file.getPath();
            var id = file.withPath(path.substring(3, path.length() - 5));
            try (var reader = resource.openAsReader()) {
                var layers = new ArrayList<FxClip.Layer<ResourceLocation>>();
                for (var element : JsonParser.parseReader(reader).getAsJsonArray()) {
                    var obj = element.getAsJsonObject();
                    var kind = FxClip.Kind.valueOf(GsonHelper.getAsString(obj, "kind").toUpperCase(Locale.ROOT));
                    var sprite = ResourceLocation.parse(GsonHelper.getAsString(obj, "sprite"));
                    var color = GsonHelper.getAsString(obj, "color");
                    if (!color.matches("#[0-9A-Fa-f]{6}")) throw new IllegalArgumentException("Expected #RRGGBB");
                    float size = GsonHelper.getAsFloat(obj, "size");
                    layers.add(new FxClip.Layer<>(kind, sprite, Integer.parseInt(color.substring(1), 16),
                            GsonHelper.getAsFloat(obj, "start", 0), GsonHelper.getAsFloat(obj, "end", 1),
                            GsonHelper.getAsFloat(obj, "alpha", 1), size, GsonHelper.getAsFloat(obj, "end_size", size),
                            GsonHelper.getAsFloat(obj, "y", 0), GsonHelper.getAsFloat(obj, "rise", 0),
                            GsonHelper.getAsFloat(obj, "radius", 0), GsonHelper.getAsFloat(obj, "turns", 0),
                            GsonHelper.getAsInt(obj, "count", 1)));
                }
                next.put(id, new FxClip<>(layers));
            } catch (IOException | RuntimeException problem) {
                LogUtils.getLogger().warn("Could not load effect {}", file, problem);
                if (clips.containsKey(id)) next.put(id, clips.get(id));
            }
        });
        clips = Map.copyOf(next);
        LogUtils.getLogger().info("Loaded {} effect timelines for {}", next.size(), namespace);
    }
}
