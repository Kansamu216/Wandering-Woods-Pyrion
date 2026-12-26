package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kansamu.fx.minecraft.RigVertices;
import java.util.IdentityHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** Original pre-baked path kept only as a reference for GPU comparisons. */
final class FullBatch extends ForgeBatch {
    private static final int LIGHT = 0x00b00090;
    private static final IdentityHashMap<MachineAnimation.Part, RigVertices> MESHES = new IdentityHashMap<>();
    private final MultiBufferSource buffers;
    private final Vector3f point = new Vector3f();
    private final Vector3f normal = new Vector3f();

    FullBatch(MultiBufferSource buffers) { super(buffers,null); this.buffers = buffers; }

    static void invalidate() { MESHES.clear(); }

    private static RigVertices bake(MachineAnimation.Part part) {
        var mesh = new RigVertices();
        part.draw(new PoseStack(), mesh, LIGHT, OverlayTexture.NO_OVERLAY);
        return mesh;
    }

    @Override public void part(MachineAnimation.Part part, PoseStack pose) {
        // The thrusters and flash blade can change the active buffer between parts.
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        write(part, pose.last(), out);
    }

    @Override int write(MachineAnimation.Part part, PoseStack.Pose pose, VertexConsumer out) {
        var mesh = MESHES.computeIfAbsent(part, FullBatch::bake);
        var matrix = pose.pose();
        // Each WorkshopRenderer box face is one white quad with a single normal.
        for (int i = 0, n = mesh.vertexCount(); i < n; i += 4) {
            pose.transformNormal(mesh.normalX(i), mesh.normalY(i), mesh.normalZ(i), normal);
            for (int j = i; j < i + 4; j++) {
                matrix.transformPosition(mesh.x(j), mesh.y(j), mesh.z(j), point);
                out.addVertex(point.x, point.y, point.z, -1, mesh.u(j), mesh.v(j),
                        mesh.overlay(j), mesh.light(j), normal.x, normal.y, normal.z);
            }
        }
        return mesh.vertexCount();
    }

    @Override public void block(BlockState state, PoseStack pose) {
        new MachineAnimation.Direct(buffers, LIGHT, OverlayTexture.NO_OVERLAY).block(state, pose);
    }
}
