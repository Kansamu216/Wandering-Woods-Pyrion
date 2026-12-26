package dev.kansamu.pyrion;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class WoodlandMusic {
    private enum Cue {
        CANOPY(PyrionSounds.FOREST_PATH, false),
        CAVES(PyrionSounds.UNDERRIVER, false),
        STAG(PyrionSounds.CROWN_STAG, true),
        BLOOM(PyrionSounds.CROWN_BLOOM, true),
        FORGE(PyrionSounds.EMBER_OATH, true),
        DRIVE(PyrionSounds.EMBER_DRIVE, true),
        BREAK(PyrionSounds.EMBER_BREAK, true),
        LOSSA_GUARD(PyrionSounds.LOSSA_GUARD_MUSIC, true),
        LOSSA_EEL(PyrionSounds.LOSSA_EEL_MUSIC, true),
        LOSSA_MARLIN(PyrionSounds.LOSSA_MARLIN_MUSIC, true);

        final Supplier<SoundEvent> sound;
        final boolean battle;

        Cue(Supplier<SoundEvent> sound, boolean battle) {
            this.sound = sound;
            this.battle = battle;
        }
    }

    private static final int SAMPLE_TICKS = 5;
    private static final int REGION_TICKS = 100;
    private static Track current;
    private static Track outgoing;
    private static Cue selected;
    private static int regionTicks;
    private static int quietTicks;
    private static int sampleIn;

    @SubscribeEvent
    public static void select(SelectMusicEvent event) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.dimension() == GroveTravel.WOODS) event.setMusic(null);
    }

    private static Cue scene(ClientLevel level, BlockPos pos) {
        var lossa = lossaCue(level, pos);
        if (lossa != null) return lossa;
        boolean forge = CrownStone.inForge(pos);
        if (forge || CrownStone.inside(pos)) {
            var altar = forge ? CrownStone.FORGE : CrownStone.SITE;
            if (level.hasChunkAt(altar)) {
                var seal = level.getBlockState(altar);
                if (seal.getBlock() instanceof CrownStone && seal.getValue(CrownStone.ACTIVE)) {
                    return battleCue(level, forge);
                }
            }
        }
        // Deep rock pockets sometimes resolve to a surface biome between two cave samples.
        if (pos.getY() < 12 && Underwood.contains(pos.getX(), pos.getZ())) return Cue.CAVES;
        var biome = level.getBiome(pos);
        return biome.is(Pyrion.id("underriver")) || biome.is(Pyrion.id("glowroot_grotto"))
                || biome.is(Pyrion.id("hanging_forest")) ? Cue.CAVES : Cue.CANOPY;
    }

    private static Cue lossaCue(ClientLevel level, BlockPos pos) {
        var area = new AABB(pos).inflate(64);
        for (var boss : level.getEntitiesOfClass(LossaGuardian.class, area)) {
            if (!boss.isAlive() || !boss.inside(pos.getCenter())) continue;
            return switch (boss.kind()) {
                case GUARD -> Cue.LOSSA_GUARD;
                case EEL -> Cue.LOSSA_EEL;
                case MARLIN -> Cue.LOSSA_MARLIN;
            };
        }
        return null;
    }

    private static Cue battleCue(ClientLevel level, boolean forge) {
        // The active seal and the tracked entity can arrive in different packets.
        if (forge) {
            for (var golem : level.getEntitiesOfClass(ForgeGolem.class, CrownStone.FORGE_AREA)) {
                if (!golem.isAlive()) continue;
                return switch (golem.phase()) {
                    case 0 -> Cue.FORGE;
                    case 1 -> Cue.DRIVE;
                    default -> Cue.BREAK;
                };
            }
            return selected == Cue.BREAK || selected == Cue.DRIVE ? selected : Cue.FORGE;
        }
        for (var stag : level.getEntitiesOfClass(CrownStag.class, CrownStone.AREA)) {
            if (stag.isAlive()) return stag.enraged() ? Cue.BLOOM : Cue.STAG;
        }
        return selected == Cue.BLOOM ? selected : Cue.STAG;
    }

    private static void choose(Cue next, SoundManager audio) {
        if (selected == next) {
            regionTicks = 0;
            return;
        }
        if (selected != null && !selected.battle && !next.battle) {
            regionTicks += SAMPLE_TICKS;
            if (regionTicks < REGION_TICKS) return;
        }
        regionTicks = 0;
        if (current != null) {
            if (outgoing != null) audio.stop(outgoing);
            outgoing = current;
            outgoing.retiring = true;
            outgoing.quickFade = next.battle;
            current = null;
        }
        quietTicks = next.battle ? 0 : selected == null ? 60 : selected.battle ? 160 : 30;
        selected = next;
    }

    private static void reset(SoundManager audio) {
        if (current != null) audio.stop(current);
        if (outgoing != null) audio.stop(outgoing);
        current = null;
        outgoing = null;
        selected = null;
        sampleIn = 0;
        regionTicks = 0;
        quietTicks = 0;
    }

    @SubscribeEvent
    public static void update(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var audio = mc.getSoundManager();
        if (mc.level == null || mc.player == null || mc.level.dimension() != GroveTravel.WOODS
                || !mc.player.isAlive() || mc.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0
                || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0) {
            if (selected != null) reset(audio);
            return;
        }
        if (mc.isPaused()) return;
        if (outgoing != null && !audio.isActive(outgoing)) outgoing = null;
        if (sampleIn-- <= 0) {
            sampleIn = SAMPLE_TICKS - 1;
            var pos = mc.player.blockPosition();
            if (mc.level.hasChunkAt(pos)) choose(scene(mc.level, pos), audio);
        }
        if (selected == null) return;
        if (current != null) {
            if (audio.isActive(current)) return;
            // A resource reload or failed stream can interrupt a loop. Back off before retrying.
            quietTicks = selected.battle ? 40 : 1800 + mc.level.random.nextInt(1500);
            current = null;
        }
        if (quietTicks > 0) {
            quietTicks--;
            return;
        }
        current = new Track(selected);
        audio.play(current);
    }

    private static final class Track extends AbstractTickableSoundInstance {
        private boolean retiring;
        private boolean quickFade;

        Track(Cue cue) {
            super(cue.sound.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            relative = true;
            attenuation = Attenuation.NONE;
            looping = cue.battle;
            volume = looping ? .48f : .01f;
        }

        @Override public void tick() {
            float goal = looping ? .65f : .73f;
            if (retiring) {
                volume = Mth.approach(volume, 0, quickFade ? .105f : looping ? .041f : .032f);
                if (volume <= 0) stop();
            } else {
                volume = Mth.approach(volume, goal, looping ? .04f : .014f);
            }
        }
    }
}
