package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.FxBudget;
import dev.kansamu.fx.FxClip;
import dev.kansamu.fx.minecraft.FxCanvas;
import dev.kansamu.fx.minecraft.FxLibrary;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static dev.kansamu.pyrion.ResearchPlan.Motion;
import static dev.kansamu.pyrion.ResearchTableRenderer.Scene;

/** Client bindings. All phases and specimen offsets come from the existing object animations. */
final class PyrionEffects {
    static final FxLibrary LIBRARY = new FxLibrary(Pyrion.ID);
    private static final FxBudget DESK = new FxBudget(640);
    static final FxBudget FIELDS = new FxBudget(1536);
    static final FxBudget RADIANCE = new FxBudget(4096);
    static final FxBudget COMBAT = new FxBudget(512);
    private static final FxBudget ARENA = new FxBudget(384);
    static final FxBudget WORKSHOP = new FxBudget(768);
    static final FxBudget FOREST = new FxBudget(256);
    static final ResourceLocation GLOW = Pyrion.id("block/fx/bloom");
    static final ResourceLocation STAR = Pyrion.id("block/fx/star");
    static final ResourceLocation INK = Pyrion.id("block/fx/filament");
    private static final ResourceLocation TREE = Pyrion.id("research/grove");
    private static final ResourceLocation MOTH = Pyrion.id("research/moth");
    private static final ResourceLocation FLOWER = Pyrion.id("research/pollen");
    private static final ResourceLocation SEAL = Pyrion.id("research/seal");
    private static final ResourceLocation INKWELL = Pyrion.id("research/inkwell");
    private static final ResourceLocation IMPRINT = Pyrion.id("research/imprint");
    private static final ResourceLocation HOOF = Pyrion.id("battle/hoof");
    private static final ResourceLocation CROWN = Pyrion.id("battle/crown");
    private static final ResourceLocation VENT = Pyrion.id("battle/vent");
    static final ResourceLocation HAMMER = Pyrion.id("workshop/hammer");
    static final ResourceLocation DROP = Pyrion.id("workshop/drop");

    static void workshop(ResourceLocation id, float time, PoseStack pose, MultiBufferSource buffers,
                         float yaw, float visibility) {
        LIBRARY.play(id, new FxCanvas(pose, buffers, WORKSHOP, yaw, 0), time, visibility);
    }

    static void beginFrame() {
        int stride = switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 2;
            case MINIMAL -> 4;
        };
        DESK.reset(stride);
        COMBAT.reset(stride);
        stride = Math.max(stride, RenderPolicy.current().quality().stride);
        RADIANCE.reset(stride);
        FIELDS.reset(stride);
        WORKSHOP.reset(stride);
        FOREST.reset(stride);
    }

    static double distance(Vec3 world) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(world);
    }

    private static FxCanvas desk(Scene scene, float yaw) {
        return new FxCanvas(scene.pose(), scene.buffers(), DESK, yaw, distance(scene.piece().position()));
    }

    private static float yaw(Scene scene) {
        return 180 - scene.piece().facing.toYRot();
    }

    static void nib(Scene scene, float travel, float stroke) {
        if (travel < .05f) return;
        var canvas = desk(scene, yaw(scene));
        canvas.light(GLOW, 0, .17, 0, 2.5f, 0xff9c34, travel * .83f);
        canvas.light(STAR, 0, .17, 0, 1.1f, 0xfff7c7, travel);
        if (stroke > 0 && canvas.stride() <= 2) {
            double width = Math.min(1.55, stroke);
            canvas.ribbon(INK, u -> new Vec3(width * (u - 1), .045, .05 * Math.sin(u * Math.PI)),
                    0, 1, .34f, 0xffc25d, travel * .86f);
        }
    }

    static void bloom(Scene scene, float t) {
        LIBRARY.play(FLOWER, desk(scene, yaw(scene)), t, 1);
    }

    static void inscription(Scene scene, boolean grove, float time) {
        var pose = scene.pose();
        pose.pushPose();
        pose.translate(5.48, 2.49, -5.74);
        var canvas = desk(scene, yaw(scene));
        LIBRARY.play(INKWELL, canvas, time, 1);
        pose.popPose();
        pose.pushPose();
        pose.translate(-3.4, 1.48, 1);
        LIBRARY.play(grove ? TREE : MOTH, canvas, time, 1);
        LIBRARY.play(IMPRINT, canvas, time, 1);
        float unfurl = (time - .27f) / .60f;
        if (unfurl > 0 && unfurl < 1 && canvas.stride() < 4) {
            // Let one thread follow the growth, then leave the silhouette clear before the page closes.
            int color = grove ? 0xe8f590 : 0xffb178;
            stroke(canvas, unfurl, u -> {
                double angle = (grove ? 1 : -1) * (u * 2.55 * Math.PI + .37);
                double radius = 2.7 + 2.8 * Math.sin(Math.PI * u);
                return new Vec3(radius * Math.cos(angle), .45 + (grove ? 11.6 : 10.2) * u,
                        radius * Math.sin(angle));
            }, color);
        }
        pose.translate(8.47, .14, 2.9);
        LIBRARY.play(SEAL, canvas, time, 1);
        pose.popPose();
    }

    // Work in sixteenths before the individual item rotations, even across a seam in the tabletop.
    static void transfer(Scene scene) {
        float wave = scene.phase(Motion.WAVE);
        float tree = scene.phase(Motion.TREE);
        float time = Math.max(tree, scene.phase(Motion.VEIN));
        var piece = scene.piece();
        float trace = scene.phase(Motion.TRACE);
        float infuse = scene.phase(Motion.INFUSE);
        if (trace > 0 || infuse > 0) {
            crucible(scene, Math.max(trace, infuse), infuse > 0);
            return;
        }
        if (wave > 0) {
            var start = piece.from.scale(16).add(0, 5, 0);
            var center = new Vec3(0, 2.65, 0);
            var end = piece.to.scale(16).add(0, 4.5, 0);
            stroke(desk(scene, 0), wave, u -> u < .5 ? arc(start, center, u * 2, 2)
                    : arc(center, end, 2 * u - 1, 2), 0xff9b55);
        } else if (time > 0 && time < .34f && piece.from.lengthSqr() > 0) {
            var start = piece.from.scale(16).add(0, tree > 0 ? 6.3 : 4.7, 0);
            var page = new Vec3(-3.4, 1.78, 1).scale(.82).yRot(yaw(scene) * Mth.DEG_TO_RAD);
            double height = Math.clamp(start.distanceTo(page) * .38, 5.5, 12);
            stroke(desk(scene, 0), time / .34f, u -> arc(start, page, u, height),
                    tree > 0 ? 0xcde96d : 0xff8558);
        }
    }

    private static void crucible(Scene scene, float t, boolean infusing) {
        var piece = scene.piece();
        var canvas = desk(scene, 0);
        var source = piece.from.scale(16).add(0, 1.25, 0);
        var bowl = new Vec3(0, 3.8, 0);
        var destination = infusing ? piece.to.scale(16).add(0, .78, 0) : source;
        if (t < .39f) {
            stroke(canvas, t / .39f, u -> arc(source, bowl, u, 3.8), piece.tint);
        }
        if (t > .6f) {
            stroke(canvas, (t - .6f) / .4f, u -> arc(bowl, destination, u, infusing ? 5 : 2.4), piece.tint);
        }
        float strength = FxClip.envelope(t);
        canvas.light(GLOW, 0, 3.85, 0, 5, piece.tint, .84f * strength);
        // A dry sample draws a single orbit. During transfer a second thread winds up out of the bowl.
        int turns = infusing && canvas.stride() == 1 ? 2 : 1;
        for (int i = 0; i < turns; i++) {
            double angle = t * Math.PI * 4 + i * Math.PI;
            DoubleFunction<Vec3> thread = u -> {
                double phase = angle + u * Math.PI * 1.6;
                double radius = (2.4 - u * 1.6) * strength;
                return bowl.add(radius * Math.cos(phase), u * strength * (infusing ? 4.5 : 2), radius * Math.sin(phase));
            };
            canvas.ribbon(INK, thread, 0, 1, .41f, piece.tint, strength);
            var tip = thread.apply(1);
            canvas.light(STAR, tip.x, tip.y, tip.z, 1.5f, 0xfff6dc, strength);
        }
    }

    private static Vec3 arc(Vec3 a, Vec3 b, double t, double height) {
        double turn = Math.sin(2 * Math.PI * t) * Math.sin(Math.PI * t);
        return a.lerp(b, t).add(2.6 * turn, height * Math.sin(Math.PI * t), -1.6 * turn);
    }

    private static void stroke(FxCanvas canvas, float time, DoubleFunction<Vec3> path, int color) {
        float head = FxClip.ease(time * 1.24f);
        float tail = FxClip.ease((time - .32f) / .68f);
        float strength = FxClip.envelope(time);
        var p = path.apply(head);
        canvas.ribbon(INK, path, tail, head, .56f, 0xffefac, strength);
        if (canvas.stride() == 1) canvas.ribbon(INK, path, tail, head, 1.95f, color, strength * .44f);
        canvas.light(GLOW, p.x, p.y, p.z, 4.2f, color, strength * .8f);
        canvas.light(STAR, p.x, p.y, p.z, 1.75f, 0xfff6d0, strength);
    }

    // Each arena may be rendered in more than one shader pass. Keep the encounter cues in every pass.
    static FxCanvas arena(PoseStack pose, MultiBufferSource buffers, Vec3 origin) {
        ARENA.reset(COMBAT.stride());
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        return new FxCanvas(pose, buffers, ARENA, 0, camera.getPosition().distanceToSqr(origin));
    }

    static void stag(StagMove move, float age, Vec3 world, PoseStack pose, MultiBufferSource buffers) {
        if (move.stomp()) {
            var timing=move.stompWindow(age);
            combat(HOOF, timing.offset(age) / timing.span(), world, pose, buffers);
        } else if (move == StagMove.EVOLVE || move == StagMove.RENEW) {
            combat(CROWN, age / move.duration(), world, pose, buffers);
        }
    }

    static void golem(WardenMove move, float age, Vec3 world, PoseStack pose, MultiBufferSource buffers) {
        if (move.transforming() || move == WardenMove.EXPOSED) {
            combat(VENT, (age - (move.transforming() ? 8 : 0)) / 21, world, pose, buffers);
        }
    }

    private static void combat(ResourceLocation id, float time, Vec3 world, PoseStack pose, MultiBufferSource buffers) {
        if (time <= 0 || time >= 1) return;
        double distanceSq = distance(world);
        float visibility = FxClip.ease((float) (4096 - distanceSq) / 2304);
        if (visibility > 0) LIBRARY.play(id, new FxCanvas(pose, buffers, COMBAT, 0, distanceSq), time, visibility);
    }
}
