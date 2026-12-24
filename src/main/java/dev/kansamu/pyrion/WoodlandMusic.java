package dev.kansamu.pyrion;

import java.util.EnumSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/** One musical cue and one ambience loop. Each lane keeps at most one fading predecessor. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class WoodlandMusic {
    private static final Lane SCORE = new Lane(SoundSource.MUSIC);
    private static final Lane BED = new Lane(SoundSource.AMBIENT);
    private static final EnumSet<RegionMap.Region> visited = EnumSet.noneOf(RegionMap.Region.class);
    private static ClientLevel lastLevel;
    private static boolean woods, firstVisit, control;
    private static int sample, returnTime, workshopTime, studyTime, threat, ascentTime;
    private static SoundInstance phrase;
    private static int phraseWait;
    private record Scene(String music, String bed, boolean battle) {}

    @SubscribeEvent
    public static void select(SelectMusicEvent event) {
        if (control && Minecraft.getInstance().level == lastLevel) event.setMusic(null);
    }

    @SubscribeEvent
    public static void cue(PlaySoundEvent event) {
        var sound = event.getSound();
        if (sound == null || !Pyrion.ID.equals(sound.getLocation().getNamespace())) return;
        String name = sound.getLocation().getPath();
        if (woods && name.equals("under.rising")) ascentTime = 900;
        if (name.startsWith("phrase.") && sound != phrase) {
            if (phrase != null) Minecraft.getInstance().getSoundManager().stop(phrase);
            phrase = sound;
            phraseWait = 180;
        }
    }

    private static String battle(ClientLevel level, BlockPos pos) {
        if (CrownStone.inside(pos) || CrownStone.inForge(pos)) {
            boolean forge = CrownStone.inForge(pos);
            var altar = forge ? CrownStone.FORGE : CrownStone.SITE;
            if (level.hasChunkAt(altar)) {
                var block = level.getBlockState(altar);
                if (block.getBlock() instanceof CrownStone && block.getValue(CrownStone.ACTIVE))
                    return forge ? "ember_oath" : "crown_stag";
            }
        }
        for (var site : LossaTrials.SITES) {
            if (!site.containsArena(pos) || !level.hasChunkAt(site.cache)) continue;
            var seal = level.getBlockState(site.cache);
            if (seal.is(LossaTrials.CACHE.get()) && seal.getValue(LossaCache.ACTIVE)) {
                return switch (site) {
                    case GUARD -> "guard";
                    case EEL -> "eel";
                    case MARLIN -> "duet";
                };
            }
        }
        return null;
    }

    private static Scene landscape(Minecraft mc, BlockPos pos, RegionMap.Region region) {
        var level = mc.level;
        boolean night = level.isNight();
        boolean wet = mc.player.isUnderWater();
        int y = pos.getY();
        if (!woods) {
            if (returnTime > 0) return new Scene(night ? "moon" : "home", null, false);
            if (studyTime >= 50) return new Scene("study", "workshop", false);
            return workshopTime > 0 ? new Scene("workshop", "workshop", false) : new Scene(null, null, false);
        }
        switch (region) {
            case ELAN: return new Scene("elan", "elan", false);
            case SOVA: return new Scene("sova", wet ? "ice" : "sova", false);
            case CANYON: return new Scene("canyon", mc.player.isInWater() ? "steam" : "canyon", false);
            case LOSSA:
                if (wet) return new Scene("lossa", y < 0 ? "trench" : "channel", false);
                return new Scene(ascentTime > 0 ? "ascent" : "bay", "lossa", false);
            default: break;
        }
        var biome = level.getBiome(pos);
        if (y < 12 && Underwood.contains(pos.getX(), pos.getZ()) || biome.is(Pyrion.id("underriver"))
                || biome.is(Pyrion.id("glowroot_grotto")) || biome.is(Pyrion.id("hanging_forest")))
            return new Scene("underriver", "cavern", false);
        if (Math.abs(pos.getX() - QuarryTrail.X) < 42 && Math.abs(pos.getZ() - QuarryTrail.Z) < 50 && y < QuarryTrail.HEIGHT)
            return new Scene("quarry", "quarry", false);
        if (level.isRainingAt(pos)) return new Scene("rain", "rain", false);
        if (biome.is(Pyrion.id("fig_bank")) || biome.is(Pyrion.id("flooded_valley"))) return new Scene("stream", "creek", false);
        return night ? new Scene("night", "night", false) : new Scene("forest_path", "veyra", false);
    }

    // Lite keeps the same registry as Full. Resolve current pack weights after each reload
    // before taking control of vanilla music, including on the first visit and in arenas.
    static boolean available(SoundManager audio, String track) {
        var event = audio.getSoundEvent(Pyrion.id("music." + track));
        return event != null && event.getWeight() > 0;
    }

    private static void scene(Minecraft mc, SoundManager audio) {
        var level = mc.level;
        var pos = mc.player.blockPosition();
        if (!level.hasChunkAt(pos)) return;
        var region = woods ? RegionMap.at(pos.getX(), pos.getZ()) : RegionMap.Region.OUTER;
        String fight = woods ? battle(level, pos) : null;
        if (!woods) {
            if (WorkshopAudio.running() || mc.screen instanceof WorkshopScreen<?>) workshopTime = 200;
            else workshopTime = Math.max(0, workshopTime - 5);
            studyTime = mc.screen instanceof ResearchNoteScreen ? studyTime + 5 : 0;
        }
        var area = landscape(mc, pos, region);
        if (woods && fight == null && !SCORE.battle && mc.player.tickCount % 2 == 0
                && !level.getEntitiesOfClass(Monster.class, mc.player.getBoundingBox().inflate(13),
                    mob -> mob.isAlive() && mob.isAggressive()).isEmpty()) threat = 140;
        if (fight != null) {
            firstVisit = false;
            threat = 0;
            if (!SCORE.battle && phrase != null) {
                audio.stop(phrase);
                phrase = null;
            }
        }
        String music = fight != null ? fight : threat > 0 ? "encounter" : area.music();
        if (firstVisit && ("forest_path".equals(music) || "night".equals(music))) music = "theme";
        if (music != null && !available(audio, music)) music = null;
        if (control != (music != null)) {
            control = music != null;
            if (control) mc.getMusicManager().stopPlaying();
        }
        if (woods && fight == null && region != RegionMap.Region.OUTER && visited.add(region)) {
            String id = switch (region) {
                case VEYRA -> "gate";
                case ELAN -> "elan";
                case SOVA -> "sova";
                case LOSSA -> "lossa";
                case CANYON -> "canyon";
                default -> null;
            };
            if (id != null && phraseWait == 0 && mc.options.getSoundSourceVolume(SoundSource.MUSIC) > 0) {
                phrase = new Track(AudioBank.get("phrase." + id), SoundSource.MUSIC, false, .40f);
                audio.play(phrase);
                phraseWait = 180;
            }
        }
        SCORE.choose(audio, music, music != null && fight != null);
        BED.choose(audio, area.bed(), false);
        if (BED.current != null) BED.current.gain = fight != null ? .075f : .25f;
    }

    @SubscribeEvent
    public static void update(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var audio = mc.getSoundManager();
        if (lastLevel != mc.level || mc.player == null || !mc.player.isAlive()) {
            boolean entering = mc.level != null && mc.level.dimension() == GroveTravel.WOODS;
            boolean returning = woods && !entering && mc.level != null && mc.player != null && mc.player.isAlive();
            SCORE.clear(audio);
            BED.clear(audio);
            if (phrase != null) audio.stop(phrase);
            phrase = null;
            control = false;
            if (mc.level == null) visited.clear();
            firstVisit = entering && visited.isEmpty();
            lastLevel = mc.level;
            woods = entering;
            sample = threat = workshopTime = studyTime = ascentTime = phraseWait = 0;
            returnTime = returning ? 20 * 120 : 0;
        }
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.isPaused()) return;
        if (returnTime > 0) returnTime--;
        if (phraseWait > 0) phraseWait--;
        if (threat > 0) threat--;
        if (ascentTime > 0) ascentTime--;
        if (sample-- <= 0) {
            sample = 4;
            scene(mc, audio);
        }
        if (phrase != null && !audio.isActive(phrase)) phrase = null;
        SCORE.tick(mc, audio);
        BED.tick(mc, audio);
    }

    private static final class Lane {
        final SoundSource source;
        String selected, pending;
        int dwell, wait;
        Track current, fading;
        boolean battle;
        Lane(SoundSource source) { this.source = source; }

        void choose(SoundManager audio, String next, boolean urgent) {
            if (java.util.Objects.equals(next, selected)) {
                dwell = 0;
                pending = null;
                return;
            }
            if (!urgent && selected != null && next != null) {
                if (!next.equals(pending)) { pending = next; dwell = 0; }
                dwell += 5;
                if (dwell < (battle ? 10 : source == SoundSource.MUSIC ? 80 : 20)) return;
            }
            if (current != null) {
                if (fading != null) audio.stop(fading);
                fading = current;
                current = null;
                fading.fade = urgent ? .095f : battle ? .05f : .019f;
            }
            if ("theme".equals(selected)) firstVisit = false;
            wait = urgent || source == SoundSource.AMBIENT ? 0 : battle ? 140 : 25;
            selected = next;
            battle = urgent;
            dwell = 0;
            pending = null;
        }

        void clear(SoundManager audio) {
            if (current != null) audio.stop(current);
            if (fading != null) audio.stop(fading);
            current = fading = null;
            selected = pending = null;
            wait = dwell = 0;
            battle = false;
        }

        void tick(Minecraft mc, SoundManager audio) {
            if (fading != null && !audio.isActive(fading)) fading = null;
            if (selected == null) return;
            if (mc.options.getSoundSourceVolume(source) <= 0 || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0) {
                clear(audio);
                return;
            }
            if (current != null) {
                if (audio.isActive(current)) return;
                current = null;
                if ("theme".equals(selected)) firstVisit = false;
                wait = battle || source == SoundSource.AMBIENT ? 30 : 900;
            }
            if (wait > 0) { wait--; return; }
            if (source == SoundSource.MUSIC && !battle && phrase != null) return;
            SoundEvent sound = switch (selected) {
                case "forest_path" -> PyrionSounds.FOREST_PATH.get();
                case "underriver" -> PyrionSounds.UNDERRIVER.get();
                case "crown_stag" -> PyrionSounds.CROWN_STAG.get();
                case "ember_oath" -> PyrionSounds.EMBER_OATH.get();
                default -> AudioBank.get((source == SoundSource.MUSIC ? "music." : "beds.") + selected);
            };
            current = new Track(sound, source, battle || source == SoundSource.AMBIENT,
                    source == SoundSource.AMBIENT ? .25f : battle ? .59f : .52f);
            audio.play(current);
        }
    }

    private static final class Track extends AbstractTickableSoundInstance {
        float gain, fade;

        Track(SoundEvent sound, SoundSource source, boolean loop, float gain) {
            super(sound, source, SoundInstance.createUnseededRandom());
            relative = true;
            attenuation = Attenuation.NONE;
            looping = loop;
            this.gain = gain;
            volume = loop && source == SoundSource.MUSIC ? .32f : .025f;
        }
        @Override public void tick() {
            volume = Mth.approach(volume, fade > 0 ? 0 : gain, fade > 0 ? fade : .022f);
            if (volume <= 0) stop();
        }
    }
}
