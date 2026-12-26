package dev.kansamu.pyrion;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Title-screen integration check with the real sound manager and a null OpenAL device. */
final class SoundtrackProbe {
    private static final Set<String> channels = ConcurrentHashMap.newKeySet();
    private static final List<String> effects = List.of("boss.duet.aim", "golem.slam", "beds.veyra", "phrase.gate", "workshop.gear");
    private static List<String> tracks;
    private static int queued;
    private static CompletableFuture<Void> reload;
    private static int step, ticks;
    private static final boolean full = "audio-full".equals(System.getProperty("pyrion.trip"));

    static void opened(String id) { channels.add(id); }
    private static void play(Minecraft mc, String id) {
        mc.getSoundManager().play(new SimpleSoundInstance(Pyrion.id(id), SoundSource.MASTER,
                .15f, 1, RandomSource.create(7), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    private static void decode(Minecraft mc) throws java.io.IOException {
        int count=0, low=0;
        long bytes=0;
        for (var entry:mc.getResourceManager().listResources("sounds", id->id.getNamespace().equals("pyrion") && id.getPath().endsWith(".ogg")).entrySet()) {
            try (var in=entry.getValue().open(); var stream=new net.minecraft.client.sounds.JOrbisAudioStream(in)) {
                var pcm=stream.readAll();
                if (pcm.remaining()==0) throw new IllegalStateException("Empty stream "+entry.getKey());
                if (stream.getFormat().getSampleRate()==8000) low++;
                count++;
                bytes+=pcm.remaining();
            } catch (Exception e) {
                throw new java.io.IOException("Failed to decode "+entry.getKey(),e);
            }
        }
        System.out.println("SOUNDTRACK_DECODE files="+count+" compact="+low+" pcmBytes="+bytes);
    }

    static boolean tick(Minecraft mc) throws java.io.IOException {
        if (!"null".equals(System.getenv("ALSOFT_DRIVERS"))) throw new IllegalStateException("No null driver");
        if (reload != null) {
            if (!reload.isDone()) return false;
            reload.join();
            reload = null;
        }
        boolean enabled = full || step==1;
        var packs = mc.getResourcePackRepository();
        var audio = mc.getSoundManager();
        if (++ticks==5) {
            channels.clear();
            if (enabled) decode(mc);
            long files=mc.getResourceManager().listResources("sounds",id->id.getNamespace().equals("pyrion") && id.getPath().endsWith(".ogg")).size();
            if (files!=(enabled?673:650)) throw new IllegalStateException("Bad file count " + files + " at " + step + " packs=" + packs.getSelectedIds());
            tracks = audio.getAvailableSounds().stream().filter(id->id.getNamespace().equals(Pyrion.ID))
                    .map(id->id.getPath()).filter(name->name.startsWith("music.")).sorted().toList();
            if (tracks.size()!=26) throw new IllegalStateException("Missing music events " + tracks);
            queued=0;
            for (var track : tracks) if (WoodlandMusic.available(audio,track.substring(6))!=enabled)
                throw new IllegalStateException("Weight mismatch " + track);
            for (var id : effects) play(mc,id);

        }
        if (ticks<15) return false;
        // Three new streamed cues per batch to leave space for title music and ambience.
        if (enabled && ticks%10==5 && queued<tracks.size() && channels.containsAll(effects)
                && channels.containsAll(tracks.subList(0,queued))) {
            audio.stop();
            int end=Math.min(queued+3,tracks.size());
            while (queued<end) play(mc,tracks.get(queued++));
        }
        if (!channels.containsAll(effects) || enabled && !channels.containsAll(tracks)) {
            if (ticks>260) throw new IllegalStateException("Channels missing: " + channels);
            return false;
        }
        System.out.println("SOUNDTRACK_STEP full="+full+" enabled="+enabled+" channels="+channels);
        audio.stop();
        if (full || step==2) {
            System.out.println("SOUNDTRACK_PASS full="+full);
            return true;
        }
        String id=packs.getAvailableIds().stream().filter(k->k.startsWith("file/pyrion-soundtrack-")).findFirst().orElseThrow();
        if (!(step==0 ? packs.addPack(id) : packs.removePack(id))) throw new IllegalStateException("Cannot toggle " + id);
        ++step;
        ticks=0;
        reload=mc.reloadResourcePacks();
        return false;
    }
}
