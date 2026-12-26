package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** A hollow sentinel in a shell cuirass. The hands drive the elbows so the haft never slips. */
final class LossaGuardModel {
    private static final int[] SIDES = {-1, 1};
    private static final float PIXELS_PER_BLOCK = 16 / 1.32f;
    private static final int POINT = 28;
    private static final int SPLIT = LossaTide.FRACTURE;
    private static final Curve.Track IMPACT = new Curve.Track(0, 0, 3, 1, 10, -.22f, 16, .09f, 24, 0);
    private static final Curve.Track RECOIL = new Curve.Track(0, 0, 8, 1, 22, -.26f, 36, .12f, 53, 0);
    private static final WeakHashMap<ModelPart, Handoff> HANDOFFS = new WeakHashMap<>();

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
            var plate = chest.addOrReplaceChild("plate" + sign, CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4, -2, -4.5f, 8, 4, 9)
                    .texOffs(64, 0).addBox(-4, 2, -4.5f, 8, 1, 9)
                    .texOffs(0, 0).addBox(-3, 3, -4, 6, 2, 8),
                    PartPose.offsetAndRotation(9.5f * sign, -9, 0, 0, 0, .23f * sign));
            plate.addOrReplaceChild("shell", CubeListBuilder.create()
                    .texOffs(0, 32).addBox(-3, -3, -4, 6, 1, 8)
                    .texOffs(64, 0).addBox(4 * sign - .5f, -2.5f, -3, 1, 4, 6), PartPose.ZERO);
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
        regulator(root);
        weapons(root);
    }

    private static void regulator(PartDefinition root) {
        var back = root.addOrReplaceChild("regulator", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-4, -4, -4, 8, 8, 5)
                .texOffs(64, 0).addBox(-4.5f, -2.5f, 0, 9, 5, 1.5f)
                .texOffs(64, 0).addBox(-2.5f, -4.5f, 0, 5, 9, 1.6f), PartPose.ZERO);
        for (int side : SIDES) {
            back.addOrReplaceChild("door" + side, CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-2, -4, 0, 4, 8, 2)
                    .texOffs(0, 32).addBox(-1.5f, -3, 2, 3, 6, .5f)
                    .texOffs(64, 0).addBox(-1, -1, 2.5f, 2, 2, .5f)
                    .texOffs(64, 0).addBox(side * 1.5f - .5f, -3, 2.1f, 1, 6, .6f),
                    PartPose.offset(side * 2, 0, 1.6f));
        }
        var core = back.addOrReplaceChild("core", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-2, -2, -4, 4, 4, 4)
                .texOffs(64, 0).addBox(-3, -3, -1.8f, 6, 6, 2)
                .texOffs(64, 32).addBox(-2.5f, -2.5f, 0, 5, 5, 1)
                .texOffs(64, 64).addBox(-1.75f, -1.75f, 1, 3.5f, 3.5f, 1)
                .texOffs(0, 32).addBox(-1, -1, 2, 2, 2, .5f),
                PartPose.rotation(0, 0, Mth.PI / 4));
        for (int i = 0; i < 4; i++) {
            core.addOrReplaceChild("tooth" + i, CubeListBuilder.create()
                    .texOffs(64, 0).addBox(-1, -3.5f, -.5f, 2, 1.5f, 2)
                    .texOffs(64, 64).addBox(-.5f, -3.25f, 1.5f, 1, 1, .5f),
                    PartPose.rotation(0, 0, i * Mth.HALF_PI));
        }
    }

    private static void weapons(PartDefinition root) {
        var shield = root.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-5, -.75f, -1.5f, 10, 1.5f, 1.5f)
                .texOffs(0, 96).addBox(-8, -5, -4, 16, 10, 2)
                .texOffs(0, 96).addBox(-4, -8, -4, 12, 3, 2)
                .texOffs(0, 96).addBox(-8, 5, -4, 12, 3, 2)
                .texOffs(64, 0).addBox(-3, -3, -5, 6, 6, 1)
                .texOffs(0, 0).addBox(-2, -2, -6, 4, 4, 1)
                .texOffs(64, 64).addBox(-1, -1, -6.5f, 2, 2, 1), PartPose.ZERO);
        for (int side : SIDES) {
            shield.addOrReplaceChild("grip" + side, CubeListBuilder.create()
                    .texOffs(64, 0).addBox(-.75f, -2.5f, -2, 1.5f, 5, 2)
                    .texOffs(0, 64).addBox(-.75f, -1, 0, 1.5f, 2, 1.5f),
                    PartPose.offset(4.5f * side, 0, 0));
            shield.addOrReplaceChild("shard" + side, CubeListBuilder.create()
                    .texOffs(0, 96).addBox(-2, -1.5f, -1, 4, 3, 2)
                    .texOffs(64, 0).addBox(-1, -1, -1.5f, 2, 2, 1)
                    .texOffs(64, 0).addBox(-side - 1, side * 2.5f - 1, -1, 2, 2, 2),
                    PartPose.offset(side * 6, side * 6.5f, -3));
        }
        for (int i = 0; i < 4; i++) {
            int left = i % 2 == 0 ? -4 : -6;
            shield.addOrReplaceChild("rim" + i, CubeListBuilder.create()
                    .texOffs(64, 0).addBox(left, -10, -4, 10, 2, 2)
                    .texOffs(0, 32).addBox(left + 2, -11, -4, 6, 1, 2)
                    .texOffs(0, 0).addBox(-2, -10, -4.5f, 4, 2, 1)
                    .texOffs(0, 0).addBox(-1, -8, -5, 2, 5, 1)
                    .texOffs(64, 64).addBox(-.5f, -7, -5.2f, 1, 2, 1)
                    .texOffs(0, 32).addBox(-5, -5, -4.5f, 2, 2, 1),
                    PartPose.rotation(0, 0, i * Mth.HALF_PI));
        }
        shield.addOrReplaceChild("leftHand", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-2, -2, -2, 4, 4, 4)
                .texOffs(64, 0).addBox(-2.25f, -2.25f, .5f, 4.5f, 4.5f, 1), PartPose.ZERO);
        shield.addOrReplaceChild("fracture", CubeListBuilder.create()
                .texOffs(64, 64).addBox(-10, -.5f, -4.7f, 2, 1, 2.9f)
                .texOffs(64, 64).addBox(-8.5f, -1.25f, -4.72f, 1, 1, 2.9f)
                .texOffs(64, 64).addBox(8, -.5f, -4.7f, 2, 1, 2.9f)
                .texOffs(64, 64).addBox(7.5f, .25f, -4.72f, 1, 1, 2.9f), PartPose.ZERO);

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
        if (move == Move.BROKEN) {
            beat -= .13f * Math.min(age, LossaTide.BREAK_PAUSE);
            age = Math.max(0, age - LossaTide.BREAK_PAUSE);
        }
        var handoff = HANDOFFS.computeIfAbsent(root, Handoff::new);
        handoff.begin(boss);
        int second = LossaGuardian.RING_TICKS;
        float block = switch (move) {
            case SHELL -> Curve.ease(age, 0, 12);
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
        if (boss.behavior instanceof LossaGuardCombat guard && guard.levelWave()) {
            if (move == Move.SHELL) tilt *= 1 - Curve.ease(age, LossaGuardCombat.TIDE_LOCK, 31);
            if (move == Move.WAVE) tilt = 0;
        }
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
            case BROKEN -> 1.45f * Curve.hold(age, 0, 8, 58, Move.BROKEN.ticks - LossaTide.BREAK_PAUSE);
            default -> 0;
        };
        float sway = Mth.sin(beat * .55f);
        float pitch = boss.guardPitch() * Mth.DEG_TO_RAD;
        float drive = extension + .95f * chase;
        boolean vertical = move == Move.CLEAVE || move == Move.UPPERCUT;
        float cut = move == Move.SWEEP || vertical ? Curve.hold(age, 0, 10, 21, move.ticks) : 0;
        float angle = LossaGuardCombat.cutAngle(move, age) * Mth.DEG_TO_RAD;
        float swing = move == Move.SWEEP ? angle : 0;
        float chop = vertical ? angle : 0;
        var chest = root.getChild("chest");
        chest.setPos(0, 0, 0);
        chest.xRot = .03f * sway - .32f * spent - .18f * drive + .2f * windup;
        chest.yRot = .15f + .2f * block - .32f * aim + .53f * windup + .36f * chase;
        chest.zRot = .15f * windup - .08f * bash;
        chest.yRot += swing * cut * .52f;
        chest.xRot += chop * cut * .32f;
        var head = chest.getChild("helm");
        head.yRot = -chest.yRot;
        head.xRot = -.24f * spent + aim * pitch * .55f + chop * cut * .13f;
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
        shield.zRot = tilt * Mth.DEG_TO_RAD * block * 1.45f - .16f * spent;
        shield.x += 3 * cut;
        shield.z += cut * (8 - 4 * Mth.sin(swing));
        shield.zRot += .42f * cut;

        var hand = root.getChild("gauntlet");
        float grip = LossaGuardCombat.HELD_TIP * PIXELS_PER_BLOCK - POINT;
        hand.setPos((-12 + 4 * aim - 4 * windup) * (1 - extension),
                Mth.lerp(extension, 1 + sway - 2 * aim - 12 * windup, grip * Mth.sin(pitch)),
                Mth.lerp(extension, -5 + 5 * aim + 7 * windup, -grip * Mth.cos(pitch)));
        hand.y += 6 * spent;
        float radius = LossaGuardCombat.CUT_REACH * PIXELS_PER_BLOCK - POINT;
        // Roll the shaft around the tip on vertical cuts so the butt clears the helm.
        float roll = -.35f * Mth.sin(chop);
        float cutX = -radius * Mth.sin(swing) + POINT * Mth.sin(roll) * Mth.sin(chop);
        float cutY = (radius + POINT * (1 - Mth.cos(roll))) * Mth.sin(chop);
        hand.x = Mth.lerp(cut, hand.x, cutX);
        hand.y = Mth.lerp(cut, hand.y, cutY);
        hand.z = Mth.lerp(cut, hand.z, -radius * Mth.cos(swing) * Mth.cos(chop));

        var pole = root.getChild("glaive");
        boolean flying = move == Move.THROW && age >= LossaGuardCombat.RELEASE
                || move == Move.PURSUIT && age < LossaGuardCombat.CATCH;
        if (flying) {
            float distance = LossaGuardCombat.tip(move, age, boss.reach()) * PIXELS_PER_BLOCK - POINT;
            pole.setPos(0, distance * Mth.sin(pitch), -distance * Mth.cos(pitch));
        } else {
            pole.setPos(hand.x, hand.y, hand.z);
        }
        pole.xRot = Mth.lerp(aim, -1.18f + .08f * sway - .26f * block + .72f * spent, pitch);
        pole.xRot = Mth.lerp(cut, pole.xRot, chop);
        pole.yRot = Mth.lerp(cut, .12f * (1 - aim), swing);
        pole.zRot = Mth.lerp(cut, -.18f * (1 - aim), roll);

        var left = shield.getChild("leftHand");
        left.x = 4.5f * block;
        float open = 0;
        if (move == Move.TIDECALL || move == Move.BROKEN || move == Move.FLOOD) {
            open = brace(root, move, age, beat, boss.breached());
        } else if (move == Move.RUPTURE) {
            rupture(root, age);
        } else if (move == Move.RIPOSTE) {
            riposte(root, age);
        }
        handoff.blend(age);
        armor(root, boss.breached(), move, age, beat, open);
        arm(root, 1, anchor(shield, left.x, 0, 0));
        arm(root, -1, new Vector3f(hand.x, hand.y, hand.z));
        for (int sign : SIDES) {
            root.getChild("leg" + sign).setPos(3.6f * sign + chest.x, 3 + chest.y, chest.z);
        }
    }

    // A half-health hit can interrupt any swing. Capture the last visible pose once, then
    // blend from that fixed sample so the result is independent of the client's frame rate.
    private static final class Handoff {
        private final ModelPart[] joints;
        private final PartPose[] from;
        private Move previous;
        private int owner;
        private int lastTick;
        private int duration;

        Handoff(ModelPart root) {
            var chest = root.getChild("chest");
            var shield = root.getChild("shield");
            joints = new ModelPart[]{chest, chest.getChild("helm"), shield, shield.getChild("leftHand"),
                    root.getChild("gauntlet"), root.getChild("glaive"), root.getChild("leg1"),
                    root.getChild("leg-1"), chest.getChild("mantle1"), chest.getChild("mantle-1")};
            from = new PartPose[joints.length];
        }

        void begin(LossaGuardian boss) {
            if (owner != boss.getId() || lastTick + 3 < boss.tickCount) {
                duration = 0;
            } else if (previous != boss.move()) {
                duration = switch (boss.move()) {
                    case RUPTURE -> 10;
                    case RIPOSTE -> 5;
                    default -> 0;
                };
                if (duration > 0) {
                    for (int i = 0; i < joints.length; i++) from[i] = joints[i].storePose();
                }
            }
            previous = boss.move();
            owner = boss.getId();
            lastTick = boss.tickCount;
        }

        void blend(float age) {
            if (age >= duration) return;
            float t = Curve.ease(age, 0, duration);
            for (int i = 0; i < joints.length; i++) {
                var joint = joints[i];
                var p = from[i];
                joint.setPos(Mth.lerp(t, p.x, joint.x), Mth.lerp(t, p.y, joint.y), Mth.lerp(t, p.z, joint.z));
                joint.xRot = Mth.lerp(t, p.xRot, joint.xRot);
                joint.yRot = Mth.lerp(t, p.yRot, joint.yRot);
                joint.zRot = Mth.lerp(t, p.zRot, joint.zRot);
            }
        }
    }

    // The tide presses along the normal of the shield. Its face sits three pixels beyond the grips.
    private static float brace(ModelPart root, Move move, float age, float beat, boolean breached) {
        float pitch = breached ? -38 * Mth.DEG_TO_RAD : 0;
        boolean incoming = move == Move.TIDECALL;
        boolean failed = move == Move.FLOOD;
        float plant = incoming ? Curve.ease(age, 0, 16) : 1 - Curve.ease(age, failed ? 9 : 15, failed ? 23 : 38);
        float take = incoming ? Curve.ease(age, 21, LossaTide.BRACE) : 1 - Curve.ease(age, 0, failed ? 8 : 14);
        float heave = incoming ? Curve.hold(age, 1, 12, 14, 21) : 0;
        float set = incoming ? Curve.ease(age, 3, LossaTide.BRACE) : take;
        float pressure = incoming ? Curve.ease(age, LossaTide.BRACE, LossaTide.SURGE) : take;
        float impact = incoming ? IMPACT.at(age - LossaTide.SURGE)
                + .42f * IMPACT.at(age - LossaTide.SURGE - LossaTide.SURGE_INTERVAL)
                + .54f * IMPACT.at(age - LossaTide.SURGE - 2 * LossaTide.SURGE_INTERVAL) : 0;
        float slip = incoming || failed ? 0 : RECOIL.at(age);
        float shove = failed ? Curve.hold(age, 0, 6, 8, Move.FLOOD.ticks) : 0;
        float strain = pressure * Mth.sin(beat * 5.4f) * (.55f + .45f * Mth.sin(beat));
        float sink = 1.5f * set + 1.1f * pressure + .8f * impact - 2 * heave;

        var chest = root.getChild("chest");
        chest.y = sink + 1.8f * shove;
        chest.z = 1.5f * set + 2 * impact + 2.5f * slip - 2 * shove;
        chest.xRot = Mth.lerp(set, chest.xRot, pitch + .13f + .1f * pressure)
                - .19f * impact - .3f * slip + .26f * shove;
        chest.yRot = Mth.lerp(set, chest.yRot, .02f) - .39f * heave + .39f * slip;
        chest.zRot += -.18f * heave + .31f * slip + .018f * strain;
        var head = chest.getChild("helm");
        head.xRot += .22f * pressure + .12f * impact - .16f * slip;
        head.yRot = Mth.lerp(set, head.yRot, -.74f * chest.yRot);
        head.getChild("crest").xRot -= .26f * pressure + .08f * strain;
        chest.getChild("tabard").xRot += .74f * pressure;
        for (int side : SIDES) {
            var leg = root.getChild("leg" + side);
            leg.xRot = Mth.lerp(set, leg.xRot, -.38f + side * .38f + .15f * impact) + side * .44f * slip;
            leg.zRot -= side * (.22f * set + .15f * slip);
            leg.getChild("shin").xRot += .36f * set - side * .2f * pressure + .34f * slip;
            var cape = chest.getChild("mantle" + side);
            cape.xRot += .52f * pressure + .3f * impact;
            cape.zRot -= side * .54f * pressure;
            cape.getChild("end").xRot += .17f * pressure * Mth.sin(beat * 2 + side);
        }

        var shield = root.getChild("shield");
        float distance = 1.35f * PIXELS_PER_BLOCK - 3 - 1.75f * impact + .12f * strain;
        shield.x = Mth.lerp(set, shield.x, 0) + 5 * slip;
        shield.y = Mth.lerp(set, shield.y, distance * Mth.sin(pitch)) + 3 * slip - 3 * shove;
        shield.z = Mth.lerp(set, shield.z, -distance * Mth.cos(pitch)) - 5 * shove;
        shield.xRot = pitch * set + .07f * impact - .25f * shove;
        shield.yRot *= 1 - set;
        shield.zRot += -.34f * heave - .36f * slip + .022f * strain;
        shield.getChild("leftHand").x = 4.5f * set;

        // Plant the trident first, slide the free hand onto the rail, and reverse the order on release.
        var pole = root.getChild("glaive");
        pole.x = Mth.lerp(plant, pole.x, -14.5f) - 2 * heave;
        pole.y = Mth.lerp(plant, pole.y, -6) - 10 * heave;
        pole.z = Mth.lerp(plant, pole.z, -8) - 3 * heave;
        pole.xRot = Mth.lerp(plant, pole.xRot, Mth.HALF_PI);
        pole.yRot *= 1 - plant;
        pole.zRot *= 1 - plant;
        var hand = root.getChild("gauntlet");
        var grip = anchor(shield, -4.5f, 0, 0);
        hand.setPos(Mth.lerp(take, pole.x, grip.x), Mth.lerp(take, pole.y, grip.y) - 4 * take * (1 - take),
                Mth.lerp(take, pole.z, grip.z));
        return incoming ? Curve.ease(age, LossaTide.SURGE, LossaTide.OPEN)
                : 1 - Curve.ease(age, 0, failed ? 10 : 20);
    }

    private static void riposte(ModelPart root, float age) {
        float wind = Curve.hold(age, 0, 7, 8, 13);
        float bash = Curve.hold(age, 8, 13, 15, Move.RIPOSTE.ticks);
        var chest = root.getChild("chest");
        chest.yRot += .65f * wind - .5f * bash;
        chest.zRot += .21f * wind - .19f * bash;
        chest.xRot += .27f * bash;
        chest.getChild("helm").yRot = -chest.yRot;
        var shield = root.getChild("shield");
        shield.x -= 3 * wind + 11 * bash;
        shield.y -= 5 * wind + 3 * bash;
        shield.z -= 2 * wind + 11 * bash;
        shield.yRot *= 1 - bash;
        shield.zRot += .35f * wind - .28f * bash;
        shield.getChild("leftHand").x = 4.5f * bash;
        var hand = root.getChild("gauntlet");
        hand.x -= 3 * wind;
        hand.z += 4 * bash;
        root.getChild("glaive").setPos(hand.x, hand.y, hand.z);
    }

    private static void rupture(ModelPart root, float age) {
        float cover = Curve.hold(age, 0, 22, SPLIT, 57);
        float compress = Curve.hold(age, 22, SPLIT, SPLIT, 46);
        float shock = RECOIL.at(age - SPLIT);
        float recover = Curve.hold(age, 47, 62, 67, Move.RUPTURE.ticks);
        float shake = compress * Mth.sin(age * 1.16f);
        var chest = root.getChild("chest");
        chest.xRot += .18f * cover - .47f * shock + .34f * recover;
        chest.zRot += .09f * cover - .31f * shock + .14f * recover;
        chest.yRot += .29f * cover - .6f * shock + .52f * recover;
        chest.y = 2 * cover - 1.5f * shock + 3 * recover;
        chest.z = 1.6f * compress + 2 * shock;
        var helm = chest.getChild("helm");
        helm.xRot += .25f * compress - .28f * shock + .22f * recover;
        helm.yRot = -chest.yRot + .54f * recover;
        helm.getChild("crest").xRot -= .38f * RECOIL.at(age - SPLIT - 3);
        for (int side : SIDES) {
            root.getChild("leg" + side).xRot += .45f * side * shock - .3f * cover;
            root.getChild("leg" + side).getChild("shin").xRot += .37f * cover + .2f * recover;
            chest.getChild("mantle" + side).zRot -= .62f * side * RECOIL.at(age - SPLIT - 2);
        }
        var shield = root.getChild("shield");
        shield.x += -11 * cover + 6 * shock + 2 * recover;
        shield.y += -7 * cover + 1.5f * compress + 4 * recover;
        shield.z += -7 * cover + 2 * compress + 5 * shock;
        shield.zRot += -.27f * cover + .05f * shake + .77f * shock;
        shield.xRot += -.15f * cover + .42f * shock + .36f * recover;
        shield.yRot += .6f * cover - .38f * shock;
        shield.getChild("leftHand").x = 4.5f * cover;
        var hand = root.getChild("gauntlet");
        hand.x += -4 * shock + 2 * recover;
        hand.y -= 4 * cover + 5 * shock;
        hand.z += 2 * cover + 6 * shock - 5 * recover;
        var pole = root.getChild("glaive");
        pole.setPos(hand.x, hand.y, hand.z);
        pole.xRot += -.26f * cover + .75f * shock + .29f * recover;
        pole.zRot -= .36f * shock;
    }

    private static void armor(ModelPart root, boolean breached, Move move, float age, float beat, float open) {
        var chest = root.getChild("chest");
        var shield = root.getChild("shield");
        boolean splitting = move == Move.RUPTURE;
        boolean cracked = breached && (!splitting || age >= SPLIT);
        shield.getChild("fracture").visible = cracked || splitting && age >= SPLIT - 5;
        for (int side : SIDES) {
            var shard = shield.getChild("shard" + side);
            var shell = chest.getChild("plate" + side).getChild("shell");
            eject(shard, side, cracked, splitting, age - SPLIT, 6 * side, 6.5f * side, -3);
            eject(shell, side, cracked, splitting, age - SPLIT - (side < 0 ? 4 : 7), 0, 0, 0);
        }

        // Hatches separate before the piston pushes out. Fully deployed, the gem is on the hit volume.
        var back = root.getChild("regulator");
        var mounting = anchor(chest, 0, -4, 5);
        float pitch = breached ? -38 * Mth.DEG_TO_RAD : 0;
        float reach = .96f * PIXELS_PER_BLOCK - 5;
        back.setPos(mounting.x * (1 - open), Mth.lerp(open, mounting.y, -reach * Mth.sin(pitch)),
                Mth.lerp(open, mounting.z, reach * Mth.cos(pitch)));
        back.xRot = Mth.lerp(open, chest.xRot, pitch);
        back.yRot = chest.yRot * (1 - open);
        back.zRot = chest.zRot * (1 - open);
        float spread = Curve.ease(open, 0, .67f);
        for (int side : SIDES) {
            var door = back.getChild("door" + side);
            door.x = side * (2 + 3.7f * spread);
            door.yRot = side * .64f * spread;
        }
        var gem = back.getChild("core");
        float extension = Curve.ease(open, .38f, 1);
        gem.visible = extension > 0 && move != Move.BROKEN;
        gem.z = 3.5f * extension;
        gem.zRot = Mth.PI / 4 + Mth.HALF_PI * extension;
        gem.xScale = gem.yScale = 1 + .065f * Mth.sin(beat * 3);
    }

    private static void eject(ModelPart piece, int side, boolean cracked, boolean splitting, float age,
                              float x, float y, float z) {
        piece.visible = !cracked || splitting && age < 25;
        if (!piece.visible) return;
        float time = cracked ? Math.max(0, age) : 0;
        float drift = time * (1 - .016f * time);
        piece.setPos(x + side * 1.3f * drift, y - (side > 0 ? .6f : 1.1f) * drift + .038f * time * time,
                z - .8f * drift);
        piece.xRot = side * drift * .24f;
        piece.zRot = -side * drift * .31f;
        piece.xScale = piece.yScale = piece.zScale = 1 - Curve.ease(time, 15, 25);
    }

    private static Vector3f anchor(ModelPart part, float x, float y, float z) {
        return new Vector3f(x, y, z).rotateX(part.xRot).rotateY(part.yRot).rotateZ(part.zRot)
                .add(part.x, part.y, part.z);
    }

    private static void arm(ModelPart root, int sign, Vector3f hand) {
        var shoulder = anchor(root.getChild("chest"), sign * 10, -8, 0);
        float elbowX = (shoulder.x + hand.x) * .5f + sign * 2.5f;
        float elbowZ = Mth.lerp(.4f, shoulder.z, hand.z) + 2;
        float elbowY = (shoulder.y + hand.y) * .5f + 4;
        bone(root.getChild("upper" + sign), shoulder.x, shoulder.y, shoulder.z, elbowX, elbowY, elbowZ);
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
