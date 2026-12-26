package dev.kansamu.pyrion.forge1201.audio;

import dev.kansamu.pyrion.common.audio.AudioEvents;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Minimal Forge 1.20.1 registration bridge for the shared sound key list. */
public final class ForgeAudioEvents {
    public static final DeferredRegister<SoundEvent> EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PyrionIds.MOD_ID);

    private static final Map<String, RegistryObject<SoundEvent>> REGISTERED = registerSharedEvents();

    /** Registers this adapter's deferred sound events on a Forge mod event bus. */
    public static void register(IEventBus modEventBus) {
        EVENTS.register(modEventBus);
    }

    public static RegistryObject<SoundEvent> get(String key) {
        RegistryObject<SoundEvent> event = REGISTERED.get(key);
        if (event == null) {
            throw new IllegalArgumentException("Unknown Pyrion audio cue " + key);
        }
        return event;
    }

    public static int registeredCount() {
        return REGISTERED.size();
    }

    private static Map<String, RegistryObject<SoundEvent>> registerSharedEvents() {
        Map<String, RegistryObject<SoundEvent>> events = new LinkedHashMap<>();
        for (String key : AudioEvents.IDS) {
            ResourceLocation location = new ResourceLocation(PyrionIds.MOD_ID, key);
            events.put(key, EVENTS.register(key, () -> SoundEvent.createVariableRangeEvent(location)));
        }
        return Collections.unmodifiableMap(events);
    }

    private ForgeAudioEvents() {
    }
}
