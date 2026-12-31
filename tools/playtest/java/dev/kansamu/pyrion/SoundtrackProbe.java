package dev.kansamu.pyrion;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Client-side check for the single-JAR audio library. */
final class SoundtrackProbe {
    private static final Set<String> channels = ConcurrentHashMap.newKeySet();
    private static final List<String> effects = List.of(
            "boss.duet.aim", "golem.slam", "beds.veyra", "phrase.gate", "workshop.gear");
    private static List<String> tracks;
    private static int queued;
    private static int ticks;

    static void opened(String id) {
        channels.add(id);
    }

    private static void play(Minecraft mc, String id) {
        mc.getSoundManager().play(new SimpleSoundInstance(
                Pyrion.id(id), SoundSource.MASTER, .15f, 1, RandomSource.create(7),
                false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    private static void decode(Minecraft mc) throws java.io.IOException {
        int count = 0;
        long bytes = 0;
        for (var entry : mc.getResourceManager().listResources(
                "sounds", id -> id.getNamespace().equals("pyrion") && id.getPath().endsWith(".ogg")).entrySet()) {
            try (var in = entry.getValue().open();
                 var stream = new net.minecraft.client.sounds.JOrbisAudioStream(in)) {
                var pcm = stream.readAll();
                if (pcm.remaining() == 0) {
                    throw new IllegalStateException("Empty stream " + entry.getKey());
                }
                count++;
                bytes += pcm.remaining();
            } catch (Exception e) {
                throw new java.io.IOException("Failed to decode " + entry.getKey(), e);
            }
        }
        System.out.println("AUDIO_DECODE files=" + count + " pcmBytes=" + bytes + " source=single-jar");
    }

    static boolean tick(Minecraft mc) throws java.io.IOException {
        if (!"null".equals(System.getenv("ALSOFT_DRIVERS"))) {
            throw new IllegalStateException("No null driver");
        }
        var audio = mc.getSoundManager();
        if (++ticks == 5) {
            channels.clear();
            decode(mc);
            long files = mc.getResourceManager().listResources(
                    "sounds", id -> id.getNamespace().equals("pyrion") && id.getPath().endsWith(".ogg")).size();
            if (files != 673) {
                throw new IllegalStateException("Bad embedded OGG count " + files);
            }
            tracks = audio.getAvailableSounds().stream()
                    .filter(id -> id.getNamespace().equals(Pyrion.ID))
                    .map(id -> id.getPath())
                    .filter(name -> name.startsWith("music."))
                    .sorted()
                    .toList();
            if (tracks.size() != 26) {
                throw new IllegalStateException("Missing music events " + tracks);
            }
            // Open small batches. Streaming channels stay occupied until a track stops.
            var events = new java.util.ArrayList<>(effects);
            events.addAll(tracks);
            tracks = List.copyOf(events);
            queued = 0;
        }
        if (ticks < 5 || ticks % 10 != 5) {
            return false;
        }
        if (!channels.containsAll(tracks.subList(0, queued))) {
            if (ticks > 360) {
                var missing = new java.util.ArrayList<>(tracks.subList(0, queued));
                missing.removeAll(channels);
                throw new IllegalStateException("Channels missing: " + missing);
            }
            return false;
        }
        if (queued < tracks.size()) {
            audio.stop();
            int end = Math.min(queued + 4, tracks.size());
            while (queued < end) {
                play(mc, tracks.get(queued++));
            }
            return false;
        }
        System.out.println("AUDIO_PASS embedded=true channels=" + channels.size());
        audio.stop();
        return true;
    }
}
