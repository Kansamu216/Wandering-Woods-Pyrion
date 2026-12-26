package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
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
        implements SimpleDynamicVisual, MachineAnimation.Output {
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

    private record Slot(Model model, TransformedInstance instance) {}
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
            if (target == detail && target > 0 && policy.millis() < nextUpdate) return;
            detail = target;
            // Sample the shared absolute clock, never integrate a reduced number of ticks.
            int interval = switch (policy.quality()) {
                case LOW -> detail == 2 ? 66 : 33;
                case BALANCED -> detail == 2 ? 33 : 16;
                case HIGH -> detail == 2 ? 16 : 0;
                default -> 0;
            };
            nextUpdate = policy.millis() + (detail == 0 ? 0 : interval);
            applyPose(context.partialTick());
        }
    }

    private void applyPose(float partial) {
        cursor = 0;
        animation.pose(blockEntity, partial, pose, this);
        // Disassembled sails and disconnected shaft sockets may shrink the rig in place.
        while (slots.size() > cursor) slots.removeLast().instance().delete();
    }

    @Override public void part(MachineAnimation.Part part, PoseStack pose) {
        submit(mesh(part), pose);
    }

    @Override public void block(BlockState state, PoseStack pose) {
        submit(Models.block(state), pose);
    }

    private void submit(Model model, PoseStack pose) {
        Slot slot = cursor < slots.size() ? slots.get(cursor) : null;
        if (slot == null || slot.model() != model) {
            var instance = instancerProvider().instancer(InstanceTypes.TRANSFORMED, model).createInstance();
            instance.light(light);
            var replacement = new Slot(model, instance);
            if (slot == null) slots.add(replacement);
            else slots.set(cursor, replacement).instance().delete();
            slot = replacement;
        }
        cursor++;
        var instance = slot.instance();
        if (!instance.pose.equals(pose.last().pose())) {
            instance.setTransform(pose);
            instance.setChanged();
        }
    }

    @Override public void updateLight(float partialTick) {
        light = computePackedLight();
        for (var slot : slots) {
            slot.instance().light(light);
            slot.instance().setChanged();
        }
    }

    @Override public void collectCrumblingInstances(Consumer<Instance> consumer) {
        for (var slot : slots) consumer.accept(slot.instance());
    }

    @Override protected void _delete() {
        for (var slot : slots) slot.instance().delete();
        slots.clear();
    }
}
