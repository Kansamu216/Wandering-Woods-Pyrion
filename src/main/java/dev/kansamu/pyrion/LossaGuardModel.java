package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** A hollow sentinel in a shell cuirass. The hands drive the elbows so the haft never slips. */
final class LossaGuardModel {
    private static final int[] SIDES = {-1, 1};
    private static final float PIXELS_PER_BLOCK = 16 / 1.32f;
    private static final int POINT = 28;

    static void build(PartDefinition root) {
        var chest = root.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-6, -10, -3.5f, 12, 14, 7)
                .texOffs(0, 0).addBox(-7, -10, -4, 14, 8, 8)
                .texOffs(0, 32).addBox(-6, -9, -5, 12, 5, 1)
                .texOffs(64, 0).addBox(-5, -4, -5, 10, 1, 1)
                .texOffs(64, 0).addBox(-5, -11, -4, 10, 1, 8)
                .texOffs(64, 32).addBox(-6.5f, .5f, -4, 13, 3, 8)
                .texOffs(64, 0).addBox(-2, 0, -4.5f, 4, 4, 1), PartPose.ZERO);
        chest.addOrReplaceChild("inlay", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-2, -2, -1, 4, 4, 1)
                .texOffs(0, 0).addBox(-1.5f, -1.5f, -1.5f, 3, 3, 1)
                .texOffs(64, 64).addBox(-.5f, -.5f, -2, 1, 1, 1),
                PartPose.offsetAndRotation(0, -6.5f, -5, 0, 0, Mth.PI / 4));
        var head = chest.addOrReplaceChild("helm", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-4, -8, -4, 8, 8, 8)
                .texOffs(0, 0).addBox(-5, -9, -5, 10, 4, 10)
                .texOffs(0, 0).addBox(-4, -10, -4, 8, 1, 8)
                .texOffs(64, 0).addBox(-5.5f, -6, -5.5f, 11, 1, 11)
                .texOffs(64, 0).addBox(-.75f, -8, -6, 1.5f, 7, 1)
                .texOffs(64, 0).addBox(-1.5f, -11, -4.5f, 3, 2, 9)
                .texOffs(64, 64).addBox(-.5f, -8, -6.5f, 1, 2, 1),
                PartPose.offset(0, -11, -.75f));
        head.addOrReplaceChild("crest", CubeListBuilder.create()
                .texOffs(64, 32).addBox(-1, -4, -3, 2, 4, 8)
                .texOffs(64, 32).addBox(-1, -3, 5, 2, 5, 4)
                .texOffs(64, 32).addBox(-1, -1, 9, 2, 6, 2)
                .texOffs(64, 0).addBox(-1, -4, 5, 2, 1, 2),
                PartPose.offset(0, -10.5f, 0));
        chest.addOrReplaceChild("tabard", CubeListBuilder.create()
                .texOffs(64, 32).addBox(-3, 0, -1, 6, 9, 1)
                .texOffs(64, 0).addBox(-3, 7, -1.15f, 6, 1, 1)
                .texOffs(64, 32).addBox(-2, 9, -1, 4, 2, 1), PartPose.offset(0, 3, -4));

        for (int sign : SIDES) {
            head.addOrReplaceChild("mask" + sign, CubeListBuilder.create()
                    .texOffs(64, 64).addBox(-1.5f, -4.5f, -4.4f, 3, 1, 1)
                    .texOffs(0, 32).addBox(-1.5f, -3, -5, 3, 3, 1)
                    .texOffs(64, 0).addBox(sign * 2 - 1, -5, -4.5f, 2, 6, 4)
                    .texOffs(0, 0).addBox(sign * 2 - 1, -5, -.5f, 2, 6, 5),
                    PartPose.offset(2.5f * sign, 0, 0));
            head.addOrReplaceChild("brow" + sign, CubeListBuilder.create()
                    .texOffs(64, 0).addBox(-.75f, -4, -1, 1.5f, 5, 2)
                    .texOffs(0, 32).addBox(-.5f, -6, -1, 1, 2, 2),
                    PartPose.offsetAndRotation(4.6f * sign, -6, -3, -.65f, 0, .6f * sign));
            head.addOrReplaceChild("fin" + sign, CubeListBuilder.create()
                    .texOffs(64, 0).addBox(-1, -2, -2, 2, 4, 4)
                    .texOffs(0, 0).addBox(sign - 1, -1, -1, 2, 2, 2)
                    .texOffs(0, 32).addBox(-.5f, -3, 2, 1, 5, 3)
                    .texOffs(0, 32).addBox(-.5f, -4, 5, 1, 4, 3)
                    .texOffs(64, 0).addBox(-.5f, -5, 8, 1, 2, 2),
                    PartPose.offsetAndRotation(5.5f * sign, -4, 0, .35f, .24f * sign, 0));
            chest.addOrReplaceChild("plate" + sign, CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4, -2, -4.5f, 8, 4, 9)
                    .texOffs(0, 32).addBox(-3, -3, -4, 6, 1, 8)
                    .texOffs(64, 0).addBox(-4, 2, -4.5f, 8, 1, 9)
                    .texOffs(0, 0).addBox(-3, 3, -4, 6, 2, 8),
                    PartPose.offsetAndRotation(9.5f * sign, -9, 0, 0, 0, .23f * sign));
            root.addOrReplaceChild("upper" + sign, CubeListBuilder.create()
                    .texOffs(0, 64).addBox(-2, 0, -2, 4, 7, 4), PartPose.ZERO);
            root.addOrReplaceChild("lower" + sign, CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-2.5f, 0, -2.5f, 5, 7, 5)
                    .texOffs(64, 0).addBox(-2.75f, 4.5f, -2.75f, 5.5f, 1.5f, 5.5f), PartPose.ZERO);
            var thigh = root.addOrReplaceChild("leg" + sign, CubeListBuilder.create()
                    .texOffs(0, 64).addBox(-2, 0, -2, 4, 9, 4)
                    .texOffs(0, 0).addBox(-3, 0, -3, 6, 5, 6)
                    .texOffs(64, 0).addBox(-3, 5, -3, 6, 1, 6), PartPose.offset(3.6f * sign, 3, 0));
            thigh.addOrReplaceChild("shin", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-2.5f, 0, -2.5f, 5, 9, 5)
                    .texOffs(0, 32).addBox(-2, -1, -3.5f, 4, 4, 2)
                    .texOffs(64, 0).addBox(-2.5f, 7, -3, 5, 1, 6)
                    .texOffs(0, 64).addBox(-2.5f, 9, -5, 5, 2, 8),
                    PartPose.offset(0, 8, 0));
            var cloak = chest.addOrReplaceChild("mantle" + sign, CubeListBuilder.create()
                    .texOffs(64, 32).addBox(-4, 0, 0, 8, 12, 1)
                    .texOffs(64, 0).addBox(3.5f * sign - .5f, 0, -.2f, 1, 12, 1.4f)
                    .texOffs(64, 0).addBox(-3, 1, .5f, 6, 1, 1)
                    .texOffs(64, 0).addBox(-2, 2, .5f, 4, 1, 1)
                    .texOffs(0, 32).addBox(-1, 3, .5f, 2, 2, 1), PartPose.offset(sign * 4, -10, 4));
            cloak.addOrReplaceChild("end", CubeListBuilder.create()
                    .texOffs(64, 32).addBox(-4, 0, 0, 8, 9, 1)
                    .texOffs(64, 0).addBox(3.5f * sign - .5f, 0, -.2f, 1, 7, 1.4f)
                    .texOffs(64, 0).addBox(-4, 7, -.2f, 8, 1, 1.4f)
                    .texOffs(64, 32).addBox(-3, 9, 0, 3, sign == 1 ? 2 : 4, 1)
                    .texOffs(64, 32).addBox(1, 9, 0, 3, sign == 1 ? 5 : 2, 1),
                    PartPose.offset(0, 12, 0));
        }
        weapons(root);
    }

    private static void weapons(PartDefinition root) {
        var shield = root.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-2, -2, -2, 4, 4, 4)
                .texOffs(0, 96).addBox(-8, -8, -4, 16, 16, 2)
                .texOffs(64, 0).addBox(-3, -3, -5, 6, 6, 1)
                .texOffs(0, 0).addBox(-2, -2, -6, 4, 4, 1)
                .texOffs(64, 64).addBox(-1, -1, -6.5f, 2, 2, 1), PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            shield.addOrReplaceChild("rim" + i, CubeListBuilder.create()
                    .texOffs(64, 0).addBox(-6, -10, -4, 12, 2, 2)
                    .texOffs(0, 32).addBox(-4, -11, -4, 8, 1, 2)
                    .texOffs(0, 0).addBox(-2, -10, -4.5f, 4, 2, 1)
                    .texOffs(0, 0).addBox(-1, -8, -5, 2, 5, 1)
                    .texOffs(64, 64).addBox(-.5f, -7, -5.2f, 1, 2, 1)
                    .texOffs(64, 0).addBox(-7, -7, -4.5f, 2, 2, 1)
                    .texOffs(0, 32).addBox(-5, -5, -4.5f, 2, 2, 1),
                    PartPose.rotation(0, 0, i * Mth.HALF_PI));
        }

        root.addOrReplaceChild("gauntlet", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-2, -2, -2, 4, 4, 4)
                .texOffs(64, 0).addBox(-2.25f, -2.25f, .5f, 4.5f, 4.5f, 1), PartPose.ZERO);
        // The local negative Z axis points along the locked thrust.
        var pole = root.addOrReplaceChild("glaive", CubeListBuilder.create()
                .texOffs(64, 96).addBox(-.8f, -.8f, -15, 1.6f, 1.6f, 29)
                .texOffs(64, 0).addBox(-1, -1, 13, 2, 2, 4)
                .texOffs(64, 64).addBox(-1.25f, -1.25f, 14, 2.5f, 2.5f, 1)
                .texOffs(64, 0).addBox(-1, -1, -10, 2, 2, 2)
                .texOffs(64, 0).addBox(-1.5f, -1.5f, -17, 3, 3, 4)
                .texOffs(0, 32).addBox(-1.5f, -.8f, -24, 3, 1.6f, 7)
                .texOffs(64, 64).addBox(-.5f, -1, -25, 1, 2, 7)
                .texOffs(0, 32).addBox(-.75f, -.75f, -POINT, 1.5f, 1.5f, 3), PartPose.ZERO);
        for (int sign : SIDES) {
            pole.addOrReplaceChild("hook" + sign, CubeListBuilder.create()
                    .texOffs(64, 0).addBox(-2, -1, -1, 4, 2, 2)
                    .texOffs(0, 0).addBox(-1, -.8f, -6, 2, 1.6f, 5)
                    .texOffs(0, 32).addBox(-.5f, -.5f, -8, 1, 1, 2)
                    .texOffs(64, 64).addBox(-.5f, -1, -5, 1, 2, 3)
                    .texOffs(64, 0).addBox(-.5f, -.5f, 1, 1, 1, 2),
                    PartPose.offsetAndRotation(sign * 3, 0, -16, 0, -sign * .13f, 0));
        }
    }

    static void animate(ModelPart root, LossaGuardian boss, float beat, float partial) {
        Move move = boss.move();
        float age = boss.elapsed(partial);
        int second = LossaGuardian.RING_TICKS;
        float block = switch (move) {
            case SHELL -> Curve.ease(age, 0, 18);
            case WAVE -> 1 - Curve.ease(age, boss.doubleWave() ? second + 6 : 10, Move.WAVE.ticks);
            default -> 0;
        };
        float bash = switch (move) {
            case SHELL -> Curve.ease(age, 36, 40);
            case WAVE -> 1 - Curve.ease(age, 0, 7)
                    + (boss.doubleWave() ? Curve.hold(age, second - 4, second, second + 1, second + 8) : 0);
            default -> 0;
        };
        float tilt = LossaGuardCombat.wavePitch(0);
        if (move == Move.WAVE && boss.doubleWave()) {
            tilt = Mth.lerp(Curve.ease(age, 8, second - 2), tilt, LossaGuardCombat.wavePitch(second));
        }
        float aim = switch (move) {
            case AIM -> Curve.ease(age, 0, 16);
            case DASH -> 1 - Curve.ease(age, 11, 14);
            case THROW -> Curve.ease(age, 0, LossaGuardCombat.LOCK);
            case PURSUIT -> 1 - Curve.ease(age, LossaGuardCombat.CATCH, Move.PURSUIT.ticks);
            default -> 0;
        };
        float windup = move == Move.THROW ? Curve.hold(age, 0, 14, 20, LossaGuardCombat.RELEASE) : 0;
        float chase = move == Move.PURSUIT ? Curve.hold(age, 0, LossaGuardCombat.CHASE, 15, LossaGuardCombat.CATCH) : 0;
        float extension = switch (move) {
            case DASH -> Curve.ease(age, 0, 4) * aim;
            case THROW -> Curve.hold(age, 20, LossaGuardCombat.RELEASE, 28, 37);
            case PURSUIT -> Curve.ease(age, 12, LossaGuardCombat.CATCH) * aim;
            default -> 0;
        };
        float spent = switch (move) {
            case RECOVER -> Mth.sin(boss.progress(partial) * Mth.PI);
            case BROKEN -> 1.45f * Curve.hold(age, 0, 8, 58, Move.BROKEN.ticks);
            default -> 0;
        };
        float lift = switch (move) {
            case TIDECALL -> Curve.ease(age, 0, LossaTide.RISE);
            case BROKEN -> 1 - Curve.ease(age, 0, 8);
            case FLOOD -> 1 - Curve.ease(age, 0, 4);
            default -> 0;
        };
        float slam = move == Move.FLOOD ? Curve.hold(age, 0, 4, 10, Move.FLOOD.ticks) : 0;
        float sway = Mth.sin(beat * .55f);
        float pitch = boss.guardPitch() * Mth.DEG_TO_RAD;
        float drive = extension + .95f * chase;
        float cut = move == Move.SWEEP || move == Move.CLEAVE ? Curve.hold(age, 0, 10, 21, move.ticks) : 0;
        float angle = LossaGuardCombat.cutAngle(move, age) * Mth.DEG_TO_RAD;
        float swing = move == Move.SWEEP ? angle : 0;
        float chop = move == Move.CLEAVE ? angle : 0;
        var chest = root.getChild("chest");
        chest.xRot = .03f * sway - .32f * spent - .18f * drive + .2f * windup + .18f * lift - .24f * slam;
        chest.yRot = .15f + .2f * block - .32f * aim + .53f * windup + .36f * chase;
        chest.zRot = .15f * windup - .08f * bash;
        chest.yRot += swing * cut * .52f;
        chest.xRot -= chop * cut * .32f;
        var head = chest.getChild("helm");
        head.yRot = -chest.yRot;
        head.xRot = -.24f * spent + aim * pitch * .55f + .22f * lift;
        head.getChild("crest").xRot = -.08f * Mth.cos(beat) - .18f * drive;
        chest.getChild("tabard").xRot = -.34f + .13f * sway;
        for (int sign : SIDES) {
            var leg = root.getChild("leg" + sign);
            leg.zRot = -sign * (.15f + .07f * sway);
            leg.xRot = -.21f + sign * (.19f * sway + .22f + .49f * extension - .28f * windup) + .54f * chase;
            leg.getChild("shin").xRot = .46f - sign * .1f * sway + .15f * block;
            var cape = chest.getChild("mantle" + sign);
            cape.xRot = .6f + .16f * Mth.sin(beat * .7f + sign) + .46f * drive;
            cape.zRot = -.16f * sign;
            var hem = cape.getChild("end");
            hem.xRot = .26f * Mth.cos(beat + sign) + .28f * chase;
            hem.yRot = .12f * Mth.sin(beat * .8f + sign);
        }

        var shield = root.getChild("shield");
        shield.setPos(Mth.lerp(chase, 12 - 10 * block + 2 * aim, 1),
                Mth.lerp(chase, .5f - 5 * block + 5 * spent, 13 * Mth.sin(pitch)),
                Mth.lerp(chase, -7 - 3 * block - 5 * bash, -13 * Mth.cos(pitch)));
        shield.xRot = tilt * Mth.DEG_TO_RAD * block + chase * pitch;
        shield.yRot = (-.6f * (1 - block) - .48f * aim) * (1 - chase);
        shield.zRot = tilt * Mth.DEG_TO_RAD * block * 1.45f - .16f * spent + .45f * lift;
        shield.x += 4 * lift;
        shield.y += 4 * lift;
        shield.x += 3 * cut;
        shield.z += cut * (8 - 4 * Mth.sin(swing));
        shield.zRot += .42f * cut;
        arm(root, 1, shield);

        var hand = root.getChild("gauntlet");
        float grip = LossaGuardCombat.HELD_TIP * PIXELS_PER_BLOCK - POINT;
        hand.setPos((-12 + 4 * aim - 4 * windup) * (1 - extension),
                Mth.lerp(extension, 1 + sway - 2 * aim - 12 * windup, grip * Mth.sin(pitch)),
                Mth.lerp(extension, -5 + 5 * aim + 7 * windup, -grip * Mth.cos(pitch)));
        hand.y += 6 * spent - 18 * lift + 11 * slam;
        hand.z -= 5 * slam;
        float radius = LossaGuardCombat.CUT_REACH * PIXELS_PER_BLOCK - POINT;
        hand.x = Mth.lerp(cut, hand.x, -radius * Mth.sin(swing));
        hand.y = Mth.lerp(cut, hand.y, radius * Mth.sin(chop));
        hand.z = Mth.lerp(cut, hand.z, -radius * Mth.cos(swing) * Mth.cos(chop));
        arm(root, -1, hand);

        var pole = root.getChild("glaive");
        boolean flying = move == Move.THROW && age >= LossaGuardCombat.RELEASE
                || move == Move.PURSUIT && age < LossaGuardCombat.CATCH;
        if (flying) {
            float distance = LossaGuardCombat.tip(move, age, boss.reach()) * PIXELS_PER_BLOCK - POINT;
            pole.setPos(0, distance * Mth.sin(pitch), -distance * Mth.cos(pitch));
        } else {
            pole.setPos(hand.x, hand.y, hand.z);
        }
        pole.xRot = Mth.lerp(aim, -1.18f + .08f * sway - .26f * block + .72f * spent, pitch)
                - .38f * lift + 1.34f * slam;
        pole.xRot = Mth.lerp(cut, pole.xRot, chop);
        pole.yRot = Mth.lerp(cut, .12f * (1 - aim), swing);
        pole.zRot = -.18f * (1 - aim) * (1 - cut);
    }

    private static void arm(ModelPart root, int sign, ModelPart hand) {
        float elbowX = (sign * 15 + hand.x) / 2;
        float elbowZ = hand.z * .4f + 2;
        float elbowY = (hand.y - 6) / 2 + 3;
        bone(root.getChild("upper" + sign), sign * 10, -8, 0, elbowX, elbowY, elbowZ);
        bone(root.getChild("lower" + sign), elbowX, elbowY, elbowZ, hand.x, hand.y, hand.z);
    }

    private static void bone(ModelPart arm, float x, float y, float z, float endX, float endY, float endZ) {
        float dx = endX - x, dy = endY - y, dz = endZ - z;
        float radius = Mth.sqrt(dx * dx + dy * dy);
        arm.setPos(x, y, z);
        arm.zRot = (float) -Math.atan2(dx, dy);
        arm.xRot = (float) Math.atan2(dz, radius);
        arm.yScale = Mth.sqrt(radius * radius + dz * dz) / 7;
    }
}
