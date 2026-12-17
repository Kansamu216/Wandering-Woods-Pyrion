package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.FxClip;
import dev.kansamu.fx.minecraft.FxCanvas;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import static dev.kansamu.pyrion.PyrionEffects.*;

final class ForestEffects {
    private static final ResourceLocation SHELL = Pyrion.id("forest/shell");
    private static final ResourceLocation SAP = Pyrion.id("forest/sap");
    private static final ResourceLocation SEED = Pyrion.id("forest/seed");

    private static float visibility(Mob animal, float partial) {
        if (animal.isInvisible() || !animal.isAlive()) return 0;
        return FxClip.ease((float) (324 - distance(animal.getPosition(partial))) / 224);
    }

    static void forage(WoodlandFauna animal, float partial, float facing, float look, float bob,
                       PoseStack pose, MultiBufferSource buffers) {
        float change = animal.shellPhase(partial);
        if (!animal.probing() && change <= 0) return;
        float strength = visibility(animal, partial);
        if (strength <= 0) return;
        var canvas = new FxCanvas(pose, buffers, FOREST, 180 - facing, 0);
        pose.pushPose();
        if (change > 0) {
            pose.translate(0, .31 + bob, .07);
            LIBRARY.play(SHELL, canvas, change, strength);
        } else {
            // Follow the probing mouthparts, including the head's independent yaw.
            float t = ((animal.tickCount + animal.getId() * 13) % 32 + partial) / 32f;
            pose.translate(.132 * Mth.sin(look), .155 + bob * .74, -.14 - .132 * Mth.cos(look));
            LIBRARY.play(SAP, canvas, t, strength);
        }
        pose.popPose();
    }

    static void glide(CanopyGlider animal, float partial, float yaw, PoseStack pose, MultiBufferSource buffers) {
        if (!animal.spread()) return;
        float strength = visibility(animal, partial);
        if (strength <= 0) return;
        var canvas = new FxCanvas(pose, buffers, FOREST, 180 - yaw, 0);
        float time = animal.tickCount + partial;
        if (animal.carrying()) {
            pose.pushPose();
            pose.translate(0, -.13, -.39);
            LIBRARY.play(SEED, canvas, (time % 27) / 27, strength);
            pose.popPose();
        }
        if (canvas.stride() >= 4) return;
        float speed = (float) Math.hypot(animal.getX() - animal.xo, animal.getZ() - animal.zo);
        float wind = strength * FxClip.ease(speed / .18f);
        if (wind < .05f) return;
        double lift = .045 - .03 * Mth.cos(time * .45f);
        for (int side : new int[]{-1, 1}) {
            canvas.ribbon(INK, u -> new Vec3(side * (.49 + .056 * (1 - u)),
                    lift + .11 * (1 - u) + .023 * Math.sin(time * .37 + u * 5),
                    .15 + .66 * (1 - u)), 0, 1, .024f, 0xfff2c6, wind * .47f);
        }
    }
}
