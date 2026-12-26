package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import dev.kansamu.fx.FxBudget;
import dev.kansamu.fx.minecraft.FxCanvas;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

import static dev.kansamu.pyrion.BossHud.impact;

/** Water peels off the shield along the outside of the playable lee. */
final class LossaTideRenderer {
    private static final int SEA_GLASS = 0x66ffdb;
    private static final int SPINDRIFT = 0xd6f9ff;
    private static final ResourceLocation BUBBLE = Pyrion.id("block/fx/ripple");
    private static final ResourceLocation GRIT = Pyrion.id("block/fx/coal");
    // Dense samples at impact, longer facets downstream. Distances are relative to the shield face.
    private static final float[] SLICES = {-16, -10, -6, -3, -1.3f, -.5f, -.23f, 0, .35f, .85f, 1.55f, 2.5f, 3.6f,
            4.8f, 6.1f, 7.6f, (float) LossaTide.LENGTH};
    private final RenderType water;
    private final LossaCurrentRenderer current = new LossaCurrentRenderer();
    private final LossaCounterPixels pixels = new LossaCounterPixels();
    // Iris can draw the entity again in a shadow pass. Keep the two damaging jets and core
    // readable in every pass, even when debris has spent the shared particle allowance.
    private final FxBudget signals = new FxBudget(128);

    LossaTideRenderer(ResourceLocation skin) {
        // Both sides are visible when the camera crosses the current. The filament fades at its V edges.
        water = RenderType.entityTranslucentEmissive(skin.withPath("textures/" + PyrionEffects.INK.getPath() + ".png"), false);
    }

    static void shake(ViewportEvent.ComputeCameraAngles event, LossaGuardian boss, float scale) {
        float age = boss.elapsed((float) event.getPartialTick());
        switch (boss.move()) {
            case TIDECALL -> {
                impact(event, age - LossaTide.BRACE, 6, .36f * scale);
                float elapsed = age - LossaTide.SURGE;
                float strength = elapsed < LossaTide.SURGE_INTERVAL ? .88f : .38f;
                impact(event, elapsed % LossaTide.SURGE_INTERVAL, 10, strength * scale);
            }
            case RUPTURE -> {
                impact(event, age - LossaTide.FRACTURE, 15, 1.42f * scale);
                impact(event, age - LossaTide.FRACTURE - 11, 10, .46f * scale);
            }
            case FLOOD -> impact(event, age, 14, 1.24f * scale);
            case BROKEN -> impact(event, age, 7, .53f * scale);
            default -> { }
        }
    }

    void render(LossaGuardian boss, LossaTide tide, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        LossaSluiceRenderer.render(boss, tide, partial, pose, buffers, light);
        var move = boss.move();
        if (move == Move.TIDECALL || move == Move.BROKEN || move == Move.RIPOSTE) {
            shieldSignals(boss, tide, partial, pose, buffers);
        }
        if (move == Move.SWEEP || move == Move.CLEAVE || move == Move.UPPERCUT) {
            bladeWake(boss, partial, pose, buffers);
            return;
        }
        if (move == Move.PURSUIT && boss.breached()) {
            undertow(boss, partial, pose, buffers);
            return;
        }
        if (move != Move.TIDECALL && move != Move.FLOOD && move != Move.BROKEN) return;
        float age = boss.elapsed(partial);
        boolean casting = move == Move.TIDECALL;
        if (!casting && age >= 22) return;
        var flow = tide.flow();
        if (flow.lengthSqr() < .5) return;
        var shield = tide.shield(partial);
        var relative = shield.subtract(boss.getPosition(partial));
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(shield);
        var distance = eye.lengthSqr();
        var right = new Vec3(flow.z, 0, -flow.x).normalize();
        var up = flow.cross(right);
        float time = age - LossaTide.SURGE;
        float release = casting ? 0 : Curve.ease(age, 0, 16);
        current.render(boss, tide, pose, buffers, water, partial, casting ? time : age, release);
        pose.pushPose();
        pose.translate(relative.x, relative.y, relative.z);
        float front = casting ? time * .72f : (float) LossaTide.LENGTH;
        if (front > SLICES[0] && release < 1) {
            // The wave phase survives an early interrupt. Only its extent follows the cast clock.
            var localEye = new Vec3(eye.dot(right), eye.dot(up), eye.dot(flow));
            curtains(pose, buffers, flow, boss.tickCount + partial, front, release, localEye);
        }

        if (casting) {
            signals.reset(PyrionEffects.COMBAT.stride());
            var markers = new FxCanvas(pose, buffers, signals, 0, distance);
            if (age >= LossaTide.OPEN - 8) {
                var core = tide.coreCenter(partial).subtract(shield);
                float open = Curve.ease(age, LossaTide.OPEN - 8, LossaTide.OPEN);
                float flash = tide.flash(partial);
                float pulse = .48f + .11f * Mth.sin(time * .29f);
                markers.light(PyrionEffects.GLOW, core.x, core.y, core.z, 1.65f + flash, SEA_GLASS, open * (pulse + flash));
                if (flash > 0) markers.light(PyrionEffects.STAR, core.x, core.y, core.z, 1.45f, 0xffedb5, flash);
            }
            if (boss.breached()) leaks(markers, tide, shield, partial, age);
        }
        var fx = new FxCanvas(pose, buffers, PyrionEffects.COMBAT, 0, distance);
        if (casting) {
            if (age >= LossaTide.BRACE) drift(fx, flow, right, up, time, front);
        } else {
            scatter(fx, flow, right, up, age, move == Move.FLOOD);
        }
        pose.popPose();
    }

    private void shieldSignals(LossaGuardian boss, LossaTide tide, float partial, PoseStack pose, MultiBufferSource buffers) {
        float age = boss.elapsed(partial);
        pixels.begin(tide.origin(partial));
        if (boss.move() == Move.RIPOSTE) {
            // Teeth close on the back plate, then ride the leading edge of the turning shield.
            float yaw = Mth.rotLerp(partial, boss.yRotO, boss.getYRot());
            var forward = Vec3.directionFromRotation(0, yaw);
            var across = forward.cross(LossaCounterPixels.UP);
            float close = Curve.ease(age, 0, 9);
            for (int side = -1; side <= 1; side += 2) {
                for (int tooth = -1; tooth <= 1; tooth++) {
                    var root = forward.scale(age < 7 ? -1 : 1.5).add(0, .46 * tooth, 0)
                            .add(across.scale(side * (1.75 - .72 * close)));
                    var tip = root.add(across.scale(-side * .43));
                    double alpha = 1 - Curve.ease(age, 11, 17);
                    pixels.stroke(root.add(0, .23, 0), tip, .12, 0xff932c, alpha);
                    pixels.stroke(root.add(0, -.23, 0), tip, .12, 0xffe6a0, alpha);
                }
            }
        } else {
            var flow = tide.flow();
            var right = new Vec3(flow.z, 0, -flow.x).normalize();
            var up = flow.cross(right);
            var core = tide.coreCenter(partial).subtract(tide.origin(partial));
            boolean broken = boss.move() == Move.BROKEN;
            float split = broken ? Curve.ease(age, 0, 13) : 0;
            float open = broken ? 1 - split : Curve.ease(age, LossaTide.OPEN - 6, LossaTide.OPEN);
            for (int side = -1; side <= 1; side += 2) {
                if (!broken) {
                    // Still, paired waterlines appear before the moving foam reaches the rim.
                    for (int i = 0; i < 6; i++) {
                        double z = 1.5 + i * 1.45;
                        var rim = flow.scale(z - 1.35).add(right.scale(side * LossaTide.radius(z)));
                        float rise = Curve.ease(age, LossaTide.BRACE + i * 2, LossaTide.BRACE + i * 2 + 5);
                        pixels.stroke(rim, rim.add(flow.scale(.42)), .1, SEA_GLASS, rise);
                        pixels.stroke(rim, rim.add(up.scale(.24)), .095, SPINDRIFT, rise);
                        pixels.splinter(rim, side * age * .04, .055, SEA_GLASS, .64 * rise);
                    }
                }
                var edge = core.add(right.scale(side * (.57 + split))).add(flow.scale(.26 + split));
                pixels.stroke(edge.subtract(up.scale(.4)), edge.add(up.scale(.4)), .1, SEA_GLASS, open);
                for (int end = -1; end <= 1; end += 2) {
                    var corner = edge.add(up.scale(end * (.4 + split)));
                    pixels.stroke(corner, corner.add(right.scale(-side * .28)), .1, SPINDRIFT, open);
                    pixels.splinter(corner, side * split * 4, .085, SPINDRIFT, open);
                }
            }
        }
        pixels.submit(pose, buffers, boss.getBbHeight() * .5);
    }

    // A pair of curved, two-sided sheets with the gaps above and below the shield left open.
    private void curtains(PoseStack pose, MultiBufferSource buffers, Vec3 flow,
                          float time, float front, float release, Vec3 eye) {
        // The silhouette of the playable wake is arena geometry, visible even at minimal particles.
        boolean detailed = eye.lengthSqr() < 24 * 24 && PyrionEffects.COMBAT.stride() == 1;
        int columns = detailed ? 4 : 2;
        int rows = 0;
        while (rows < SLICES.length - 1 && SLICES[rows] < front + 1) rows++;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(flow.x, flow.z)));
        pose.mulPose(Axis.XP.rotation((float) -Math.atan2(flow.y, flow.horizontalDistance())));
        var vertices = buffers.getBuffer(water);
        for (int side = -1; side <= 1; side += 2) {
            // The whitecaps sit just outside the translucent sheets. Write them first so
            // their depth survives the emissive pass when viewed from outside the stream.
            for (int band = -1; band <= 1; band++) {
                if (band == 0 && !detailed) continue;
                for (int i = 1; i <= rows; i++) {
                    float z = SLICES[i - 1];
                    float end = SLICES[i];
                    crestPoint(vertices, pose.last(), side, band, z, -1, time, front, release, eye);
                    crestPoint(vertices, pose.last(), side, band, z, 1, time, front, release, eye);
                    crestPoint(vertices, pose.last(), side, band, end, 1, time, front, release, eye);
                    crestPoint(vertices, pose.last(), side, band, end, -1, time, front, release, eye);
                }
            }
            for (int column = 0; column < columns; column++) {
                float a = (float) column / columns;
                float b = (float) (column + 1) / columns;
                for (int i = 1; i <= rows; i++) {
                    float z = SLICES[i - 1];
                    float end = SLICES[i];
                    sheetPoint(vertices, pose.last(), side, z, a, time, front, release, eye);
                    sheetPoint(vertices, pose.last(), side, z, b, time, front, release, eye);
                    sheetPoint(vertices, pose.last(), side, end, b, time, front, release, eye);
                    sheetPoint(vertices, pose.last(), side, end, a, time, front, release, eye);
                }
            }
        }
        pose.popPose();
    }

    private static double wakeRadius(float z) {
        if (z >= 0) return LossaTide.radius(z);
        return Mth.lerp(Curve.ease(z, -.9f, 0), .58, LossaTide.radius(0)) + 1.3 * Curve.ease(-z, 1, 16);
    }

    // Offset the foam along the arc of the shield. Each crest narrows to a thread between
    // successive waves, with the brightest foam rolling away from the point of impact.
    private static void crestPoint(VertexConsumer out, PoseStack.Pose pose, int side, int band,
                                   float z, int edge, float time, float front, float release, Vec3 eye) {
        float phase = z * 1.24f - time * (.45f + band * .039f) + side * 1.3f + band * 2.7f;
        float roll = .5f + .5f * Mth.sin(phase);
        float impact = 1 - Curve.ease(Math.abs(z), 0, 1.55f);
        float plume = roll * roll + .55f * impact;
        float radius = (float) wakeRadius(z) + .14f + .09f * plume + release * 1.85f;
        float spread = .69f + .33f * Curve.ease(z, -.5f, 2);
        float angle = band * spread + .16f * Mth.sin(phase * .69f + side)
                + edge * (.032f + .14f * plume) / radius + release * side * .38f;
        float x = side * Mth.cos(angle);
        float y = Mth.sin(angle);
        float fade = Curve.hold(z, SLICES[0], -4, 6.1f, (float) LossaTide.LENGTH)
                * Curve.ease(front - z, -1, 1) * (1 - release);
        float opacity = Math.min(1, .37f + .65f * plume) * fade * cameraFade(eye, radius * x, radius * y, z + 2 * release);
        int color = Math.round(255 * opacity) << 24 | (edge == side ? 0x46cee7 : SPINDRIFT);
        out.addVertex(pose.pose(), radius * x, radius * y, z + 2 * release).setColor(color)
                .setUv(.5f, edge < 0 ? .28f : .72f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, x, y, 0);
    }

    private static float cameraFade(Vec3 eye, float x, float y, float z) {
        return Curve.ease((float) eye.distanceToSqr(x, y, z), 1.4f, 6.25f);
    }

    private static void sheetPoint(VertexConsumer out, PoseStack.Pose pose, int side,
                                   float z, float v, float time, float front, float release, Vec3 eye) {
        float crest = 1 - Curve.ease(Math.abs(z + .1f), 0, 1.15f);
        float ripple = Mth.sin(z * 1.6f - time * .46f + v * 8 + side);
        float angle = (v - .5f) * 2.7f + .12f * ripple + release * side * .38f;
        float x = side * Mth.cos(angle);
        float y = Mth.sin(angle);
        float radius = (float) wakeRadius(z) + (.07f + .06f * ripple) * (1 - crest)
                + release * (1.7f + ripple * .45f);
        float ends = Curve.hold(z, SLICES[0], -2, 5, (float) LossaTide.LENGTH) * Curve.ease(front - z, -1, 1);
        float shine = Mth.sin(2.1f * z - time * .72f - v * 5);
        float alpha = (.29f + .33f * crest + .11f * ripple + .08f * shine) * ends * (1 - release);
        alpha *= cameraFade(eye, radius * x, radius * y, z + 2 * release);
        int color = Math.round(255 * alpha) << 24 | (crest > .5f ? SPINDRIFT : 0x36b5df);
        out.addVertex(pose.pose(), radius * x, radius * y, z + 2 * release).setColor(color)
                .setUv(.5f, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, x, y, 0);
    }

    private static void drift(FxCanvas fx, Vec3 flow, Vec3 right, Vec3 up, float time, float front) {
        float force = Curve.ease(time, -10, 4);
        // The first flecks of grit pull towards the shield before the main surge arrives.
        float travel = time < 0 ? time * .13f : time * .46f;
        float span = (float) LossaTide.LENGTH - SLICES[0];
        for (int i = 0; i < 20; i += fx.stride()) {
            float phase = Mth.frac((travel * (.86f + .045f * (i % 7)) + i * 6.73f) / span);
            float z = span * phase + SLICES[0];
            float alpha = Curve.hold(phase, 0, .13f, .84f, 1) * Curve.ease(Math.max(0, front) - z, 0, 2);
            if (alpha <= 0) continue;
            float angle = i * 2.39996f + .19f * Mth.sin(z * .94f + i);
            double r = wakeRadius(z) + .15 + (i % 5) * .61;
            Vec3 p = flow.scale(z).add(right.scale(r * Mth.cos(angle))).add(up.scale(r * Mth.sin(angle)));
            if (i % 3 == 0) {
                fx.draw(GRIT, false, p.x, p.y, p.z, .17f + .06f * (i % 4), time * .17f + i,
                        0xbaada0, .66f * alpha);
            } else {
                fx.light(BUBBLE, p.x, p.y, p.z, .08f + .035f * (i % 4), SPINDRIFT, alpha * (.42f + force * .4f));
            }
        }
        if (force <= 0) return;
        for (int i = 0; i < 28; i += fx.stride()) {
            float phase = Mth.frac(time * .076f + i * .582f);
            float z = 3.6f * phase * phase - .26f;
            float angle = 2.39996f * i + .34f * phase;
            double r = wakeRadius(z) + .19 * phase;
            Vec3 p = flow.scale(z).add(right.scale(r * Mth.cos(angle))).add(up.scale(r * Mth.sin(angle)));
            float alpha = Curve.hold(phase, 0, .16f, .4f, 1) * force;
            fx.light(PyrionEffects.GLOW, p.x, p.y, p.z, .48f - .15f * phase, SPINDRIFT, .6f * alpha);
            fx.light(BUBBLE, p.x, p.y + .08 * phase, p.z, .22f - .12f * phase, SPINDRIFT, alpha);
        }
    }

    private static void leaks(FxCanvas fx, LossaTide tide, Vec3 shield, float partial, float age) {
        float power = LossaTide.leakPower(age);
        if (power <= 0) return;
        for (int side = -1; side <= 1; side += 2) {
            var from = tide.leak(partial, side).subtract(shield);
            var axis = tide.leakAxis(side);
            fx.light(PyrionEffects.GLOW, from.x, from.y, from.z, .92f, SPINDRIFT, power);
            fx.ribbon(PyrionEffects.INK, t -> from.add(axis.scale(5.6 * (1 - t))), 0, 1, .7f, SPINDRIFT, power);
            if (fx.stride() < 4) {
                var across = axis.cross(new Vec3(0, 1, 0)).normalize();
                var up = axis.cross(across);
                fx.ribbon(PyrionEffects.INK, t -> {
                    double turn = t * 16 - age * .92;
                    return from.add(axis.scale(5.6 * t)).add(across.scale(.12 * Math.cos(turn)))
                            .add(up.scale(.12 * Math.sin(turn)));
                }, 0, 1, .43f, 0x9de7ff, power * .86f);
            }
            for (int i = 0; i < 9; i += fx.stride()) {
                float t = Mth.frac(age * .134f + i * .115f);
                var p = from.add(axis.scale(t * 5.6));
                fx.light(BUBBLE, p.x, p.y + .085 * Mth.sin(23 * t + side), p.z,
                        .12f + .16f * t, SPINDRIFT, power * (1 - t * t));
            }
        }
    }

    private static void scatter(FxCanvas fx, Vec3 flow, Vec3 right, Vec3 up, float age, boolean flood) {
        float t = age / 22;
        float spread = 1 - (1 - t) * (1 - t);
        for (int i = 0; i < 54; i += fx.stride()) {
            float angle = 2.39996f * i;
            double r = 1.1 + spread * (flood ? 13 + i % 6 : 1.5 + .48 * (i % 7));
            double z = spread * (flood ? 3 - i % 7 : 2 + i % 4);
            var p = flow.scale(z).add(right.scale(r * Mth.cos(angle))).add(up.scale(r * Mth.sin(angle)));
            float size = flood ? 1.4f + 2 * t : .64f;
            fx.light(PyrionEffects.GLOW, p.x, p.y, p.z, size, SPINDRIFT, .82f * (1 - t));
            fx.light(BUBBLE, p.x, p.y + .86 * t, p.z, size * .34f, SPINDRIFT, 1 - t);
        }
    }

    private static void undertow(LossaGuardian boss, float partial, PoseStack pose, MultiBufferSource buffers) {
        float age = boss.elapsed(partial);
        float intensity = Curve.hold(age, 0, LossaGuardCombat.CHASE, LossaGuardCombat.CATCH - 3, Move.PURSUIT.ticks);
        float yaw = Mth.rotLerp(partial, boss.yRotO, boss.getYRot());
        Vec3 axis = Vec3.directionFromRotation(boss.guardPitch(), yaw);
        Vec3 right = Vec3.directionFromRotation(0, yaw - 90);
        Vec3 up = axis.cross(right);
        var fx = new FxCanvas(pose, buffers, PyrionEffects.COMBAT, 0, PyrionEffects.distance(boss.position()));
        float tip = Math.min(3.5f, LossaGuardCombat.tip(Move.PURSUIT, age, boss.reach()));
        for (int side = -1; side <= 1; side += 2) {
            float offset = age * .4f + side * Mth.HALF_PI;
            fx.ribbon(PyrionEffects.INK, t -> {
                double r = 3.6 - 3.28 * t;
                double angle = offset + 6.4 * t;
                return axis.scale(Mth.lerp(t, -3, tip)).add(right.scale(r * Math.cos(angle)))
                        .add(up.scale(r * Math.sin(angle))).add(0, boss.getBbHeight() * .5, 0);
            }, 0, 1, .72f, 0x97edff, .78f * intensity);
        }
    }

    private static void bladeWake(LossaGuardian boss, float partial, PoseStack pose, MultiBufferSource buffers) {
        float age = boss.elapsed(partial);
        float start = Math.max(LossaGuardCombat.CUT_START, age - 4);
        float end = Math.min(LossaGuardCombat.CUT_END, age);
        if (end <= start) return;
        var fx = new FxCanvas(pose, buffers, PyrionEffects.COMBAT, 0, PyrionEffects.distance(boss.position()));
        float yaw = Mth.rotLerp(partial, boss.yRotO, boss.getYRot());
        float fade = 1 - Curve.ease(age, LossaGuardCombat.CUT_END, LossaGuardCombat.CUT_END + 4);
        var move = boss.move();
        fx.ribbon(PyrionEffects.INK, t -> LossaGuardCombat.cutTip(move, yaw, (float)t)
                .add(0, boss.getBbHeight() / 2, 0), start, end, .84f, SEA_GLASS, .86f * fade);
        fx.ribbon(PyrionEffects.INK, t -> LossaGuardCombat.cutTip(move, yaw, (float)t)
                .scale(.9).add(0, boss.getBbHeight() / 2, 0), start, end, .22f, 0xe2ffff, fade);
    }
}
