package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.FxBatch;
import dev.kansamu.fx.FxFields;
import dev.kansamu.fx.FxPoint;
import dev.kansamu.fx.minecraft.FxCanvas;
import dev.kansamu.fx.minecraft.FxFieldShader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Coordinates relative to the body center. Keep critical strokes in the emissive surface pass. */
final class LossaCounterPixels {
    static final Vec3 UP = new Vec3(0, 1, 0);
    private static final ResourceLocation SHEET = Pyrion.id("textures/" + PyrionEffects.INK.getPath() + ".png");
    private final FxBatch batch = new FxBatch(512);
    private FxFields fields;
    private Vec3 eye;

    void begin(Vec3 origin) {
        eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(origin);
        fields = FxFieldShader.available() && RenderPolicy.useFieldShader()
                ? new FxFields(PyrionEffects.FIELDS, 1, FxFields.Style.PIXEL) : null;
    }

    void stroke(Vec3 start, Vec3 end, double width, int rgb, double opacity) {
        if (opacity <= 0) return;
        var side = end.subtract(start).cross(eye.subtract(start)).normalize().scale(width * .5);
        int argb = (int)(255 * Math.min(1, opacity)) << 24 | rgb;
        vertex(start.subtract(side), argb);
        vertex(start.add(side), argb);
        vertex(end.add(side), argb);
        vertex(end.subtract(side), argb);
    }

    private void vertex(Vec3 point, int argb) {
        batch.surface((float)point.x, (float)point.y, (float)point.z, .5f, .5f, argb);
    }

    void splinter(Vec3 at, double yaw, double size, int rgb, double power) {
        if (fields != null) fields.shard(new FxPoint(at.x, at.y, at.z), size, size * 2, yaw, rgb, power);
    }

    void submit(PoseStack pose, MultiBufferSource buffers, double height) {
        pose.pushPose();
        pose.translate(0, height, 0);
        FxCanvas.submit(batch, SHEET, SHEET, pose, buffers, eye, .04, .49);
        if (fields != null && !fields.empty()) FxFieldShader.submit(fields, pose, buffers);
        pose.popPose();
    }
}
