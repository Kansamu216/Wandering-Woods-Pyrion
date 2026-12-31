package dev.kansamu.pyrion;

import dev.kansamu.pyrion.WorkshopLoop.Kind;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Sample nearby work clocks independently of frame rate and the active renderer. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class WorkshopAudio {
    private static final Map<SoundEvent, Long> ready = new HashMap<>();
    private static final int CHANNELS = 3;
    static boolean running() { return !loops.isEmpty(); }
    private static final Map<Kind, WorkshopLoop> loops = new EnumMap<>(Kind.class);
    private static Map<BlockEntity, Integer> previous = new IdentityHashMap<>();
    private static ClientLevel world;
    private static long nextSwitch;
    private static long lastTick = -1;
    private static boolean pendingStart;

    // A six-tick polling interval can miss most of a fast lift. Coalesce nearby starts
    // into one scan at the end of the tick, even when several machines start together.
    static void started(BlockEntity part) {
        var mc = Minecraft.getInstance();
        if (part.getLevel() == mc.level && WorkshopLoop.kind(part) != null
                && part.getBlockPos().distToCenterSqr(mc.gameRenderer.getMainCamera().getPosition()) < 144)
            pendingStart = true;
    }

    private static boolean audible(Level level, Vec3 pos, SoundEvent sound) {
        return level.isClientSide && level == Minecraft.getInstance().level && level.getGameTime() >= ready.getOrDefault(sound, -1L)
                && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(pos) < 144;
    }

    static void accent(Level level, BlockPos pos, SoundEvent sound, float gain, int interval) {
        play(level, Vec3.atCenterOf(pos), sound, gain, 1, interval);
    }

    static void impact(Level level, Vec3 pos, SoundEvent sound, float pitch) {
        play(level, pos, sound, .72f, pitch, 3);
    }

    static void play(Level level, Vec3 pos, SoundEvent sound, float gain, float pitch, int interval) {
        if (!audible(level, pos, sound)) return;
        ready.put(sound, level.getGameTime() + interval);
        level.playLocalSound(pos.x, pos.y, pos.z, sound, SoundSource.BLOCKS, gain, pitch, false);
    }

    private static void reset(ClientLevel level) {
        var manager = Minecraft.getInstance().getSoundManager();
        loops.values().forEach(manager::stop);
        loops.clear();
        previous.clear();
        ready.clear();
        lastTick = -1;
        pendingStart = false;
        nextSwitch = 0;
        world = level;
    }

    @SubscribeEvent public static void unload(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level && level == world) reset(null);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.player == null ? null : mc.level;
        if (level != world) reset(level);
        if (level == null || mc.isPaused()) return;
        long now = level.getGameTime();
        if (lastTick >= 0 && (now < lastTick || now > lastTick + 60)) reset(level);
        var ear = mc.gameRenderer.getMainCamera().getPosition();
        var manager = mc.getSoundManager();
        // Validate only the live channels every tick. Never load chunks for audio.
        loops.entrySet().removeIf(entry -> {
            var loop = entry.getValue();
            var part = loop.part;
            var pos = part.getBlockPos();
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null && chunk.getBlockEntities().get(pos) == part && !part.isRemoved()
                    && pos.distToCenterSqr(ear) < 144 && WorkshopLoop.direction(part, entry.getKey()) != 0
                    && manager.isActive(loop)) return false;
            manager.stop(loop);
            return true;
        });
        if (!pendingStart && lastTick >= 0 && now - lastTick < 6) return;
        pendingStart = false;
        lastTick = now;
        var selected = nearest(level, ear, now);
        loops.entrySet().removeIf(entry -> {
            if (selected.get(entry.getKey()) == entry.getValue().part) return false;
            manager.stop(entry.getValue());
            return true;
        });
        selected.forEach((kind, part) -> loops.computeIfAbsent(kind, key -> {
            var loop = new WorkshopLoop(key, part);
            manager.play(loop);
            return loop;
        }));
    }

    private static Map<Kind, BlockEntity> nearest(ClientLevel level, Vec3 ear, long now) {
        var pos = BlockPos.containing(ear);
        var candidates = new EnumMap<Kind, BlockEntity>(Kind.class);
        var current = new IdentityHashMap<BlockEntity, Integer>();
        BlockPos changed = null;
        SoundEvent cue = null;
        double distance = 144;
        for (int x = (pos.getX()-12)>>4; x <= (pos.getX()+12)>>4; x++) {
            for (int z = (pos.getZ()-12)>>4; z <= (pos.getZ()+12)>>4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x,z);
                if (chunk == null) continue;
                for (var part : chunk.getBlockEntities().values()) {
                    if (part.isRemoved()) continue;
                    double d = part.getBlockPos().distToCenterSqr(ear);
                    if (d >= 144) continue;
                    var kind = WorkshopLoop.kind(part);
                    if (kind == null) continue;
                    int direction = WorkshopLoop.direction(part, kind);
                    current.put(part, direction);
                    // Entering range or receiving a fresh chunk isn't a start event.
                    var before = previous.get(part);
                    if (before != null && before != direction && d < distance && now >= nextSwitch) {
                        var sound = transition(kind, before, direction);
                        if (sound != null && now >= ready.getOrDefault(sound, -1L)) {
                            changed = part.getBlockPos();
                            cue = sound;
                            distance = d;
                        }
                    }
                    if (direction == 0) continue;
                    var other = candidates.get(kind);
                    if (other == null || d < other.getBlockPos().distToCenterSqr(ear)) candidates.put(kind, part);
                }
            }
        }
        if (changed != null) {
            accent(level, changed, cue, .37f, 30);
            nextSwitch = now + 14;
        }
        previous = current;
        var selected = new EnumMap<Kind, BlockEntity>(Kind.class);
        candidates.entrySet().stream().sorted(Comparator.comparingDouble(e -> e.getValue().getBlockPos().distToCenterSqr(ear)))
                .limit(CHANNELS).forEach(e -> selected.put(e.getKey(), e.getValue()));
        return selected;
    }

    private static SoundEvent transition(Kind kind, int before, int after) {
        if (before * after < 0) return AudioBank.get("forge.reverse");
        if (after == 0) return kind == Kind.GEARS ? AudioBank.get("forge.free") : null;
        return switch (kind) {
            case KILN, BLAST -> AudioBank.get("forge.ignite");
            case WHEEL -> AudioBank.get("forge.wheel");
            case SAIL -> AudioBank.get("forge.sail");
            case GEARS, PRESS -> AudioBank.get("forge.couple");
            default -> null;
        };
    }
}
