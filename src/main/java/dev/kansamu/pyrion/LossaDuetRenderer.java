package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.FxBatch;
import dev.kansamu.fx.minecraft.FxFieldShader;
import dev.kansamu.fx.FxFields;
import dev.kansamu.fx.minecraft.FxSurface;
import dev.kansamu.fx.minecraft.FxRadiance;
import dev.kansamu.fx.minecraft.FxCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class LossaDuetRenderer {
    private static final ResourceLocation MOTION = Pyrion.id("battle/duet");
    private static final ResourceLocation LIGHT = Pyrion.id("textures/fx/radiance.png");
    private static final ResourceLocation WAKE = Pyrion.id("block/fx/marlin_wake");
    private static final ResourceLocation SURF = Pyrion.id("textures/block/fx/marlin_spirit_surf.png");
    private static final ThreadLocal<FxBatch> BATCH = ThreadLocal.withInitial(() -> new FxBatch(4096));
    // RenderLab can compare both paths on one warmed camera without rebuilding the world.
    static boolean compact = true;
    static java.util.function.BiConsumer<FxBatch, Boolean> probe;

    static void render(LossaGuardian boss, float partial, PoseStack stack,
                       MultiBufferSource buffers, LossaStroke spirit) {
        if (spirit == null) return;
        boolean shadow = RenderPolicy.shadowPass();
        if (shadow && (compact || RenderPolicy.current().quality() != dev.kansamu.fx.Quality.ULTRA)) return;

        float age = boss.elapsed(partial);
        var here = boss.getPosition(partial);
        float facing = Mth.rotLerp(partial, boss.yRotO, boss.getYRot());
        float tilt = Mth.lerp(partial,boss.xRotO,boss.getXRot());
        float bank = ((LossaMarlin)boss.behavior).bank(partial);
        var palm = spirit.palm(facing,tilt,bank).add(0,boss.getBbHeight()*.5,0);
        var free = spirit.freePalm(facing,tilt,bank);
        var move = boss.move();
        var fish = (LossaMarlin)boss.behavior;
        int tint = boss.duoSlot() == 0 ? 0xffdf86 : 0x63faff;
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(here);
        var offset = new Vec3(0,boss.getBbHeight()*.5,0);
        var localEye = eye.subtract(offset);
        int stride = Math.min(3, PyrionEffects.RADIANCE.stride() * (eye.lengthSqr() > 576 ? 2 : 1));
        var batch = BATCH.get();
        var motion = PyrionEffects.LIBRARY.motion(MOTION);
        var light = FxRadiance.perspective(batch, PyrionEffects.RADIANCE, stride, localEye).gain(motion.gain());
        var style = RenderConfig.SPEC.isLoaded() ? RenderConfig.TIDE_STYLE.get() : FxFields.Style.PIXEL;
        boolean packed = compact && RenderPolicy.current().shaderPack() && style == FxFields.Style.PIXEL;
        var fields = packed || (FxFieldShader.available() && RenderPolicy.useFieldShader())
                ? new FxFields(PyrionEffects.FIELDS, motion.gain(), style) : null;
        var water = new LossaSurf(new FxSurface(batch), light, stride, motion, fields, packed);
        stack.pushPose();
        try {
            stack.translate(0, offset.y, 0);
            water.veils(boss.duoSlot(), spirit, facing);
            if (move == LossaGuardian.Move.REFLOW)
                water.reflow(boss,here.add(offset),palm.subtract(offset),free,age);
            else water.draw(move, boss.duoSlot(), age, here.add(offset), palm.subtract(offset), free, boss::bladePoint,
                    boss.ward() > 0, boss.marked() == boss.duoSlot(), boss.tickCount + partial);
            if (packed) LossaWaterAtlas.emit(fields,batch);
            if (probe != null) probe.accept(batch,shadow);
            FxCanvas.submit(batch, packed ? LossaWaterAtlas.TEXTURE : SURF, LIGHT, stack, buffers, localEye, 1.4, 6.25);
            if (fields != null && !packed) FxFieldShader.submit(fields, stack, buffers);
        } finally {
            batch.clear();
            stack.popPose();
        }
        if (fish.trailReady() && move != LossaGuardian.Move.REFLOW && !LossaDance.paired(move)) {
            var fx = new FxCanvas(stack, buffers, PyrionEffects.COMBAT, 0, eye.lengthSqr());
            fx.ribbon(WAKE, t -> fish.wake((1 - t) * 6 + 1 - partial)
                            .subtract(here).lerp(palm, t * t * t),
                    0, 1, .065f + .09f * fish.cruise(partial), tint, .46f);
        }
    }

}
