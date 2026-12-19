package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import dev.kansamu.fx.FxBudget;
import dev.kansamu.fx.minecraft.FxCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Suspended foam carried across the whole flooded chamber. Local +Z follows the server current. */
final class LossaCurrentRenderer {
    private static final ResourceLocation BUBBLE = Pyrion.id("block/fx/ripple");
    private static final ResourceLocation SILT = Pyrion.id("block/fx/coal");
    private static final int STREAMS = 128;
    private static final int STEPS = 6;
    private final FxBudget suspended = new FxBudget(128);

    void render(LossaGuardian boss, LossaTide tide, PoseStack pose, MultiBufferSource buffers,
                RenderType water, float partial, float time, float release) {
        float pressure = Curve.ease(time, LossaTide.BRACE - LossaTide.SURGE, 0) * (1 - release);
        if (pressure <= 0) return;
        var center = boss.center.getCenter();
        var flow = tide.flow();
        var right = new Vec3(flow.z, 0, -flow.x).normalize();
        var up = flow.cross(right);
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(center);
        var eye = new Vec3(camera.dot(right), camera.dot(up), camera.dot(flow));
        var origin = center.subtract(boss.getPosition(partial));
        float pitch = (float) Math.atan2(flow.y, flow.horizontalDistance());
        float gate = (float) tide.gate().subtract(center).dot(flow);
        var basin = new Basin(boss.radius(), (float) (boss.bottom() - center.y),
                (float) (boss.top() + 1 - center.y), Mth.sin(pitch), Mth.cos(pitch), eye);
        int stride = PyrionEffects.COMBAT.stride();
        float clock = boss.tickCount + partial;
        pose.pushPose();
        pose.translate(origin.x, origin.y, origin.z);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(flow.x, flow.z)));
        pose.mulPose(Axis.XP.rotation(-pitch));
        var vertices = buffers.getBuffer(water);
        // Keep sheets of moving water at all particle settings. No particles or entities are spawned.
        int count = stride == 1 ? STREAMS : STREAMS / 2;
        for (int i = 0; i < count; i++) {
            stream(vertices, pose.last(), basin, i, clock, gate, pressure, time);
        }
        pose.popPose();

        suspended.reset(stride);
        var fx = new FxCanvas(pose, buffers, suspended, 0, camera.lengthSqr());
        for (int i = 0; i < STREAMS; i += fx.stride()) {
            float phase = Mth.frac(clock * (.006f + .0006f * (i % 7)) + .7548777f * i);
            float z = (phase - .5f) * basin.span();
            float radius = 3.6f + (basin.radius - 4) * Mth.frac(i * .41421356f);
            float angle = i * 2.4f + .13f * Mth.sin(i + z * .29f);
            float x = radius * Mth.cos(angle);
            float y = radius * Mth.sin(angle) + .32f * Mth.sin(i + clock * .14f);
            float alpha = pressure * basin.fade(x, y, z);
            if (alpha <= .01f) continue;
            var point = right.scale(x).add(up.scale(y)).add(flow.scale(z));
            boolean silt = i % 3 == 1;
            fx.draw(silt ? SILT : BUBBLE, false, point.x, point.y, point.z, .13f + (i % 5) * .055f,
                    clock * .12f + i, silt ? 0xc9bd9f : 0xd3faff, alpha * .85f);
        }
        pose.popPose();
    }

    // Inner strands peel away from the open sluice. Outer layers are already in the water,
    // so swimmers at the margins can see which way the current runs even looking away from the gate.
    private static void stream(VertexConsumer out, PoseStack.Pose pose, Basin basin, int index,
                               float clock, float gate, float pressure, float time) {
        float seed = index * 2.399963f;
        boolean jet = index < 16;
        float radius = jet ? 4.4f + index * .29f : 5 + (basin.radius - 4) * Mth.frac(index * .7548777f);
        float length = 8 + 9 * Mth.frac(index * .41421356f);
        float span = basin.span() + length;
        float speed = jet ? .68f : .3f + .22f * Mth.frac(index * .31662f);
        float head = span * Mth.frac((clock * speed / span) + index * .56984f) - basin.span() * .5f;
        float width = .3f + .55f * Mth.frac(index * .618034f);
        float previousX = 0, previousY = 0, previousZ = 0, previousDx = 0, previousDy = 0;
        int previousColor = 0;
        for (int i = 0; i <= STEPS; i++) {
            float t = (float) i / STEPS;
            float z = head - (1 - t) * length;
            float turn = z * .39f - clock * .09f + seed;
            float r = radius + .58f * Mth.sin(turn);
            if (jet) r = Mth.lerp(Curve.ease(z, gate, -2), 1.4f, r);
            float angle = seed + .095f * Mth.sin(turn * .63f) + .05f * Mth.cos(z * .27f + seed);
            float x = Mth.cos(angle) * r;
            float y = Mth.sin(angle) * r;
            float fade = pressure * basin.fade(x, y, z);
            if (jet) fade *= Curve.ease(z, gate, gate + 2);
            float crest = (time - z / .72f) / LossaTide.SURGE_INTERVAL;
            float ripple = 1 - Curve.ease(Math.abs(crest - Math.round(crest)), 0, .18f);
            float taper = Curve.hold(t, 0, .68f, .83f, 1);
            float opacity = fade * taper * (.43f + .23f * ripple + (jet ? .12f : 0));
            int rgb = i == STEPS - 1 ? 0xc6f6ff : 0x68d4ed;
            int color = Math.round(255 * opacity) << 24 | rgb;
            // Turn the soft edge towards the eye without rotating the stream itself.
            float vx = (float) basin.eye.x - x;
            float vy = (float) basin.eye.y - y;
            float size = width * (.18f + .82f * taper) / Mth.sqrt(vx * vx + vy * vy + .01f);
            float dx = -vy * size;
            float dy = vx * size;
            if (i > 0 && ((color | previousColor) >>> 24) > 2) {
                edge(out, pose, previousX - previousDx, previousY - previousDy, previousZ, 0, previousColor);
                edge(out, pose, previousX + previousDx, previousY + previousDy, previousZ, 1, previousColor);
                edge(out, pose, x + dx, y + dy, z, 1, color);
                edge(out, pose, x - dx, y - dy, z, 0, color);
            }
            previousX = x;
            previousY = y;
            previousZ = z;
            previousDx = dx;
            previousDy = dy;
            previousColor = color;
        }
    }

    private static void edge(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float v, int color) {
        out.addVertex(pose.pose(), x, y, z).setColor(color).setUv(.5f, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private record Basin(float radius, float bottom, float top, float sin, float cos, Vec3 eye) {
        float span() {
            return 2 * (radius * cos + Math.max(-bottom, top) * Math.abs(sin));
        }

        float fade(float x, float y, float z) {
            float height = y * cos + z * sin;
            float across = z * cos - y * sin;
            float wall = radius - Mth.sqrt(x * x + across * across);
            float clearance = Math.min(wall, Math.min(height - bottom, top - height));
            return Curve.ease(clearance, 0, 3) * Curve.ease((float) eye.distanceToSqr(x, y, z), 2, 18);
        }
    }
}
