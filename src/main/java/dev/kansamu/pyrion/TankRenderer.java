package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

final class TankRenderer implements BlockEntityRenderer<Tank> {
    @Override
    public void render(Tank tank, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = tank.getBlockState();
        boolean north = state.getValue(TankBlock.NORTH);
        boolean south = state.getValue(TankBlock.SOUTH);
        boolean west = state.getValue(TankBlock.WEST);
        boolean east = state.getValue(TankBlock.EAST);
        boolean drawX = state.getValue(TankBlock.GAUGE_X) && (!north || !south);
        boolean drawZ = state.getValue(TankBlock.GAUGE_Z) && (!west || !east);
        if (!drawX && !drawZ) return;

        float ratio = tank.fillRatio();
        if (ratio <= 0) return;
        boolean above = state.getValue(TankBlock.ABOVE);
        float bottom = state.getValue(TankBlock.BELOW) ? 0f : 3f / 16f;
        float ceiling = above ? 1f : 12f / 16f;
        float top = bottom + (ceiling - bottom) * ratio;
        var atlas = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
        var flow = atlas.apply(PyrionClient.FLOWING_TEXTURE);
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        int fluidLight = WorkshopGlow.light(light, 7);
        // A full lower cell joins the cell above without a second illuminated horizon.
        int surfaceLight = ratio >= 1 && above ? fluidLight : WorkshopGlow.light(light, 11);
        var vertex = pose.last();
        // Draw only the four inset windows. The beveled corners have no fluid faces.
        float inset = .875f / 16f;
        if (drawX) {
            float left = start(west, east);
            float right = 1 - start(east, west);
            if (!north) side(vertices, vertex, flow, Direction.NORTH, right, inset, left, inset, bottom, top, fluidLight, surfaceLight, overlay);
            if (!south) side(vertices, vertex, flow, Direction.SOUTH, left, 1-inset, right, 1-inset, bottom, top, fluidLight, surfaceLight, overlay);
        }
        if (drawZ) {
            float front = start(north, south);
            float back = 1 - start(south, north);
            if (!west) side(vertices, vertex, flow, Direction.WEST, inset, front, inset, back, bottom, top, fluidLight, surfaceLight, overlay);
            if (!east) side(vertices, vertex, flow, Direction.EAST, 1-inset, back, 1-inset, front, bottom, top, fluidLight, surfaceLight, overlay);
        }
    }

    // A two-wide window straddles two blocks. Odd widths use one centered panel.
    private static float start(boolean previous, boolean next) {
        if (previous && next) return 6f / 16f;
        if (previous) return 0f;
        return next ? 14.5f / 16f : 7f / 16f;
    }

    private static void side(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite, Direction normal,
                             float x1, float z1, float x2, float z2, float bottom, float top, int light, int surfaceLight, int overlay) {
        float u1 = normal.getAxis() == Direction.Axis.X ? z1 : x1;
        float u2 = normal.getAxis() == Direction.Axis.X ? z2 : x2;
        float rim = Math.max(bottom, top - .8f / 16);
        if (surfaceLight != light && rim > bottom) {
            side(out, pose, sprite, normal, x1, z1, x2, z2, bottom, rim, light, light, overlay);
            bottom = rim;
        }
        add(out, pose, sprite, normal, x1, bottom, z1, u1, 1 - bottom, light, overlay);
        add(out, pose, sprite, normal, x2, bottom, z2, u2, 1 - bottom, light, overlay);
        add(out, pose, sprite, normal, x2, top, z2, u2, 1 - top, surfaceLight, overlay);
        add(out, pose, sprite, normal, x1, top, z1, u1, 1 - top, surfaceLight, overlay);
    }

    private static void add(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite, Direction normal,
                            float x, float y, float z, float u, float v, int light, int overlay) {
        out.addVertex(pose.pose(), x, y, z).setColor(255, 255, 255, 255)
                .setUv(sprite.getU(u), sprite.getV(v)).setOverlay(overlay).setLight(light)
                .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
    }
}
