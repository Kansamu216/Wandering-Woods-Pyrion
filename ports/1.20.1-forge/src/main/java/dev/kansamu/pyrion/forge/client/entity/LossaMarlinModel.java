package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.forge.combat.BossCombatController.Move;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** A hinged dorsal fan and a travelling wave from the shoulders to the fork of the tail. */
final class LossaMarlinModel {
    private static final int[] SIDES = {-1, 1};
    private static final int[] RAYS = {8, 15, 14, 12, 10, 8, 6};
    private static final int[] SURGE = {6, 16, 17, 14, 11, 8, 5};
    private static final int[] DEPTH = {4, 11, 8, 4, 12, 8, 3};

    private LossaMarlinModel() {}

    static void build(PartDefinition root, int slot) {
        int[] rays = switch (slot) {
            case 0 -> SURGE;
            case 1 -> DEPTH;
            default -> RAYS;
        };
        var neck = slot < 0 ? root : root.addOrReplaceChild("neck", CubeListBuilder.create(), PartPose.ZERO);
        if (slot >= 0) root.addOrReplaceChild("ribs", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.95f, -4.95f, -1, 9.9f, 9.9f, 7), PartPose.ZERO);
        neck.addOrReplaceChild("shoulders", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5, -5, -10, 10, 10, slot < 0 ? 16 : 11)
                .texOffs(56, 0).addBox(-4, -4, -17, 8, 8, 8)
                .texOffs(88, 32).addBox(-2, -1.5f, -23, 4, 2, 6)
                .texOffs(88, 32).addBox(-1, -1.5f, -32, 2, 1, 9)
                .texOffs(96, 80).addBox(-.5f, -1.5f, -36, 1, 1, 4), PartPose.ZERO);
        neck.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(56, 32).addBox(-3, -.5f, -6, 6, 2, 6)
                .texOffs(56, 32).addBox(-1.5f, -.5f, -8, 3, 1, 2), PartPose.offset(0, 2, -15));
        for (int side : SIDES) {
            neck.addOrReplaceChild("eye" + side, CubeListBuilder.create()
                    .texOffs(0, 80).addBox(-1, -2, -2, 2, 4, 4)
                    .texOffs(20, 80).addBox(-1 + .25f * side, -1, -1.5f, 2, 2, 2)
                    .texOffs(32, 80).addBox(-1, -3, -2.5f, 2, 1, 6),
                    PartPose.offsetAndRotation(3.8f * side, -.6f, -14.5f, .24f, -.22f * side, 0));
            neck.addOrReplaceChild("gill" + side, CubeListBuilder.create()
                    .texOffs(56, 80).addBox(-.5f, -3, 0, 1, 6, 4)
                    .texOffs(96, 80).addBox(-.5f, -2, 4, 1, 4, 1), PartPose.offset(4.8f * side, 0, -10));
            var wing = root.addOrReplaceChild("wing" + side, CubeListBuilder.create()
                    .texOffs(56, 96).addBox(side < 0 ? -10 : 0, 0, 0, 10, 1, 6)
                    .texOffs(96, 80).addBox(side < 0 ? -9 : 0, 0, -1, 9, 1, 1),
                    PartPose.offset(4.5f * side, 2, -7));
            var tip = wing.addOrReplaceChild("tip", CubeListBuilder.create()
                    .texOffs(0, 96).addBox(side < 0 ? -8 : 0, 0, 0, 8, 1, 4)
                    .texOffs(72, 52).addBox(side < 0 ? -10 : 6, 0, 4, 4, 1, 2),
                    PartPose.offset(6 * side, 0, 6));
            if (slot == 1) {
                // Long swept tips make the split sail readable even when the fish faces the player.
                tip.addOrReplaceChild("blade", CubeListBuilder.create()
                        .texOffs(0, 110).addBox(-1.5f, -.5f, 0, 3, 1, 8)
                        .texOffs(32, 110).addBox(-.5f, -.5f, 8, 1, 1, 4),
                        PartPose.offsetAndRotation(7.5f * side, .5f, 5, .26f, .46f * side, 0));
            }
        }

        var loin = root.addOrReplaceChild("loin", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-3.5f, -4, -1, 7, 8, 9), PartPose.offset(0, 0, 6));
        for (int i = 0; i < RAYS.length; i++) {
            int height = rays[i];
            var joint = i < 3 ? neck : i < 5 ? root : loin;
            joint.addOrReplaceChild("ray" + i, CubeListBuilder.create()
                    .texOffs(10 * i, 52).addBox(-.5f, -height, 0, 1, height, 3)
                    .texOffs(72, 52).addBox(-.5f, -height - 1, 0, 1, 1, 3),
                    PartPose.offset(0, i < 5 ? -4.5f : -3.5f, i * 3 - (i < 5 ? 9 : 15)));
        }
        var tail = loin.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-2.5f, -3, -1, 5, 6, 8)
                .texOffs(56, 80).addBox(-.5f, -5, 2, 1, 2, 4), PartPose.offset(0, 0, 8));
        var stem = tail.addOrReplaceChild("stem", CubeListBuilder.create()
                .texOffs(32, 32).addBox(-1.5f, -2, -1, 3, 4, 6), PartPose.offset(0, 0, 7));
        for (int side : SIDES) {
            var fork = stem.addOrReplaceChild("fluke" + side, CubeListBuilder.create()
                    .texOffs(0, 96).addBox(-1, -2, 0, 2, 4, 8)
                    .texOffs(72, 52).addBox(-.5f, -1, 8, 1, 2, 5), PartPose.offset(0, 0, 4));
            fork.addOrReplaceChild("edge", CubeListBuilder.create()
                    .texOffs(56, 96).addBox(-.5f, -1, 0, 1, 2, 6), PartPose.offset(0, -side, 3));
            if (slot >= 0) {
                var ribbon = fork.addOrReplaceChild("ribbon", CubeListBuilder.create()
                        .texOffs(72, 52).addBox(-.5f, -.5f, 0, 1, 1, 6), PartPose.offset(0, 0, 11));
                ribbon.addOrReplaceChild("end", CubeListBuilder.create()
                        .texOffs(96, 80).addBox(-.5f, -.5f, 0, 1, 1, slot == 1 ? 7 : 4), PartPose.offset(0, 0, 5.5f));
            }
        }
    }

    static void animate(ModelPart root, PyrionBossEntity boss, float beat, float partial) {
        Move move = boss.clientMove();
        float age = boss.clientMoveAge() + partial;
        float progress = Mth.clamp(age / Math.max(1, move.duration()), 0, 1);
        if (boss.clientEnraged()) beat *= 1.45f;
        float aim = switch (move) {
            case MARLIN_WAVE -> .6f + .4f * Mth.cos(age * .25f);
            case MARLIN_AIM, MARLIN_WATER_BLADES -> Mth.clamp(age / 16, 0, 1);
            case MARLIN_DASH, MARLIN_BREACH -> 1 - Mth.clamp(age / 4, 0, 1);
            default -> 0;
        };
        boolean dashing = move == Move.MARLIN_DASH || move == Move.MARLIN_BREACH;
        float thrust = dashing ? 1 - Mth.clamp((progress - .45f) * 3, 0, 1) : 0;
        float stunned = boss.clientDuoDown() ? 1 : 0;
        float stroke = beat * 2.2f;
        float kick = dashing ? Mth.sin(Mth.PI * Mth.clamp(age / 9, 0, 1)) : 0;
        float strength = (1 - .85f * aim) * (1 - .88f * stunned) * (1 - .52f * thrust);
        float bend = .44f * aim - .5f * kick;
        root.zRot = stunned * (1.43f + .08f * Mth.sin(age * .46f));
        var head = root;
        head.getChild("jaw").xRot = .07f + .04f * Mth.sin(beat) + .22f * stunned;
        var loin = root.getChild("loin");
        var tail = loin.getChild("tail");
        var stem = tail.getChild("stem");
        loin.yRot = .21f * strength * Mth.sin(stroke) + .48f * bend;
        tail.yRot = .32f * strength * Mth.sin(stroke - .82f) + bend;
        stem.yRot = .42f * strength * Mth.sin(stroke - 1.67f) - .55f * bend;
        tail.xRot = .15f * stunned + .08f * Mth.sin(beat) * strength;
        stem.xRot = move == Move.MARLIN_BREACH ? -.26f * Mth.sin(progress * Mth.PI) : 0;
        for (int side : SIDES) {
            var fork = stem.getChild("fluke" + side);
            fork.xRot = side * (.94f - .22f * thrust + .08f * Mth.sin(stroke - 2));
            fork.yRot = .25f * strength * Mth.sin(stroke - 2.42f);
            fork.getChild("edge").xRot = -.5f * side;
            head.getChild("gill" + side).yRot = side * (.05f + .14f * aim + .04f * Mth.sin(beat));
            var wing = root.getChild("wing" + side);
            wing.yRot = side * (-.18f - .9f * thrust + .21f * aim);
            wing.zRot = side * (.14f + .18f * Mth.sin(beat) - .38f * aim + .42f * stunned);
            wing.getChild("tip").yRot = -side * (.17f + .22f * thrust);
        }
        for (int i = 0; i < RAYS.length; i++) {
            var ray = (i < 3 ? head : i < 5 ? root : loin).getChild("ray" + i);
            float flutter = Mth.sin(beat * 1.6f - i * .5f);
            float fold = move == Move.MARLIN_DASH || move == Move.MARLIN_BREACH
                    ? thrust * Mth.clamp((age - i * .36f) / 3, 0, 1) : 0;
            ray.xRot = -.32f + .29f * aim - .78f * fold + .04f * flutter;
            ray.yScale = .79f + .21f * aim - .36f * fold - .2f * stunned;
            ray.zRot = .09f * flutter * strength + .15f * stunned;
        }
    }
}
