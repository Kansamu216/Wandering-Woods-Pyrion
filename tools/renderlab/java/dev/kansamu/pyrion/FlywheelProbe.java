package dev.kansamu.pyrion;

import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.visual.Effect;
import dev.engine_room.flywheel.api.visual.EffectVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.backend.engine.InstanceHandleImpl;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.util.SmartRecycler;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.Blocks;

/** One-shot contract check on the active backend before sampling. Never packaged with the mod. */
final class FlywheelProbe implements Effect {
    private final ClientLevel level;
    private volatile boolean passed;

    FlywheelProbe(ClientLevel level) {
        this.level = level;
        VisualizationManager.getOrThrow(level).effects().queueAdd(this);
    }

    @Override public ClientLevel level() { return level; }

    @Override public EffectVisual<?> visualize(VisualizationContext context, float partial) {
        var a = Models.block(Blocks.STONE.defaultBlockState());
        var b = Models.block(Blocks.GOLD_BLOCK.defaultBlockState());
        var provider = context.instancerProvider();
        var pool = new SmartRecycler<Model, TransformedInstance>(
                model -> provider.instancer(InstanceTypes.TRANSFORMED, model).createInstance());
        try {
            pool.resetCount();
            var first = pool.get(a);
            var second = pool.get(b);
            var extra = pool.get(a);
            pool.discardExtra();
            pool.resetCount();
            require(pool.get(b) == second && pool.get(a) == first, "reuse by model");
            pool.discardExtra();
            require(handle(extra).index == -1 && handle(second).index >= 0, "trim only surplus");
            pool.resetCount();
            pool.discardExtra();
            require(handle(first).index == -1 && handle(second).index == -1, "empty frame");
            pool.resetCount();
            var restored = pool.get(a);
            require(restored != first, "restore after hidden frame");
            pool.discardExtra();
            pool.delete();
            require(handle(restored).index == -1, "visual deletion");
        } finally {
            pool.delete();
        }
        var part = provider.instancer(InstanceTypes.TRANSFORMED, a).createInstance();
        try {
            part.translate(1, 2, 3).light(0xb00090);
            part.setChanged();
            var handle = handle(part);
            var owner = handle.state;
            provider.instancer(InstanceTypes.TRANSFORMED, b).stealInstance(part);
            require(handle == part.handle() && handle.state != owner && handle.index >= 0, "transfer");
            require(part.pose.m30() == 1 && part.pose.m31() == 2 && part.pose.m32() == 3
                    && part.light == 0xb00090, "pose and light after transfer");
        } finally {
            part.delete();
        }
        passed = true;
        System.out.println("[LAB] Flywheel recycler + model transfer passed");
        return null;
    }

    // Only this lab check looks inside the pinned 1.0.7 backend. Indirect uses page ownership.
    private static InstanceHandleImpl<?> handle(TransformedInstance part) {
        return (InstanceHandleImpl<?>) part.handle();
    }

    void verify() { require(passed, "probe did not run during warmup"); }

    private static void require(boolean ok, String check) {
        if (!ok) throw new IllegalStateException("Flywheel probe failed: " + check);
    }
}
