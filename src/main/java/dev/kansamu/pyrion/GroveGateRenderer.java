package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Local origin is the centre of the threshold's top edge. One unit is one block texel. */
final class GroveGateRenderer implements BlockEntityRenderer<GroveThreshold.Gate> {
    private static final ResourceLocation VEIL = Pyrion.id("textures/grove_veil.png");
    private static final ResourceLocation BARK = Pyrion.id("block/forge/bark");
    private static final ResourceLocation TIMBER = Pyrion.id("block/jadevein_planks");
    private static final ResourceLocation MOSS = Pyrion.id("block/forge/sage_wrap");
    private static final ResourceLocation VINE = Pyrion.id("block/leafdrop_vine");
    private static final ResourceLocation TIP = Pyrion.id("block/leafdrop_vine_tip");

    @Override public AABB getRenderBoundingBox(GroveThreshold.Gate gate) {
        return new AABB(gate.getBlockPos()).inflate(2.4, 0, 2.4).expandTowards(0, 4.5, 0);
    }

    @Override public void render(GroveThreshold.Gate gate, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        int preview = WorkshopRenderer.previewTime(gate);
        long now = preview >= 0 ? preview : gate.getLevel().getGameTime();
        var across = gate.visibleFrame(now);
        if (across == null) return;
        float time = now % 24000 + partial;
        float open = gate.opening(now, partial);
        float dx = .5f + .5f * across.getStepX();
        float dz = .5f + .5f * across.getStepZ();
        pose.pushPose();
        pose.translate(dx, 1, dz);
        pose.mulPose(Axis.YP.rotationDegrees(switch (across) {
            case WEST -> 180;
            case NORTH -> 90;
            case SOUTH -> -90;
            default -> 0;
        }));
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        var shell = new WorkshopRenderer.Parts(pose.last(), vertices, light, overlay);
        // Let the actual redheart posts and jadevein lintel show through.
        for (int side = -1; side <= 1; side += 2) {
            int x = side * 24;
            shell.box(BARK, x - 9, -16, -9, x + 9, -11, 9);
            float outside = x + side * 6;
            float inside = x - side * 7;
            shell.box(BARK, outside - 2.5f, -11, -8.4f, outside + 2.5f, 42, 8.4f);
            shell.box(BARK, inside - 1.5f, -11, -8.35f, inside + 1.5f, 42, 8.35f);
            shell.box(MOSS, x - 8.5f, 42, -8.5f, x + 8.5f, 45, 8.5f);
            shell.box(BARK, x - 9, 45, -9, x + 9, 48, 9);
            for (int step = 0; step < 3; step++) {
                int edge = side * (15 - 2 * step);
                shell.box(BARK, edge - 1, 42 + step * 2, -6, edge + 1, 48, 6);
            }
        }
        shell.box(TIMBER, -16, -16, -8.25f, 16, -.25f, 8.25f);
        shell.box(BARK, -16.25f, -3, -8.55f, 16.25f, .12f, 8.55f);
        shell.box(MOSS, -33, 63, -8.5f, 33, 65, 8.5f);
        for (int face = 0; face < 2; face++) {
            foliage(pose.last(), vertices, light, overlay, time);
            pose.mulPose(Axis.YP.rotationDegrees(180));
        }

        if (open > 0) {
            // One translucent sheet. The 8 x 8 frame grid loops every four seconds.
            int frame = (int) (time % 80 * .8f);
            float u = (frame % 8) / 8f;
            float v = (frame / 8 + 1) / 8f;
            float top = 48 * open;
            var veil = buffers.getBuffer(RenderType.entityTranslucent(VEIL));
            int glow = LightTexture.pack(Math.max(12, LightTexture.block(light)), LightTexture.sky(light));
            point(pose.last(), veil, -16, 0, 0, u, v, glow, overlay);
            point(pose.last(), veil, 16, 0, 0, u + .125f, v, glow, overlay);
            point(pose.last(), veil, 16, top, 0, u + .125f, v - open / 8, glow, overlay);
            point(pose.last(), veil, -16, top, 0, u, v - open / 8, glow, overlay);
        }
        pose.popPose();
    }

    private static void foliage(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, float time) {
        var atlas = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
        for (int side = -1; side <= 1; side += 2) {
            int count = side < 0 ? 2 : 1;
            float x = side * 26;
            for (int i = 0; i < count; i++) {
                var sprite = atlas.apply(i == count - 1 ? TIP : VINE);
                float y = 62 - i * 16;
                float drift = Mth.sin(time * .04f + side) * .6f;
                float start = x + i * drift;
                float end = start + drift;
                point(pose, out, start - 8, y, 11.5f, sprite.getU0(), sprite.getV0(), light, overlay);
                point(pose, out, end - 8, y - 16, 11.5f, sprite.getU0(), sprite.getV1(), light, overlay);
                point(pose, out, end + 8, y - 16, 11.5f, sprite.getU1(), sprite.getV1(), light, overlay);
                point(pose, out, start + 8, y, 11.5f, sprite.getU1(), sprite.getV0(), light, overlay);
            }
        }
    }

    private static void point(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z,
                              float u, float v, int light, int overlay) {
        out.addVertex(pose.pose(), x, y, z).setColor(-1).setUv(u, v)
                .setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
    }
}
