package dev.kansamu.pyrion;

import java.util.HashMap;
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
    private static final long[] beds = new long[3];
    private static long lastTick = -1;

    private static boolean audible(Level level, Vec3 pos, SoundEvent sound) {
        return level.isClientSide && level.getGameTime() >= ready.getOrDefault(sound, -1L)
                && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(pos) < 144;
    }

    static void accent(Level level, BlockPos pos, SoundEvent sound, float gain, int interval) {
        play(level, Vec3.atCenterOf(pos), sound, gain, 1, interval);
    }

    static void impact(Level level, Vec3 pos, SoundEvent sound, float pitch) {
        play(level, pos, sound, .72f, pitch, 3);
    }

    private static void play(Level level, Vec3 pos, SoundEvent sound, float gain, float pitch, int interval) {
        if (!audible(level, pos, sound)) return;
        ready.put(sound, level.getGameTime() + interval);
        level.playLocalSound(pos.x, pos.y, pos.z, sound, SoundSource.BLOCKS, gain, pitch, false);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;
        long now = level.getGameTime();
        if (now == lastTick || now % 6 != 0) return;
        if (now < lastTick || now > lastTick + 60) {
            ready.clear();
            java.util.Arrays.fill(beds, 0);
        }
        lastTick = now;
        int channel = 0;
        while (channel < beds.length && beds[channel] > now) channel++;
        if (channel == beds.length) return;
        var ear = mc.gameRenderer.getMainCamera().getPosition();
        BlockEntity nearest = nearest(level, ear);
        if (nearest == null) return;
        var sound = sound(nearest, now);
        boolean kiln = nearest instanceof Kiln;
        int duration = kiln ? 36 : nearest instanceof ForgingTable ? 16 : 31;
        beds[channel] = now + duration;
        play(level, Vec3.atCenterOf(nearest.getBlockPos()), sound, kiln ? .4f : .32f,
                .96f + level.random.nextFloat() * .09f, duration + 6 + level.random.nextInt(13));
    }

    private static BlockEntity nearest(ClientLevel level, Vec3 ear) {
        var pos = BlockPos.containing(ear);
        double distance = 144;
        BlockEntity closest = null;
        for (int x = (pos.getX()-12)>>4; x <= (pos.getX()+12)>>4; x++) {
            for (int z = (pos.getZ()-12)>>4; z <= (pos.getZ()+12)>>4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x,z);
                if (chunk == null) continue;
                for (var part : chunk.getBlockEntities().values()) {
                    if (part.isRemoved()) continue;
                    double d = part.getBlockPos().distToCenterSqr(ear);
                    if (d >= distance) continue;
                    var event = sound(part, lastTick);
                    if (event == null || ready.getOrDefault(event,-1L) > lastTick) continue;
                    closest = part;
                    distance = d;
                }
            }
        }
        return closest;
    }

    private static SoundEvent sound(BlockEntity part, long now) {
        if (part instanceof WorkshopMachine machine && machine.working()) {
            if (machine instanceof Kiln) return PyrionSounds.WORKSHOP_KILN.get();
            if (machine instanceof SteelFurnace) return PyrionSounds.WORKSHOP_FURNACE.get();
            if (machine instanceof ForgingTable && WorkshopMotion.clutchTravel(machine.animationPhase(0),
                    machine.animationDuration(), true) > .5f) return PyrionSounds.WORKSHOP_HOIST.get();
        }
        if (part instanceof SailRotor rotor && rotor.step != 0)
            return part.getBlockState().is(Pyrion.PRECISION_HUB.get())
                    ? PyrionSounds.WORKSHOP_PRECISION.get() : PyrionSounds.WORKSHOP_SAIL.get();
        if (part instanceof DriveRotor drive && Math.abs(drive.rotation().motion.rpm(now)) > .1f) {
            if (part.getBlockState().is(Pyrion.WHEEL.get())) return PyrionSounds.WORKSHOP_WHEEL.get();
            if (part.getBlockState().is(Pyrion.GEARBOX.get())) return PyrionSounds.WORKSHOP_GEAR.get();
        }
        return null;
    }
}
