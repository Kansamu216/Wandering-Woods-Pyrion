package dev.kansamu.pyrion;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.client.event.sound.SoundEvent.SoundSourceEvent;

/** Only present in the isolated playtest. Record actual audio channels after the resource was opened. */
@EventBusSubscriber(modid=Pyrion.ID, value=Dist.CLIENT)
public final class AudioTrace {
    @SubscribeEvent public static void sample(PlaySoundSourceEvent event) { log(event); }
    @SubscribeEvent public static void stream(PlayStreamingSourceEvent event) { log(event); }
    private static void log(SoundSourceEvent event) {
        var sound = event.getSound();
        if (System.getProperty("pyrion.trip", "").startsWith("audio-") && sound.getLocation().getNamespace().equals(Pyrion.ID))
            SoundtrackProbe.opened(sound.getLocation().getPath());
        if ("boss-audio".equals(System.getProperty("pyrion.trip")) && sound.getLocation().getNamespace().equals(Pyrion.ID))
            BossAudioProbe.opened(sound.getLocation().getPath(), sound.getSound().getLocation().getPath());
        if (!Boolean.getBoolean("pyrion.audioTour") && !Boolean.getBoolean("pyrion.audioTrace")) return;
        if (sound.getLocation().getNamespace().equals(Pyrion.ID))
            System.out.println("AUDIO_SOURCE " + sound.getLocation().getPath() + " " + sound.getSource()
                    + " " + sound.getSound().getLocation().getPath() + " pitch=" + sound.getPitch() + " volume=" + sound.getVolume());
        else if (Boolean.getBoolean("pyrion.audioTour"))
            System.out.println("AUDIO_OTHER " + sound.getLocation() + " " + sound.getSource());
    }
}
