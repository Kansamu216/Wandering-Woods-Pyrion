package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

final class LossaEelModel {
    private static final int[] SIDES = {-1, 1};

    static void build(PartDefinition root) {
        root.addOrReplaceChild("skull", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -6, -7, 14, 10, 14)
                .texOffs(6, 3).addBox(-5, -4, -15, 10, 5, 9)
                .texOffs(84, 21).addBox(-5, .95f, -14, 10, 1, 10)
                .texOffs(8, 42).addBox(-1, -9, -4, 2, 4, 12)
                .texOffs(84, 49).addBox(-.5f, -10, -3, 1, 1, 10), PartPose.ZERO);
        var jaw = root.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(8, 1).addBox(-4.5f, 0, -14, 9, 2.5f, 16)
                .texOffs(84, 22).addBox(-3, -.4f, -13, 6, .5f, 12),
                PartPose.offset(0, 2.6f, -1));
        for (int side : SIDES) {
            root.addOrReplaceChild("eye" + side, CubeListBuilder.create()
                    .texOffs(84, 22).addBox(-1, -2, -3, 2, 4, 6)
                    .texOffs(84, 0).addBox(-1 + side * .32f, -.75f, -2, 2, 1.5f, 3)
                    .texOffs(84, 45).addBox(-1, -3, -3.5f, 2, 1, 8),
                    PartPose.offsetAndRotation(6.2f * side, -2.2f, -6, .26f, side * .54f, 0));
            root.addOrReplaceChild("horn" + side, CubeListBuilder.create()
                    .texOffs(4, 42).addBox(-1.5f, -2, -2, 3, 4, 10)
                    .texOffs(5, 81).addBox(-1, -2, 8, 2, 2, 7)
                    .texOffs(84, 72).addBox(-.5f, -2, 15, 1, 1, 4),
                    PartPose.offsetAndRotation(side * 4, -5, -4, .46f, side * .39f, 0));
            var fin = root.addOrReplaceChild("ear" + side, CubeListBuilder.create()
                    .texOffs(0, 42).addBox(-.5f, -5, 1, 1, 10, 12)
                    .texOffs(84, 70).addBox(-1, -6, 0, 2, 1, 16)
                    .texOffs(84, 44).addBox(-1, -1, 0, 2, 1, 14),
                    PartPose.offset(side * 6.1f, 0, 0));
            fin.addOrReplaceChild("lobe", CubeListBuilder.create()
                    .texOffs(15, 44).addBox(-.5f, 0, 0, 1, 4, 10)
                    .texOffs(84, 47).addBox(-1, 4, 0, 2, 1, 12), PartPose.offsetAndRotation(0, 5, 1, -.18f, 0, 0));
            for (int k = 0; k < 3; k++) {
                root.addOrReplaceChild("fang" + side + "_" + k, CubeListBuilder.create()
                        .texOffs(0, 83).addBox(-.6f, 0, -.6f, 1.2f, k == 0 ? 3.5f : 2, 1.2f),
                        PartPose.offsetAndRotation(side * 4.5f, .65f, -14 + k * 2.6f, .25f, 0, 0));
                jaw.addOrReplaceChild("tooth" + side + "_" + k, CubeListBuilder.create()
                        .texOffs(12, 82).addBox(-.5f, -1.7f, -.5f, 1, 2, 1),
                        PartPose.offset(side * 3.5f, .2f, -12 + k * 2.8f));
            }
        }
    }

    static ModelPart vertebra(boolean node, boolean tail) {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("scales", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -6, -8, 14, 12, 16)
                .texOffs(0, 40).addBox(-.65f, -10, -7, 1.3f, 4, 15)
                .texOffs(84, 44).addBox(-.75f, -11, -6, 1.5f, 1, 14), PartPose.ZERO);
        if (node) {
            for (int side : SIDES) {
                root.addOrReplaceChild("gill" + side, CubeListBuilder.create()
                        .texOffs(84, 21).addBox(-1, -5, -5, 2, 10, 10)
                        .texOffs(84, 47).addBox(-1 + side * .35f, -4, -4, 2, 8, 8)
                        .texOffs(84, 70).addBox(-1 + side * .56f, -2, -3, 2, 4, 6),
                        PartPose.offsetAndRotation(7 * side, 0, 0, .76f, 0, 0));
            }
            root.addOrReplaceChild("spine", CubeListBuilder.create()
                    .texOffs(12, 44).addBox(-1.5f, -9, -2, 3, 10, 5)
                    .texOffs(84, 70).addBox(-1, -13, -2, 2, 4, 3),
                    PartPose.offsetAndRotation(0, -6, 0, -.52f, 0, 0));
        }
        if (tail) {
            for (int side : SIDES) {
                root.addOrReplaceChild("fin" + side, CubeListBuilder.create()
                        .texOffs(5, 40).addBox(-1, -4, 0, 2, 8, 18)
                        .texOffs(84, 70).addBox(-1, side * 4 - .5f, 0, 2, 1, 19),
                        PartPose.offsetAndRotation(0, side * 3, 0, -side * .53f, 0, 0));
            }
        }
        return LayerDefinition.create(mesh, 128, 128).bakeRoot();
    }

    static float charge(LossaGuardian boss, float partial) {
        return switch (boss.move()) {
            case CHARGE -> boss.progress(partial);
            case SHOCK -> 1 - boss.progress(partial);
            default -> 0;
        };
    }

    static void animate(ModelPart root, LossaGuardian boss, float beat, float partial) {
        float energy = charge(boss, partial);
        float gape = switch (boss.move()) {
            case AIM -> .62f * boss.progress(partial);
            case DASH -> .62f;
            case BITE -> .62f * (1 - Curve.ease(boss.elapsed(partial), 5, 8));
            default -> 0;
        };
        root.getChild("jaw").xRot = .12f + .07f * Mth.sin(beat) + .68f * energy + gape;
        for (int side : SIDES) {
            var fin = root.getChild("ear" + side);
            fin.yRot = side * (.44f + .13f * Mth.sin(beat) + .96f * energy - .27f * gape);
            fin.xRot = .18f + .22f * energy;
            fin.getChild("lobe").yRot = side * .18f * Mth.sin(beat - .78f);
        }
    }
}
