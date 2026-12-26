package dev.kansamu.pyrion;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Null OpenAL device, no save. Exercise the event registry and all actual weighted clips in the packaged client. */
final class BossAudioProbe {
    private static final Map<String,List<String>> events = new LinkedHashMap<>();
    private static final Set<String> opened = ConcurrentHashMap.newKeySet();
    private static int pass;
    private static final RandomSource random = RandomSource.create(2387L);

    static void opened(String id, String path) {
        if (path.startsWith("album/fx/1")) opened.add(id + "/" + path);
    }

    static boolean tick(Minecraft mc) throws IOException {
        if (events.isEmpty()) {
            if (!"null".equals(System.getenv("ALSOFT_DRIVERS"))) throw new IllegalStateException("No silent output");
            try (var resource = mc.getResourceManager().openAsReader(Pyrion.id("sounds.json"))) {
                var json = JsonParser.parseReader(resource).getAsJsonObject();
                for (var id : json.keySet()) {
                    if (!id.matches("(?:boss|stag|golem)\\..+")) continue;
                    if (!BuiltInRegistries.SOUND_EVENT.containsKey(Pyrion.id(id))) throw new IllegalStateException(id);
                    var files = new ArrayList<String>();
                    for (var s : json.getAsJsonObject(id).getAsJsonArray("sounds")) {
                        String name = s.isJsonPrimitive() ? s.getAsString() : s.getAsJsonObject().get("name").getAsString();
                        files.add(id + "/" + name.substring(Pyrion.ID.length() + 1));
                    }
                    events.put(id, files);
                }
            }
            if (events.isEmpty()) throw new IllegalStateException("No boss audio entries");
        }
        var pending = events.entrySet().stream().filter(e -> !opened.containsAll(e.getValue())).toList();
        if (pending.isEmpty()) {
            System.out.println("BOSS_AUDIO_PASS events=" + events.size() + " clips=" + opened.size());
            return true;
        }
        if (++pass > 900) throw new IllegalStateException("Missing clips " + pending);
        for (int i=0; i<Math.min(pending.size(), 3); i++) {
            var entry = pending.get((pass*3+i)%pending.size());
            mc.getSoundManager().play(new SimpleSoundInstance(Pyrion.id(entry.getKey()), SoundSource.HOSTILE,
                    .1f, 1, RandomSource.create(random.nextLong()), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
        }
        return false;
    }
}
