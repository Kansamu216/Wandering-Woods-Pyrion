package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.AbstractEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import dev.engine_room.flywheel.lib.visual.util.SmartRecycler;
import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;

/** One pool per rigid mesh. A moving highlight never forces later limbs to be reallocated. */
class BossVisual<T extends Entity> extends AbstractEntityVisual<T> implements SimpleDynamicVisual, MachineAnimation.Output {
    @FunctionalInterface interface Emitter<T> {
        void draw(T entity, float partial, PoseStack pose, MachineAnimation.Output emit);
    }
    private final Emitter<T> emitter;
    private final SmartRecycler<Model, TransformedInstance> instances = new SmartRecycler<>(
            model -> instancerProvider().instancer(InstanceTypes.TRANSFORMED, model).createInstance());
    private final PoseStack pose = new PoseStack();

    static <T extends Entity> void register(EntityType<T> type, Emitter<T> emitter) {
        SimpleEntityVisualizer.builder(type)
                .factory((context, entity, partial) -> new BossVisual<>(context, entity, partial, emitter))
                .neverSkipVanillaRender().apply();
    }

    BossVisual(VisualizationContext context, T entity, float partial, Emitter<T> emitter) {
        super(context, entity, partial);
        this.emitter = emitter;
    }

    @Override public void beginFrame(DynamicVisual.Context frame) {
        instances.resetCount();
        if (entity.isAlive() && !entity.isInvisible()) {
            var pos = getVisualPosition(frame.partialTick());
            pose.pushPose();
            pose.translate(pos.x,pos.y,pos.z);
            emitter.draw(entity, frame.partialTick(), pose, this);
            pose.popPose();
        }
        // Also release the last frame's parts when hidden or switched to batched rendering.
        instances.discardExtra();
    }
    @Override public void block(BlockState block, PoseStack transform) {
        submit(Models.block(block), transform, 0x00f000c0);
    }
    @Override public void part(MachineAnimation.Part part, PoseStack transform) {
        submit(MachineVisual.mesh(part), transform, 0x00b00090);
    }
    private void submit(Model model, PoseStack transform, int light) {
        var instance = instances.get(model);
        if (instance.light != light || !instance.pose.equals(transform.last().pose())) {
            instance.light(light);
            instance.setTransform(transform);
            instance.setChanged();
        }
    }
    @Override protected void _delete() {
        instances.delete();
    }
}
