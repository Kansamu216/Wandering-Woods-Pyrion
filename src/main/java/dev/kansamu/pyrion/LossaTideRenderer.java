package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import dev.kansamu.fx.minecraft.FxCanvas;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.function.DoubleFunction;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Reuse the sentinel's shell, gilt and luminous inlay swatches for the submerged architecture. */
final class LossaTideRenderer {
    private static final int SEA_GLASS = 0x66ffdb;
    static int color(int index) {
        return switch (index) {
            case 0 -> 0xffc34c;
            case 1 -> 0xff719c;
            default -> 0x55efff;
        };
    }

    private final RenderType surface;
    private final ModelPart shaft, socket, jewel, dart;

    LossaTideRenderer(ResourceLocation skin) {
        surface = RenderType.entityCutout(skin);
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("shaft", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-6, 0, -6, 12, 14, 12)
                .texOffs(0, 0).addBox(-7, 14, -7, 14, 2, 14)
                .texOffs(64, 0).addBox(-1, 0, -6.5f, 2, 14, 1)
                .texOffs(64, 0).addBox(-1, 0, 5.5f, 2, 14, 1), PartPose.ZERO);
        var socketShape = CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -11, -7, 14, 5, 14)
                .texOffs(64, 0).addBox(-8, -8, -8, 16, 2, 16)
                .texOffs(0, 64).addBox(-6, -6, -6, 12, 2, 12);
        for (int x : new int[]{-7, 5}) {
            for (int z : new int[]{-7, 5}) {
                socketShape.texOffs(0, 32).addBox(x, -6, z, 2, 8, 2)
                        .texOffs(64, 0).addBox(x, 2, z, 2, 3, 2);
            }
        }
        root.addOrReplaceChild("socket", socketShape, PartPose.ZERO);
        root.addOrReplaceChild("jewel", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-3, -3, -3, 6, 6, 6)
                .texOffs(64, 0).addBox(-3.5f, -.5f, -3.5f, 7, 1, 7), PartPose.ZERO);
        root.addOrReplaceChild("dart", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-2, -2, -6, 4, 4, 11)
                .texOffs(64, 0).addBox(-2.5f, -2.5f, -4, 5, 5, 2)
                .texOffs(64, 64).addBox(-1, -1, 5, 2, 2, 4)
                .texOffs(0, 32).addBox(-5, -.5f, -8, 10, 1, 5)
                .texOffs(0, 32).addBox(-.5f, -5, -8, 1, 10, 5), PartPose.ZERO);
        var parts = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        shaft = parts.getChild("shaft");
        socket = parts.getChild("socket");
        jewel = parts.getChild("jewel");
        dart = parts.getChild("dart");
    }

    void render(LossaGuardian boss, LossaTide tide, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var move = boss.move();
        if (move == Move.SWEEP || move == Move.CLEAVE) {
            bladeWake(boss, partial, pose, buffers);
            return;
        }
        if (move != Move.TIDECALL && move != Move.FLOOD && move != Move.BROKEN) return;
        float age = boss.elapsed(partial);
        var origin = boss.getPosition(partial);
        var center = boss.center.getCenter().subtract(origin);
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        var fx = new FxCanvas(pose, buffers, PyrionEffects.COMBAT, 0, PyrionEffects.distance(boss.center.getCenter()));
        if (move == Move.TIDECALL) {
            int firing = tide.firingPort((int)age);
            float flight = LossaTide.shotAge(age);
            float rise = Curve.ease(age, 0, LossaTide.RISE);
            for (int i = 0; i < tide.cores.length; i++) {
                if (!tide.intact(i)) continue;
                var top = tide.risingStone(i, rise).subtract(boss.center.getCenter());
                var mouth = tide.port(i).subtract(boss.center.getCenter());
                boolean aiming = firing == i && flight < 0;
                float charge = aiming ? Curve.ease(flight, -LossaTide.RELEASE, 0) : 0;
                float beat = .5f + .5f * Mth.sin(age * (age > 280 ? .6f : .18f));
                float base = boss.bottom() - boss.center.getY() - 3;
                pillar(top, base, pose, buffers, light);
                int tint = color(i);
                lamp(top, age, beat, charge, tint, fx, pose, buffers);
                pose.pushPose();
                pose.translate(mouth.x, mouth.y, mouth.z);
                // Recess the socket into the spiral wall, diagonal gate or south colonnade.
                pose.mulPose(Axis.YP.rotationDegrees(-90 - 45 * i));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(1.8f, 2.6f, 1.8f);
                var vertices = buffers.getBuffer(surface);
                socket.render(pose, vertices, light, OverlayTexture.NO_OVERLAY);
                pose.translate(0, -1 - 11 / 16d, 0);
                shaft.render(pose, vertices, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
                lamp(mouth, age, beat, charge, tint, fx, pose, buffers);
                if (rise > .2f) {
                    float pulse = aiming ? (flight + LossaTide.RELEASE) / LossaTide.RELEASE : (age + i * 13) % 48 / 48;
                    link(fx, top, mouth, pulse, tint, aiming, rise);
                }
            }
            if (firing >= 0 && flight >= 0 && boss.boltDirection().lengthSqr() > .5) {
                var at = tide.bolt(firing, flight).subtract(boss.center.getCenter());
                projectile(at, boss.boltDirection(), flight, color(firing), fx, pose, buffers);
            }
        } else if (age < 20) {
            float progress = age / 20;
            float radius = move == Move.FLOOD ? 26 * Curve.ease(age, 0, 20) : 5 * (1 - progress);
            for (int i = 0; i < 48; i++) {
                float angle = Mth.TWO_PI * i / 48;
                fx.light(PyrionEffects.GLOW, radius * Mth.cos(angle), 1.8 + Mth.sin(angle * 3 + age * .2f),
                        radius * Mth.sin(angle), move == Move.FLOOD ? 4 : 1.2f, SEA_GLASS, .9f * (1 - progress));
            }
        }
        pose.popPose();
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

    private static void link(FxCanvas fx, Vec3 core, Vec3 port, float pulse, int tint, boolean aiming, float rise) {
        DoubleFunction<Vec3> arc = t -> core.lerp(port, t).add(0, 2 * Math.sin(t * Math.PI), 0);
        fx.ribbon(PyrionEffects.INK, arc, 0, 1, aiming ? .54f : .32f, tint, rise * (aiming ? .86f : .48f));
        fx.ribbon(PyrionEffects.INK, arc, Math.max(0, pulse - .25), pulse, aiming ? .8f : .45f, tint, rise);
        var head = arc.apply(pulse);
        fx.light(PyrionEffects.STAR, head.x, head.y, head.z, aiming ? 1.3f : .58f, tint, rise);
    }

    private void pillar(Vec3 at, float base, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.scale(2, 2, 2);
        var vertices = buffers.getBuffer(surface);
        socket.render(pose, vertices, light, OverlayTexture.NO_OVERLAY);
        pose.translate(0, -11 / 16d, 0);
        for (double y = at.y - 1.375; y > base; y -= 2) {
            pose.translate(0, -1, 0);
            pose.mulPose(Axis.YP.rotationDegrees(90));
            shaft.render(pose, vertices, light, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
    }

    private void lamp(Vec3 at, float age, float beat, float charge, int tint,
                      FxCanvas fx, PoseStack pose, MultiBufferSource buffers) {
        float size = 2.85f + .23f * beat + charge;
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotation(age * .055f));
        pose.mulPose(Axis.ZP.rotationDegrees(45));
        pose.scale(size, size, size);
        jewel.render(pose, buffers.getBuffer(surface), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xff000000 | tint);
        pose.popPose();
        fx.light(PyrionEffects.GLOW, at.x, at.y, at.z, size * 1.4f, tint, .67f + charge * .33f);
        if (charge > 0) {
            for (int n = 0; n < 5; n++) {
                float angle = age * .16f + n * Mth.TWO_PI / 5;
                double r = 2.3 - charge * 1.7;
                fx.light(PyrionEffects.STAR, at.x + r * Mth.cos(angle), at.y + .7 * Mth.sin(angle * 2),
                        at.z + r * Mth.sin(angle), .65f, tint, .94f);
            }
        }
    }

    private void projectile(Vec3 at, Vec3 direction, float flight, int tint, FxCanvas fx, PoseStack pose, MultiBufferSource buffers) {
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotation((float)Math.atan2(direction.x, direction.z)));
        pose.mulPose(Axis.XP.rotation((float)-Math.atan2(direction.y, direction.horizontalDistance())));
        pose.mulPose(Axis.ZP.rotation(flight * .22f));
        pose.scale(1.65f, 1.65f, 1.65f);
        dart.render(pose, buffers.getBuffer(surface), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xff000000 | tint);
        pose.popPose();
        for (int i = 0; i < 7; i++) {
            var wake = at.subtract(direction.scale(i * .47));
            fx.light(PyrionEffects.GLOW, wake.x, wake.y, wake.z, 1.9f - i * .18f, tint, .92f - i * .1f);
        }
    }
}
