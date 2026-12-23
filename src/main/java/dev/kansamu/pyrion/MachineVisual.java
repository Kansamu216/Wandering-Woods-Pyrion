package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.minecraft.RigVertices;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.material.Materials;
import dev.engine_room.flywheel.lib.material.SimpleMaterial;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.SimpleQuadMesh;
import dev.engine_room.flywheel.lib.model.SingleMeshModel;
import dev.engine_room.flywheel.lib.util.RendererReloadCache;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Client-only ownership of Flywheel models and per-machine instances. */
final class MachineVisual<T extends BlockEntity> extends AbstractBlockEntityVisual<T>
        implements SimpleDynamicVisual, MachineAnimation.HeatedOutput {
    private static final RendererReloadCache<MachineAnimation.Part, Model> MODELS =
            new RendererReloadCache<>(MachineVisual::bake);

    static void register() {
        registerType(Pyrion.DRIVE_BE.get(), DriveRenderer::animate, true);
        if (Pyrion.withCreate()) CreateCoupling.registerVisual();
        registerType(Pyrion.ROTOR.get(), SailRenderer::animate, false);
        registerType(Pyrion.STEEL_FURNACE_BE.get(), WorkshopRenderer::animate, false);
        registerType(Pyrion.FORGING_BE.get(), WorkshopRenderer::animate, false);
        registerType(Pyrion.ASSEMBLY_BE.get(), AssemblyRenderer::animate, false);
        registerType(Pyrion.KILN_BE.get(), WorkshopRenderer::animate, false);
    }

    static <T extends BlockEntity> void registerType(BlockEntityType<T> type, MachineAnimation<T> animation,
                                                          boolean fullyInstanced) {
        SimpleBlockEntityVisualizer.builder(type)
                .factory((context, entity, partial) -> new MachineVisual<>(context, entity, partial, animation))
                .skipVanillaRender(entity -> fullyInstanced)
                .apply();
    }

    static Model mesh(MachineAnimation.Part part) { return MODELS.get(part); }

    private static final class FlywheelVertices extends RigVertices
            implements dev.engine_room.flywheel.api.vertex.VertexList {}

    private static Model bake(MachineAnimation.Part part) {
        var vertices = new FlywheelVertices();
        part.draw(new PoseStack(), vertices, 0, OverlayTexture.NO_OVERLAY);
        if (vertices.isEmpty() || vertices.vertexCount() % 4 != 0) {
            throw new IllegalStateException("Incomplete workshop mesh: " + part);
        }
        var material = SimpleMaterial.builderOf(Materials.CUTOUT_MIPPED_BLOCK).backfaceCulling(false).build();
        return new SingleMeshModel(new SimpleQuadMesh(vertices), material);
    }

    private static final class Slot {
        Model model;
        int minimum;
        final TransformedInstance instance;

        Slot(Model model, TransformedInstance instance) {
            this.model = model;
            this.instance = instance;
        }
    }
    private final MachineAnimation<T> animation;
    private final boolean onShip;
    private final ArrayList<Slot> slots = new ArrayList<>();
    private final PoseStack pose = new PoseStack();
    private int light;
    private int cursor;
    private int detail;
    private long nextUpdate;

    @Override public int detail(BlockEntity unit) { return detail; }

    private MachineVisual(VisualizationContext context, T entity, float partial, MachineAnimation<T> animation) {
        super(context, entity, partial);
        this.animation = animation;
        onShip = !SableBridge.worldPosition(entity.getLevel(), entity.getBlockPos()).equals(entity.getBlockPos());
        light = computePackedLight();
        pose.translate(visualPos.getX(), visualPos.getY(), visualPos.getZ());
        applyPose(partial);
    }

    @Override public void beginFrame(DynamicVisual.Context context) {
        // The default one-block bounds would freeze the sails when only the hub is off screen.
        float radius = blockEntity instanceof SailRotor ? 25 : 6;
        // Sable embeds the entire plot. Culling its local coordinates against the world camera freezes the rig.
        if (onShip || context.frustum().testSphere(visualPos.getX() + .5f, visualPos.getY() + .5f,
                visualPos.getZ() + .5f, radius)) {
            var policy = RenderPolicy.current();
            int target = onShip ? 0 : policy.quality().detail(policy.distanceSq(blockEntity), detail);
            // The one-tick deformation crosses between the moving mesh and the workpiece renderer.
            if (target == detail && target > 0 && policy.millis() < nextUpdate
                    && !(blockEntity instanceof ForgingTable)) return;
            detail = target;
            // Sample the shared absolute clock, never integrate a reduced number of ticks.
            nextUpdate = policy.millis() + policy.quality().intervalMillis(detail);
            applyPose(context.partialTick());
        }
    }

    private void applyPose(float partial) {
        cursor = 0;
        animation.pose(blockEntity, partial, pose, this);
        // Disassembled sails and disconnected shaft sockets may shrink the rig in place.
        while (slots.size() > cursor) slots.removeLast().instance.delete();
    }

    @Override public void part(MachineAnimation.Part part, PoseStack pose) {
        submit(mesh(part), pose);
    }

    @Override public void block(BlockState state, PoseStack pose) {
        submit(Models.block(state), pose);
    }

    private void submit(Model model, PoseStack pose) {
        submit(model,pose,0);
    }

    @Override public void heated(MachineAnimation.Part part, PoseStack pose, int minimum) {
        submit(mesh(part),pose,minimum);
    }

    private void submit(Model model, PoseStack pose, int minimum) {
        Slot slot;
        if (cursor == slots.size()) {
            var instance = instancerProvider().instancer(InstanceTypes.TRANSFORMED, model).createInstance();
            instance.light(light);
            slot = new Slot(model, instance);
            slots.add(slot);
        } else {
            slot = slots.get(cursor);
            if (slot.model != model) {
                // Same visual and backend. Keep the handle, light and transform across rig changes.
                instancerProvider().instancer(InstanceTypes.TRANSFORMED, model).stealInstance(slot.instance);
                slot.model = model;
            }
        }
        cursor++;
        var instance = slot.instance;
        boolean dirty = false;
        if (slot.minimum!=minimum) {
            slot.minimum=minimum;
            instance.light(minimum==0?light:WorkshopGlow.light(light,minimum));
            dirty = true;
        }
        if (!instance.pose.equals(pose.last().pose())) {
            instance.setTransform(pose);
            dirty = true;
        }
        if (dirty) instance.setChanged();
    }

    @Override public void updateLight(float partialTick) {
        int next = computePackedLight();
        if (next == light) return;
        light = next;
        for (var slot : slots) {
            slot.instance.light(slot.minimum==0?light:WorkshopGlow.light(light,slot.minimum));
            slot.instance.setChanged();
        }
    }

    @Override public void collectCrumblingInstances(Consumer<Instance> consumer) {
        for (var slot : slots) consumer.accept(slot.instance);
    }

    @Override protected void _delete() {
        for (var slot : slots) slot.instance.delete();
        slots.clear();
    }
}
