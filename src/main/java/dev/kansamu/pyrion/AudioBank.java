package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;

final class AudioBank {
    private static final Map<String, Supplier<SoundEvent>> EVENTS = new HashMap<>();

    static void register() {
        for (String key : AudioEvents.IDS) EVENTS.put(key, PyrionSounds.sound(key));
    }

    static SoundEvent get(String key) {
        var sound = EVENTS.get(key);
        if (sound == null) throw new IllegalArgumentException("Unknown Pyrion audio cue " + key);
        return sound.get();
    }
}
