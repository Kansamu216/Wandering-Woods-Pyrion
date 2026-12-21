package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.minecraft.RigVertices;
import java.util.IdentityHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.level.block.state.BlockState;

/** Render-thread cache for the fixed set of drive parts. Never retain world or machine state. */
record NativeDrive(MultiBufferSource buffers, int light, int overlay) implements MachineAnimation.Output {
    private static final IdentityHashMap<MachineAnimation.Part, RigVertices> MESHES = new IdentityHashMap<>();

    static void invalidate() { MESHES.clear(); }

    private static RigVertices bake(MachineAnimation.Part part) {
        var mesh = new RigVertices();
        part.draw(new PoseStack(), mesh, 0, OverlayTexture.NO_OVERLAY);
        return mesh;
    }

    @Override public void part(MachineAnimation.Part part, PoseStack pose) {
        var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        MESHES.computeIfAbsent(part, NativeDrive::bake).drawDrive(pose.last(), buffer, light, overlay);
    }

    @Override public void block(BlockState state, PoseStack pose) {
        new MachineAnimation.Direct(buffers, light, overlay).block(state, pose);
    }
}
