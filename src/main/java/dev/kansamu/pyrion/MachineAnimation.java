package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** One articulated pose for both the native renderer and the instanced renderer. */
@FunctionalInterface
interface MachineAnimation<T extends BlockEntity> {
    void pose(T machine, float partialTick, PoseStack transforms, Output output);

    // Each part is a stable model key. Its geometry must be independent of the machine and time.
    @FunctionalInterface
    interface Part {
        void draw(PoseStack pose, VertexConsumer vertices, int light, int overlay);

        static Part boxes(java.util.function.Consumer<WorkshopRenderer.Parts> geometry) {
            return (pose, vertices, light, overlay) ->
                    geometry.accept(new WorkshopRenderer.Parts(pose.last(), vertices, light, overlay));
        }
    }

    interface HeatedOutput extends Output {
        void heated(Part part,PoseStack pose,int minimum);
    }

    interface Output {
        default int detail(BlockEntity unit) { return RenderPolicy.current().directDetail(unit); }
        void part(Part part, PoseStack pose);
        void block(BlockState state, PoseStack pose);
    }

    record Direct(MultiBufferSource buffers, int light, int overlay) implements Output {
        @Override public void part(Part part, PoseStack pose) {
            var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
            part.draw(pose, buffer, light, overlay);
        }

        @Override public void block(BlockState state, PoseStack pose) {
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, light, overlay);
        }
    }
}
