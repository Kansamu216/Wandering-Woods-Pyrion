package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.AbstractEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import dev.engine_room.flywheel.api.model.Model;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;

/** One pool per rigid mesh. A moving highlight never forces later limbs to be reallocated. */
final class BossVisual<T extends Entity> extends AbstractEntityVisual<T> implements SimpleDynamicVisual, MachineAnimation.Output {
    @FunctionalInterface interface Emitter<T> {
        void draw(T entity, float partial, PoseStack pose, MachineAnimation.Output emit);
    }
    private static final class Pool {
        final ArrayList<TransformedInstance> instances = new ArrayList<>();
        int cursor;
        void trim() {
            while (instances.size() > cursor) instances.removeLast().delete();
            cursor = 0;
        }
    }
    private final Emitter<T> emitter;
    private final IdentityHashMap<Model, Pool> pools = new IdentityHashMap<>();
    private final PoseStack pose = new PoseStack();


    static <T extends Entity> void register(EntityType<T> type, Emitter<T> emitter) {
        SimpleEntityVisualizer.builder(type)
                .factory((context, entity, partial) -> new BossVisual<>(context, entity, partial, emitter))
                .neverSkipVanillaRender().apply();
    }

    static boolean active(Entity entity) {
        return VisualizationManager.supportsVisualization(entity.level());
    }

    private BossVisual(VisualizationContext context, T entity, float partial, Emitter<T> emitter) {
        super(context, entity, partial);
        this.emitter = emitter;
    }

    @Override public void beginFrame(DynamicVisual.Context frame) {
        if (entity.isAlive() && !entity.isInvisible()) {
            var pos = getVisualPosition(frame.partialTick());
            pose.pushPose();
            pose.translate(pos.x,pos.y,pos.z);
            emitter.draw(entity, frame.partialTick(), pose, this);
            pose.popPose();
        }
        for (var pool : pools.values()) pool.trim();
    }
    @Override public void block(BlockState block, PoseStack transform) {
        submit(Models.block(block), transform, 0x00f000c0);
    }
    @Override public void part(MachineAnimation.Part part, PoseStack transform) {
        submit(MachineVisual.mesh(part), transform, 0x00b00090);
    }
    private void submit(Model model, PoseStack transform, int light) {
        var pool = pools.computeIfAbsent(model, key -> new Pool());
        if (pool.cursor == pool.instances.size()) {
            var instance = instancerProvider().instancer(InstanceTypes.TRANSFORMED, model).createInstance();
            instance.light(light);
            pool.instances.add(instance);
        }
        var instance = pool.instances.get(pool.cursor++);
        instance.setTransform(transform);
        instance.setChanged();
    }
    @Override protected void _delete() {
        for (var pool : pools.values()) {
            for (var instance : pool.instances) instance.delete();
        }
        pools.clear();
    }
}
