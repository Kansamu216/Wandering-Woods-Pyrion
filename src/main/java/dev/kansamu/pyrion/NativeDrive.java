/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.vertex.PoseStack
 *  com.mojang.blaze3d.vertex.VertexConsumer
 *  net.minecraft.client.renderer.MultiBufferSource
 *  net.minecraft.client.renderer.RenderType
 *  net.minecraft.client.renderer.texture.OverlayTexture
 *  net.minecraft.client.renderer.texture.TextureAtlas
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.level.block.state.BlockState
 */
package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kansamu.pyrion.MachineAnimation;
import dev.kansamu.pyrion.RigVertices;
import java.util.IdentityHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

record NativeDrive(MultiBufferSource buffers, int light, int overlay) implements MachineAnimation.Output
{
    private static final IdentityHashMap<MachineAnimation.Part, RigVertices> MESHES = new IdentityHashMap();

    static void invalidate() {
        MESHES.clear();
    }

    private static RigVertices bake(MachineAnimation.Part part) {
        RigVertices mesh = new RigVertices();
        part.draw(new PoseStack(), mesh, 0, OverlayTexture.NO_OVERLAY);
        return mesh;
    }

    @Override
    public void part(MachineAnimation.Part part, PoseStack pose) {
        VertexConsumer buffer = this.buffers.getBuffer(RenderType.entityCutoutNoCull((ResourceLocation)TextureAtlas.LOCATION_BLOCKS));
        MESHES.computeIfAbsent(part, NativeDrive::bake).drawDrive(pose.last(), buffer, this.light, this.overlay);
    }

    @Override
    public void block(BlockState state, PoseStack pose) {
        new MachineAnimation.Direct(this.buffers, this.light, this.overlay).block(state, pose);
    }
}

