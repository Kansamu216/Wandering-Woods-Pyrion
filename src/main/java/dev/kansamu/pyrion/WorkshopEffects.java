package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.fx.FxClip;
import dev.kansamu.fx.minecraft.FxCanvas;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import static dev.kansamu.pyrion.PyrionEffects.*;

final class WorkshopEffects {
    private static final ResourceLocation FLAME = Pyrion.id("block/fx/flame");
    private static final ResourceLocation HEART = Pyrion.id("block/fx/heart");
    private static final ResourceLocation VAPOR = Pyrion.id("workshop/retort");
    private static final ResourceLocation FUSE = Pyrion.id("workshop/infusion");
    private static final ResourceLocation CONTACT = Pyrion.id("workshop/contact");

    private static double range(BlockEntity machine) {
        if (WorkshopRenderer.previewTime(machine) >= 0) return 0;
        return distance(SableBridge.worldPoint(machine.getLevel(), machine.getBlockPos().getCenter()));
    }

    static void hearth(BlockEntity machine, float phase, float partial, boolean processing,
                       PoseStack pose, MultiBufferSource buffers) {
        double range = range(machine);
        float visibility = SailFlow.visibility(range);
        if (visibility <= 0) return;
        float yaw = 180 - machine.getBlockState().getValue(KilnBlock.FACING).toYRot();
        var canvas = new FxCanvas(pose, buffers, WORKSHOP, yaw, range);
        boolean blast = machine instanceof SteelFurnace;
        int preview = WorkshopRenderer.previewTime(machine);
        long ticks = preview >= 0 ? preview : machine.getLevel().getGameTime();
        float clock = ((ticks + machine.getBlockPos().asLong()) & 1023) + partial;
        float cycle = clock * Mth.TWO_PI / 1024;
        float pressure = blast ? WorkshopMotion.injection(phase, true) : 0;
        float heat = .8f + .1f * Mth.sin(cycle * 57) + .1f * Mth.sin(cycle * 83);
        double floor = blast ? 8.1 : 6.33;
        double front = blast ? .86 : 2.84;
        pose.pushPose();
        pose.translate(blast ? 23.5 : 17, floor, front);
        // The hearth faces local north. Keep the tongues behind the grate as the camera moves.
        pose.mulPose(Axis.YP.rotationDegrees(180));
        for (int i = 0; i < 4; i++) {
            float x = (i - 1.5f) * (blast ? 4 : 3);
            float flame = .65f + .22f * Mth.sin(51 * cycle + i * 2.3f) + .13f * Mth.cos(97 * cycle + i);
            float h = blast ? 1.4f + .51f * flame : 2.45f + 3.85f * flame;
            canvas.face(FLAME, x, 0, 0, blast ? 2.85f : 3.85f, h, 0xff7527, visibility * .96f);
            if (canvas.stride() <= 2) {
                canvas.face(HEART, x, 0, .026, blast ? 2.7f : 3.4f, h * .7f,
                        0xffe78a, visibility * (heat + pressure * .14f));
            }
        }
        pose.popPose();
        canvas.light(GLOW, blast ? 23.5 : 17, floor + 1, front - .24, blast ? 9 : 14,
                0xff7629, visibility * (.19f + .24f * heat));
        if (!processing) return;
        pose.pushPose();
        if (blast) {
            pose.translate(24, 18.83, 14);
            LIBRARY.play(FUSE, canvas, phase, visibility * pressure);
        } else {
            pose.translate(22, 35, 10);
            LIBRARY.play(VAPOR, canvas, phase, visibility);
            pose.popPose();
            pose.pushPose();
            // Follow the visible leading edge and the draining tail of the retort lip.
            float head = FxClip.ease((phase - .32f) / .06f);
            float tail = FxClip.ease((phase - .84f) / .06f);
            float flow = (head - tail) * visibility;
            if (flow > 0) {
                float u = (phase - .32f) / .58f;
                float sweep = FxClip.ease((u * 3) % 1);
                double x = 32 + 8 * Mth.lerp(sweep, tail, head);
                canvas.light(GLOW, x, 28.8, 12.7, 4.8f, 0xff6030, flow * .66f);
                canvas.light(STAR, x, 28.9, 12.7, 1.3f, 0xffedaf, flow * Mth.sin(Mth.PI * sweep));
            }
        }
        pose.popPose();
    }

    static void contact(AssemblyTable table, AssemblyMotion.Pose motion, PoseStack pose, MultiBufferSource buffers) {
        float heat = motion.pressure();
        if (heat < .01f) return;
        double range = range(table);
        heat *= SailFlow.visibility(range);
        if (heat < .01f) return;
        float yaw = 180 - table.getBlockState().getValue(KilnBlock.FACING).toYRot();
        var canvas = new FxCanvas(pose, buffers, WORKSHOP, yaw, range);
        var pass = motion.pass();
        var tip = motion.tip();
        float y = tip.y() - AssemblyMotion.BED - motion.lift();
        canvas.light(GLOW, tip.x(), y, tip.z(), 4.4f, 0xff843d, .78f * heat);
        canvas.light(STAR, tip.x(), y, tip.z(), 2, 0xfff6d9, heat);
        if (pass.tracing() && canvas.stride() < 4) {
            float pitch = motion.wrist() * Mth.DEG_TO_RAD;
            canvas.ribbon(INK, t -> {
                var point = pass.point((float)t, motion.roll());
                return new Vec3(point.x(), point.y() + .14 * Mth.cos(pitch), point.z() - .14 * Mth.sin(pitch));
            }, Math.max(0, motion.travel() - .35f), motion.travel(), .84f, 0xffb243, heat);
        }
        float life = (motion.phase() - pass.start()) / .0625f;
        if (life <= 0 || life >= 1) return;
        var origin = pass.point(0, motion.roll());
        pose.pushPose();
        pose.translate(origin.x(), origin.y(), origin.z());
        LIBRARY.play(CONTACT, canvas, life, heat);
        pose.popPose();
    }
}
