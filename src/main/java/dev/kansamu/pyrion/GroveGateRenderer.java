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
import net.minecraft.world.phys.Vec3;

/** Local origin is the centre of the threshold's top edge. One unit is one block texel. */
final class GroveGateRenderer implements BlockEntityRenderer<GroveThreshold.Gate> {
    private static final ResourceLocation VEIL = Pyrion.id("textures/grove_veil.png");
    private static final ResourceLocation BARK = Pyrion.id("block/forge/bark");
    private static final ResourceLocation COPPER = Pyrion.id("block/forge/copper");
    private static final ResourceLocation WOOD = Pyrion.id("block/forge/wood");
    private static final ResourceLocation GOLD = Pyrion.id("block/icon_gold");
    private static final ResourceLocation LIGHT = Pyrion.id("block/icon_light");
    private static final ResourceLocation MOSS = Pyrion.id("block/forge/sage_wrap");
    private static final ResourceLocation REED = Pyrion.id("block/forge/old_brass");
    private static final ResourceLocation SEED = Pyrion.id("block/forge/hot_coal");
    private static final ResourceLocation CARVING = Pyrion.id("block/forge/marquetry");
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
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var eye = preview >= 0 ? new Vec3(4, 4, 7) : camera.subtract(Vec3.atLowerCornerOf(gate.getBlockPos())).subtract(dx, 2.5, dz);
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
        // These collars and the crown wrap all the way around the original timber.
        for (int side = -1; side <= 1; side += 2) {
            int x = side * 24;
            shell.box(BARK, x - 10, -16, -10, x + 10, -12, 10);
            shell.box(WOOD, x - 9, -12, -9, x + 9, -4, 9);
            shell.box(REED, x - 9.5f, -4, -9.5f, x + 9.5f, -2, 9.5f);
            shell.box(BARK, x - 9, -2, -9, x + 9, 1, 9);
            shell.box(REED, x - 8.6f, 38, -8.6f, x + 8.6f, 40, 8.6f);
            shell.box(BARK, x - 9, 40, -9, x + 9, 45, 9);
            shell.box(WOOD, x - 10, 45, -10, x + 10, 48, 10);
            shell.box(MOSS, x - 8.5f, 48, -8.5f, x + 8.5f, 61, 8.5f);
        }
        shell.box(BARK, -34, 61, -9, 34, 64.5f, 9);
        shell.box(WOOD, -27, 64.5f, -8, 27, 66, 8);
        shell.box(MOSS, -17, 66, -7, 17, 67.5f, 7);
        shell.box(BARK, -8, 67.5f, -6, 8, 69, 6);
        for (int side = 0; side < 2; side++) {
            var frame = new WorkshopRenderer.Parts(pose.last(), vertices, light, overlay);
            trim(frame, time, open);
            crown(pose, vertices, light, overlay, time, open);
            foliage(pose.last(), vertices, light, overlay, time);
            pose.mulPose(Axis.YP.rotationDegrees(180));
        }

        // Look through a moving aperture. Project the view onto the gate, never into neighbouring blocks.
        double lateral = eye.dot(Vec3.atLowerCornerOf(across.getNormal()));
        double depth = eye.dot(Vec3.atLowerCornerOf(across.getClockWise().getNormal()));
        if (depth < 0) {
            pose.mulPose(Axis.YP.rotationDegrees(180));
            lateral = -lateral;
        }
        float distance = (float) Math.abs(depth);
        float u = (float) Mth.clamp(-lateral / (distance + 1), -.86, .86) * .12f;
        float v = (float) Mth.clamp(eye.y / (distance + 1), -.75, .75) * .10f;
        var veil = buffers.getBuffer(RenderType.entityCutoutNoCull(VEIL));
        int glow = LightTexture.pack(13, LightTexture.sky(light));
        float height = open * 48;
        for (int row = 0; row < 24 && row * 2 < height; row++) {
            float bottom = row * 2;
            float top = Math.min(bottom + 2, height);
            float low = u + ripple(time, bottom);
            float high = u + ripple(time, top);
            float v0 = .90f + v - bottom / 60;
            float v1 = .90f + v - top / 60;
            point(pose.last(), veil, -16, bottom, 0, .13f + low, v0, glow, overlay);
            point(pose.last(), veil, 16, bottom, 0, .87f + low, v0, glow, overlay);
            point(pose.last(), veil, 16, top, 0, .87f + high, v1, glow, overlay);
            point(pose.last(), veil, -16, top, 0, .13f + high, v1, glow, overlay);
        }
        pose.popPose();
    }

    private static float ripple(float time, float height) {
        return .007f * Mth.sin(time * .047f + height * .27f) + .004f * Mth.sin(time * .08f - height * .55f);
    }

    private static void trim(WorkshopRenderer.Parts frame, float time, float open) {
        var lit = frame.warm(13 + Mth.sin(time * .072f));
        for (int side = -1; side <= 1; side += 2) {
            int post = 24 * side;
            // Split each heavy post into a carved heartwood rib and two strips of pale sapwood.
            int heart = post - side * 2;
            frame.box(BARK, heart - 4, 1, 8, heart + 4, 38, 9);
            frame.box(WOOD, heart - 3, 6, 9, heart + 3, 33, 9.8f);
            frame.box(MOSS, heart - 2, 9, 9.8f, heart + 2, 30, 10.2f);
            frame.box(REED, heart - .55f, 11, 10.2f, heart + .55f, 28, 10.5f);
            for (int end = 0; end < 2; end++) {
                int y = end == 0 ? 1 : 33;
                frame.box(CARVING, heart - 5, y, 8.85f, heart + 5, y + 5, 10.4f);
                frame.box(COPPER, heart - 2, y + 1, 10.4f, heart + 2, y + 4, 11);
            }
            int rib = side * 16;
            frame.box(BARK, rib - 1.4f, 1, .15f, rib + 1.4f, 38, 8.45f);
            frame.box(REED, rib - .65f, 1, 8.45f, rib + .65f, 38, 8.8f);
            if (open > 0) lit.box(GOLD, rib - .45f, 1, 8.8f, rib + .45f, 1 + open * 37, 9.1f);
            for (int step = 0; step < 4; step++) {
                float y = 38 + step * 2.5f;
                float span = (1 + step * 2) * open;
                float center = rib - side * (span - 1);
                frame.box(WOOD, center - 2.2f, y, .2f, center + 2.2f, y + 2.5f, 10.6f);
                frame.box(REED, center - .8f, y + .5f, 10.6f, center + .8f, y + 2, 11);
            }
            frame.box(CARVING, post - 5, 48, 8.5f, post + 5, 60, 9.6f);
            frame.box(BARK, post - 2.5f, 49, 9.6f, post + 2.5f, 59, 10);
            frame.box(GOLD, post - 1, 51, 10, post + 1, 57, 10.4f);
        }
        frame.box(BARK, -15.5f, 48, 8, 15.5f, 51, 9.5f);
        frame.box(REED, -15.5f, 51, 8, 15.5f, 52, 9.7f);
        frame.box(BARK, -14, -16, 8.02f, 14, -12, 9.5f);
        frame.box(WOOD, -15, -12, 8.02f, 0, -4, 9);
        frame.box(WOOD, 0, -12, 8.02f, 15, -4, 9);
        frame.box(BARK, -14.5f, -4, 8.02f, 14.5f, 0, 10);
        frame.box(GOLD, -14, -8.5f, 9, 14, -7.5f, 9.4f);
        frame.box(BARK, -6, -10, 8.95f, 6, -6, 10);
        frame.box(BARK, -4, -12, 8.95f, 4, -10, 10);
        frame.box(BARK, -4, -6, 8.95f, 4, -4, 10);
        frame.box(COPPER, -3, -11, 10, 3, -5, 10.5f);
        lit.box(SEED, -1.75f, -10, 10.5f, 1.75f, -6, 11);
    }

    private static void crown(PoseStack pose, VertexConsumer out, int light, int overlay, float time, float open) {
        pose.pushPose();
        pose.translate(0, 54, 10);
        pose.mulPose(Axis.ZP.rotationDegrees(45));
        var bezel = new WorkshopRenderer.Parts(pose.last(), out, light, overlay);
        bezel.box(BARK, -7, -7, -2, 7, 7, 1);
        bezel.box(REED, -5.7f, -5.7f, 1, 5.7f, 5.7f, 1.7f);
        bezel.box(MOSS, -4.7f, -4.7f, 1.7f, 4.7f, 4.7f, 2);
        pose.popPose();
        // Two carved leaves hinge apart to reveal the floating seed.
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * 2, 48, 12.2f);
            pose.mulPose(Axis.ZP.rotationDegrees(-side * (8 + 42 * open)));
            var leaf = new WorkshopRenderer.Parts(pose.last(), out, light, overlay);
            leaf.box(COPPER, -1.5f, 0, -.45f, 1.5f, 10, 1.2f);
            leaf.box(GOLD, -.75f, 9, .65f, .75f, 14, 2);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0, 54 + .45f * Mth.sin(time * .081f), 12.6f);
        pose.scale(.4f + .6f * open, .7f + .65f * open, 1);
        pose.mulPose(Axis.ZP.rotationDegrees(45));
        var seed = new WorkshopRenderer.Parts(pose.last(), out, LightTexture.FULL_BRIGHT, overlay);
        seed.box(SEED, -2, -2, 0, 2, 2, 1);
        seed.box(LIGHT, -1, -1, 1, 1, 1, 1.6f);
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
