package dev.kansamu.pyrion;

import java.lang.ref.WeakReference;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** One visual time for all native shafts in the current client world. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
final class RotorClock {
    private static WeakReference<Level> world = new WeakReference<>(null);
    private static final RotorClock SHARED = new RotorClock();
    private double current = Double.NaN;
    private double previous;

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        var level = event.getLevel();
        if (!level.isClientSide) return;
        if (world.get() != level) {
            world = new WeakReference<>(level);
            SHARED.current = Double.NaN;
        }
        SHARED.advance(level.getGameTime());
    }

    void advance(long gameTime) {
        // The server occasionally rewinds the client by several ticks. Pay that difference
        // back at most one eighth of a tick per tick, even when the rotor is off screen.
        if (Double.isNaN(current) || Math.abs(gameTime - current) > 80) {
            previous = gameTime;
            current = previous + 1;
            return;
        }
        previous = current;
        current = previous + 1 + Math.clamp(gameTime - previous, -.125, .125);
    }

    double sample(float partial) {
        return previous + (current - previous) * Math.clamp(partial, 0f, 1f);
    }

    static double time(Level level, float partial) {
        if (world.get() == level) return SHARED.sample(partial);
        return level.getGameTime() + (double) partial;
    }
}
