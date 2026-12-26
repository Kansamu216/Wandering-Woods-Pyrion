package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kansamu.pyrion.LossaGuardian.Kind;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class LossaGuardianRenderer extends EntityRenderer<LossaGuardian> {
    private record Variant(ModelPart body, ResourceLocation skin, RenderType glow) {
        static Variant bake(Kind kind, String id, int slot) {
            return bake(kind, id, slot, false);
        }

        static Variant bake(Kind kind, String id, int slot, boolean spirit) {
            var mesh = new MeshDefinition();
            var root = mesh.getRoot();
            switch (kind) {
                case MARLIN -> {
                    if (spirit) LossaSpiritModel.build(root, slot);
                    else LossaMarlinModel.build(root, slot);
                }
                case GUARD -> LossaGuardModel.build(root);
                case EEL -> LossaEelModel.build(root);
            }
            return new Variant(LayerDefinition.create(mesh, 128, 128).bakeRoot(),
                    Pyrion.id("textures/entity/" + id + ".png"),
                    RenderType.eyes(Pyrion.id("textures/entity/" + id + "_glow.png")));
        }
    }

    private final Variant base;
    private final Variant[] twins, spirits;
    private final ModelPart[] joints;
    private final LossaTideRenderer tide;
    private final LossaEelSignals eelSignals;
    private final float scale;
    private final WeakHashMap<LossaGuardian, Orientation> orientation = new WeakHashMap<>();

    LossaGuardianRenderer(EntityRendererProvider.Context context, Kind kind) {
        super(context);
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(LossaTrials.type(kind)).getPath();
        base = Variant.bake(kind, id, -1);
        twins = kind == Kind.MARLIN ? new Variant[]{
                Variant.bake(kind, id + "_surge", 0),
                Variant.bake(kind, id + "_depth", 1)
        } : new Variant[0];
        spirits = kind == Kind.MARLIN ? new Variant[]{
                Variant.bake(kind, "tide_spirit_surge", 0, true), Variant.bake(kind, "tide_spirit_depth", 1, true)
        } : new Variant[0];
        tide = kind == Kind.GUARD ? new LossaTideRenderer(base.skin) : null;
        eelSignals = kind == Kind.EEL ? new LossaEelSignals() : null;
        scale = switch (kind) {
            case EEL -> 3.4f;
            case MARLIN -> 1.95f;
            case GUARD -> 1.32f;
        };
        joints = kind == Kind.EEL ? new ModelPart[]{
                LossaEelModel.vertebra(false, false), LossaEelModel.vertebra(true, false),
                LossaEelModel.vertebra(false, true)
        } : new ModelPart[0];
    }

    private Variant variant(LossaGuardian guardian) {
        int slot = guardian.duoSlot();
        return slot < 0 ? base : guardian.sharedLife() ? spirits[slot] : twins[slot];
    }

    @Override public ResourceLocation getTextureLocation(LossaGuardian guardian) { return variant(guardian).skin; }

    @Override protected boolean shouldShowName(LossaGuardian guardian) {
        return !guardian.duo() && super.shouldShowName(guardian);
    }

    @Override public void render(LossaGuardian guardian, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int ambient = LightTexture.pack(Math.max(guardian.kind() == Kind.GUARD ? 12 : 8, LightTexture.block(light)), LightTexture.sky(light));
        if (guardian.behavior instanceof LossaEel eel) {
            renderEel(guardian, eel, partial, pose, buffers, ambient);
            super.render(guardian, yaw, partial, pose, buffers, light);
            return;
        }
        var variant = variant(guardian);
        var body = variant.body;
        float time = guardian.tickCount + partial;
        float beat = time * .13f;
        float progress = guardian.progress(partial);
        Move move = guardian.move();
        var spirit = guardian.sharedLife() ? LossaStroke.sample(guardian, partial) : null;
        if (spirit != null) LossaSpiritModel.dance(body, spirit);
        else switch (guardian.kind()) {
            case MARLIN -> LossaMarlinModel.animate(body, guardian, beat, partial);
            case GUARD -> LossaGuardModel.animate(body, guardian, beat, partial);
        }
        pose.pushPose();
        float bob = spirit != null ? spirit.bob() : .08f * Mth.sin(beat * .6f);
        if (move == Move.TIDECALL || move == Move.BROKEN || move == Move.CHARGE || move == Move.SHOCK || move == Move.REBOUND) bob = 0;
        pose.translate(0, guardian.getBbHeight() * .5 + bob, 0);
        float facing = guardian.sharedLife() ? Mth.rotLerp(partial, guardian.yRotO, guardian.getYRot()) : yaw;
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing));
        pose.mulPose(Axis.XP.rotationDegrees((spirit != null ? -.22f : -1) * Mth.lerp(partial, guardian.xRotO, guardian.getXRot())));
        float bank = Mth.clamp(Mth.wrapDegrees(guardian.getYRot() - guardian.yRotO) * 3, -12, 12);
        if (guardian.sharedLife()) bank = ((LossaMarlin)guardian.behavior).bank(partial) * .32f;
        else if (move == Move.RECOVER) bank += 24 * Mth.sin(Mth.PI * progress);
        if (guardian.kind() != Kind.GUARD) pose.mulPose(Axis.ZP.rotationDegrees(bank));
        float size = guardian.sharedLife() ? LossaStroke.SIZE : guardian.duo() ? LossaMarlin.DUO_SIZE : scale;
        pose.scale(-size, -size, size);
        draw(variant, body, pose, buffers, ambient, 1, 1);
        pose.popPose();
        if (guardian.duo() && guardian.isAlive() && guardian.behavior instanceof LossaMarlin)
            LossaDuetRenderer.render(guardian, partial, pose, buffers, spirit);
        if (tide != null && guardian.behavior instanceof LossaGuardCombat guard && guardian.isAlive()) {
            tide.render(guardian, guard.tide, partial, pose, buffers, ambient);
        }
        super.render(guardian, yaw, partial, pose, buffers, light);
    }

    // Fade only the volume clipping the first-person eye. Do not move the pickable joints or attack signals.
    private static float visibility(Vec3 eye, Vec3 a, Vec3 b, double radius) {
        if (eye == null) return 1;
        var axis = b.subtract(a);
        double t = Mth.clamp(eye.subtract(a).dot(axis) / Math.max(axis.lengthSqr(), 1e-6), 0, 1);
        double clearance = eye.distanceTo(a.lerp(b, t)) - radius;
        float u = (float)Mth.clamp((clearance - .38) / 1.53, 0, 1);
        return u*u*(3-2*u);
    }

    private static void draw(Variant variant, ModelPart part, PoseStack pose, MultiBufferSource buffers,
                             int light, float opacity, float glow) {
        if (opacity < .1f) return;
        if (opacity < 1) {
            part.render(pose, buffers.getBuffer(RenderType.entityTranslucent(variant.skin)), light,
                    OverlayTexture.NO_OVERLAY, Math.round(255*opacity) << 24 | 0xffffff);
        } else {
            part.render(pose, buffers.getBuffer(RenderType.entityCutout(variant.skin)), light, OverlayTexture.NO_OVERLAY);
        }
        if (glow > 0) {
            // The eyes pass adds RGB. Alpha alone leaves a bright ghost inside a fading joint.
            int intensity = Math.round(255 * glow * opacity);
            part.render(pose, buffers.getBuffer(variant.glow), LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, Math.round(255 * opacity) << 24 | intensity * 0x010101);
        }
    }

    // Positive Z points toward the tail. A frame contains the actual world-space
    // back and dorsal axes, before the model's two sign changes on X and Y.
    private record Frame(Vec3 back, Vec3 up) {
        static Frame head(float yaw, float pitch, float bank, LossaEelModel.Head head) {
            var q = new Quaternionf().rotationY(Mth.PI - yaw).rotateX(-pitch)
                    .rotateZ(bank + head.roll()).rotateY(-head.yaw()).rotateX(-head.pitch());
            return new Frame(new Vec3(q.transform(new Vector3f(0,0,1))).normalize(),
                    new Vec3(q.transform(new Vector3f(0,1,0))).normalize());
        }

        Quaternionf rotation() {
            return new Quaternionf().lookAlong((float)-back.x, (float)-back.y, (float)-back.z,
                    (float)up.x, (float)up.y, (float)up.z).conjugate();
        }

        Frame along(Vec3 next) {
            // Shortest-arc transport, including bends through 90 degrees. At a hairpin
            // turn about the dorsal axis instead of inventing a world-space pole.
            double divisor = 1 + back.dot(next);
            Vec3 normal = divisor < 1e-4 ? up : up.subtract(back.add(next).scale(up.dot(next) / divisor));
            return new Frame(next, normal.subtract(next.scale(next.dot(normal))).normalize());
        }

        Frame roll(double angle) {
            return new Frame(back, up.scale(Math.cos(angle)).add(back.cross(up).scale(Math.sin(angle))));
        }

        Frame continuous(Frame previous, double dt) {
            if (previous == null || dt < 0 || dt > 3) return this;
            // At vertical aim a tiny course change can reverse the reported yaw.
            // Constrain only twist, preserving the exact attack and collision axes.
            var prior = previous.along(back);
            double delta = Math.atan2(back.dot(prior.up.cross(up)), prior.up.dot(up));
            double limit = dt * .48;
            return Math.abs(delta) <= limit ? this : prior.roll(Math.copySign(limit, delta));
        }
    }

    private static final class Orientation {
        Frame head, neck;
        double time;
    }

    private void renderEel(LossaGuardian boss, LossaEel eel, float partial, PoseStack pose,
                           MultiBufferSource buffers, int ambient) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 eye = camera.isDetached() ? null : camera.getPosition();
        var motion = LossaEelModel.Swim.sample(boss, eel, partial);
        var head = LossaEelModel.animate(base.body, boss, (boss.tickCount + partial) * .13f, partial);
        var history = orientation.computeIfAbsent(boss, ignored -> new Orientation());
        double time = (double)boss.tickCount + partial;
        double dt = time - history.time;
        history.time = time;
        float bank = eel.bank(partial);
        if (boss.move() == Move.RECOVER) bank += 24 * Mth.sin(Mth.PI * boss.progress(partial));
        var frame = Frame.head(Mth.rotLerp(partial, boss.yRotO, boss.getYRot()) * Mth.DEG_TO_RAD,
                Mth.lerp(partial, boss.xRotO, boss.getXRot()) * Mth.DEG_TO_RAD, bank * Mth.DEG_TO_RAD, head)
                .continuous(history.head, dt);
        history.head = frame;
        var origin = boss.getPosition(partial);
        var anchor = origin.add(0, boss.getBbHeight() * .5, 0).subtract(frame.up.scale(head.drop() * scale / 16));
        var face = base.body.getChild("face");
        float gape = face.getChild("jaw").xRot;
        float opacity = 1;
        if (eye != null) {
            var nose = anchor.subtract(frame.back.scale(scale * .88));
            var chin = anchor.subtract(frame.back.scale(scale * .94 * Math.cos(gape)))
                    .subtract(frame.up.scale(scale * (.22 + .89 * Math.sin(gape))));
            opacity = Math.min(visibility(eye, anchor, nose, scale * .46),
                    visibility(eye, anchor, chin, scale * .31));
        }
        pose.pushPose();
        var offset = anchor.subtract(origin);
        pose.translate(offset.x, offset.y, offset.z);
        var rotation = frame.rotation();
        pose.mulPose(rotation);
        pose.scale(-scale, -scale, scale);
        draw(base, face, pose, buffers, ambient, opacity, .46f + .29f * motion.energy());
        if (opacity >= .1f) {
            Vec3 localEye = eye == null || eye.distanceToSqr(anchor) > 81 ? null
                    : new Vec3(rotation.transformInverse(eye.subtract(anchor).toVector3f())).multiply(-1,-1,1);
            for (int side = -1; side <= 1; side += 2) {
                var horn = base.body.getChild("ray" + side);
                var fan = base.body.getChild("ear" + side);
                draw(base, horn, pose, buffers, ambient, opacity * fringe(localEye, horn, false), 0);
                draw(base, fan, pose, buffers, ambient, opacity * fringe(localEye, fan, true), 0);
            }
            if (gape > .04f) mouth(pose.last(), buffers, ambient, opacity, gape);
        }
        pose.popPose();
        renderSpine(boss, eel, partial, pose, buffers, ambient, eye, anchor, history, dt, motion);
        if (boss.isAlive()) eelSignals.render(boss, eel, partial, pose, buffers);
    }

    private static Matrix4f hinge(Matrix4f matrix, ModelPart part) {
        return matrix.translate(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot);
    }

    // The outer pennant can pass the camera several blocks before the face reaches it.
    private float fringe(Vec3 eye, ModelPart part, boolean fan) {
        if (eye == null) return 1;
        var matrix = hinge(new Matrix4f().scaling(scale / 16), part);
        var a = new Vec3(matrix.transformPosition(new Vector3f()));
        var tip = part.getChild(fan ? "tip" : "hook");
        hinge(matrix, tip);
        var b = new Vec3(matrix.transformPosition(new Vector3f()));
        if (fan) hinge(matrix, tip.getChild("pennant"));
        var c = new Vec3(matrix.transformPosition(new Vector3f(0, 0, 8)));
        return Math.min(visibility(eye, a, b, fan ? 1.1 : .35), visibility(eye, b, c, fan ? .74 : .22));
    }

    // Stretch the dark cheek folds between the fixed palate and the moving mandible.
    private void mouth(PoseStack.Pose pose, MultiBufferSource buffers, int light, float opacity, float gape) {
        var out = buffers.getBuffer(opacity < 1 ? RenderType.entityTranslucent(base.skin)
                : RenderType.entityCutoutNoCull(base.skin));
        int ink = Math.round(255 * opacity) << 24 | 0xffafd3;
        for (int side = -1; side <= 1; side += 2) {
            var n = new Vec3(side, 0, 0);
            double x = side * 3.25 / 16;
            double dy = Mth.sin(gape), dz = Mth.cos(gape);
            vertex(pose, out, light, n, new Vec3(x, 1./16, -4./16), 86, 23, ink);
            vertex(pose, out, light, n, new Vec3(x, 1./16, -10./16), 100, 23, ink);
            vertex(pose, out, light, n, new Vec3(x, (2.45 + 10*dy)/16, (-.55 - 10*dz)/16), 100, 37, ink);
            vertex(pose, out, light, n, new Vec3(x, (2.45 + 3*dy)/16, (-.55 - 3*dz)/16), 86, 37, ink);
        }
    }

    private void renderSpine(LossaGuardian boss, LossaEel eel, float partial, PoseStack pose,
                             MultiBufferSource buffers, int ambient, Vec3 eye, Vec3 anchor,
                             Orientation history, double dt, LossaEelModel.Swim motion) {
        var origin = boss.getPosition(partial);
        var previous = anchor;
        var frame = history.head;
        boolean membranes = !RenderPolicy.shadowPass();
        var rays = membranes ? new Ray[eel.links.length] : null;
        for (int i = 0; i < eel.links.length; i++) {
            var center = eel.sample(i, partial);
            var direction = center.subtract(previous);
            float length = (float)direction.length();
            if (length > 6 || length < .001f) {
                history.neck = null;
                return;
            }
            var mid = center.lerp(previous, .5).subtract(origin);
            float width = LossaEel.thickness(i) * 1.13f;
            boolean node = LossaEel.node(i), tail = i == eel.links.length - 1;
            var segment = joints[node ? 1 : tail ? 2 : 0];
            // Overlap the inside joint on tight bends without displacing the electrode.
            var axis = direction.normalize();
            double bend = Math.max(0, 1 - frame.back.dot(axis));
            float span = length + .22f + width * (float)Math.min(.43, Math.sqrt(.5 * bend));
            frame = frame.along(axis);
            if (i == 0) {
                frame = frame.continuous(history.neck, dt);
                history.neck = frame;
            }
            float stroke = motion.stroke(i);
            double roll = (.115 * Mth.sin(stroke) + .06 * Mth.cos(.55f * stroke))
                    * Math.min(1, i * .3) * motion.effort();
            var skin = frame.roll(roll);
            motion.pose(segment, i, tail, 8 * length / span);
            float opacity = visibility(eye, previous, center, width * .61);
            if (membranes) rays[i] = Ray.at(center.subtract(origin), skin, width, motion, i, opacity);
            boolean live = eel.activeNode(i);
            float glow = live && !eel.interrupted() ? .35f + .56f * motion.energy() : 0;
            int light = live ? LightTexture.pack(Math.max(LightTexture.block(ambient),
                    9 + Math.round(4 * motion.energy())), LightTexture.sky(ambient)) : ambient;
            pose.pushPose();
            pose.translate(mid.x, mid.y, mid.z);
            pose.mulPose(skin.rotation());
            pose.scale(-width, -width, span);
            draw(base, segment, pose, buffers, light, opacity, glow);
            pose.popPose();
            previous = center;
        }
        if (membranes) {
            var out = buffers.getBuffer(RenderType.entityTranslucent(base.skin));
            var localEye = eye == null ? null : eye.subtract(origin);
            for (int i = 1; i < rays.length; i++) {
                rays[i-1].web(rays[i], pose.last(), out, ambient, localEye);
            }
        }
    }

    // One shared ray at every joint keeps the translucent membrane sealed under torsion.
    // Tall, swept leading rays fall away to expose the four charged spines.
    private record Ray(Vec3 root, Vec3 rim, Vec3 tip, float opacity) {
        static Ray at(Vec3 center, Frame frame, float width, LossaEelModel.Swim motion, int i, float opacity) {
            float stroke = motion.stroke(i);
            float wave = Mth.sin(stroke - .7f) * motion.effort();
            float fold = motion.fold(i);
            float flare = (1 - .73f * fold) * (1 - .62f * motion.slack());
            float height = LossaEel.node(i) ? .035f : switch (i % 4) {
                case 3 -> .54f;
                case 0 -> .38f;
                default -> .21f;
            };
            if (i > 14) height = .24f + .22f * Mth.sin((i - 14) * Mth.PI / 5);
            var root = center.add(frame.up.scale(width * .32));
            var fan = frame.up.add(frame.back.cross(frame.up).scale(.32 * wave));
            var tip = center.add(frame.up.scale(width * .43))
                    .add(fan.scale(width * height * flare * (1 + .14 * motion.energy())))
                    .add(frame.back.scale(height * (.52 + fold) + .09 * wave));
            return new Ray(root, tip.lerp(root, .105), tip, opacity);
        }

        void web(Ray next, PoseStack.Pose pose, VertexConsumer out, int light, Vec3 eye) {
            float alpha = Math.min(opacity, next.opacity);
            if (eye != null) {
                alpha *= visibility(eye, tip, next.tip, .25);
                alpha *= visibility(eye, root, tip, .15) * visibility(eye, next.root, next.tip, .15);
            }
            if (alpha < .06f) return;
            Vec3 normal = next.root.subtract(root).cross(tip.subtract(root)).normalize();
            if (normal.lengthSqr() < .5) return;
            int web = Math.round(176 * alpha) << 24 | 0xc6dcff;
            int edge = Math.round(215 * alpha) << 24 | 0xb8deec;
            vertex(pose, out, light, normal, root, 3, 61, web);
            vertex(pose, out, light, normal, next.root, 19, 61, web);
            vertex(pose, out, light, normal, next.rim, 19, 43, web);
            vertex(pose, out, light, normal, rim, 3, 43, web);
            vertex(pose, out, light, normal, rim, 86, 53, edge);
            vertex(pose, out, light, normal, next.rim, 102, 53, edge);
            vertex(pose, out, light, normal, next.tip, 102, 51, edge);
            vertex(pose, out, light, normal, tip, 86, 51, edge);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, int light, Vec3 n,
                               Vec3 p, int u, int v, int color) {
        out.addVertex(pose, (float)p.x, (float)p.y, (float)p.z).setColor(color)
                .setUv(u / 128f, v / 128f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float)n.x, (float)n.y, (float)n.z);
    }
}
