package dev.kansamu.pyrion;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class CaveHunterRenderer extends MobRenderer<CaveHunter, CaveHunterRenderer.Model> {
    CaveHunterRenderer(EntityRendererProvider.Context context, boolean cap) {
        super(context, new Model(cap), .44f);
    }

    @Override public ResourceLocation getTextureLocation(CaveHunter entity) { return WoodlandModel.GRAIN; }

    static final class Model extends WoodlandModel<CaveHunter> {
        private final boolean cap;
        private final ModelPart[] legs, plates = new ModelPart[2];
        private final ModelPart face, eyes, seam;

        Model(boolean cap) {
            super(1);
            this.cap = cap;
            legs = new ModelPart[cap ? 4 : 6];
            for (int i = 0; i < legs.length; i++) {
                int side = i % 2 == 0 ? -1 : 1;
                var leg = cap ? boxes().addBox(-1.5f,0,-1.5f,3,5,3)
                        : boxes().addBox(side < 0 ? -5 : 0,-1,-1,5,2,2).addBox(side * 4 - 1,0,-1,2,5,2);
                legs[i] = part(leg, PartPose.offset(side * (cap ? 2 : 3),-5,(i / 2) * 4 - (cap ? 2 : 4)), 0x503543, false);
            }
            if (cap) {
                face = part(boxes().addBox(-4,-6,-4,8,11,8).addBox(-5,1,-5,10,3,10), PartPose.offset(0,-9,0),0xccad80,false);
                eyes = part(boxes().addBox(-3,-2,-4.15f,6,3,1),PartPose.ZERO,0x402344,false);
                seam = part(boxes().addBox(-6,-4,-6,12,2,12).addBox(-2,-1,-4.3f,1,1,1)
                        .addBox(1,-1,-4.3f,1,1,1), PartPose.ZERO,0xffce65,true);
                plates[0] = part(boxes().addBox(-8,-7,-8,16,3,16)
                        .addBox(-7,-8,-7,14,1,14).addBox(-4,-11,-4,8,1,8).addBox(-6,-10,-6,12,3,12)
                        .addBox(-3,-12,-3,6,2,6),PartPose.ZERO,0xbd4564,false);
                plates[1] = part(boxes().addBox(-5.22f,-10.36f,-6.14f,2.47f,1.46f,2.11f).addBox(3.75f,-10.31f,1,2.37f,1.46f,3)
                        .addBox(2,-8.3f,-7.16f,3,1.08f,1.32f).addBox(-7.14f,-8.34f,1,1.26f,1.21f,2.28f),PartPose.ZERO,0xffda93,false);
            } else {
                face = part(boxes().addBox(-4,-3,-7,8,6,13).addBox(-4,-2,-10,2,3,4)
                        .addBox(2,-2,-10,2,3,4),PartPose.offset(0,-5,0),0x4e435b,false);
                eyes = part(boxes().addBox(-3,-2,-7.2f,2,1,1).addBox(1,-2,-7.2f,2,1,1),PartPose.ZERO,0xff6b32,true);
                seam = part(boxes().addBox(-1,-4.5f,-4,2,3,10).addBox(-4.5f,-2,-2,9,1,5),PartPose.ZERO,0xffc450,true);
                for (int i = 0; i < 2; i++) {
                    int side = 2 * i - 1;
                    plates[i] = part(boxes().addBox(side < 0 ? -5 : 0,-3,-6,5,4,12)
                            .addBox(side<0?-5.45f:4.45f,-2.5f,-4,1,1.6f,8)
                            .addBox(side < 0 ? -4 : 0,-4,-3,4,1,7),PartPose.offset(side,-7,1),0x645582,false);
                }
            }
        }

        @Override public void setupAnim(CaveHunter mob, float walk, float speed, float age, float yaw, float pitch) {
            float partial = Mth.clamp(age - mob.tickCount, 0, 1);
            float charge = windup(mob.winding(), cap ? 22 : 11, partial);
            animate(walk, speed, idleTime(mob, age), yaw, pitch, charge);
        }

        void animate(float walk, float speed, float age, float yaw, float pitch, float charge) {
            reset();
            float cycle = walk * 1.1f;
            float stride = speed * (1 - .8f * charge);
            float swing = Mth.sin(cycle) * stride;
            float lift = Mth.cos(cycle) * stride;
            for (int i = 0; i < legs.length; i++) {
                int sign = (i % 2 + i / 2) % 2 == 0 ? 1 : -1;
                legs[i].xRot = sign * swing * (cap ? .72f : .54f);
                legs[i].y -= .69f * Math.max(0, sign * lift);
                if (!cap) legs[i].yRot = (i % 2 == 0 ? 1 : -1) * ((i / 2 - 1) * .24f + .21f * sign * swing);
            }
            float bob = Mth.sin(age * .19f) * .26f + charge * (cap ? -1 : 1);
            face.y += bob;
            face.yRot = Mth.clamp(yaw, -24, 24) * Mth.DEG_TO_RAD;
            face.xRot = pitch * .006f;
            eyes.copyFrom(face);
            seam.copyFrom(face);
            for (int i = 0; i < 2; i++) {
                if (cap) {
                    plates[i].copyFrom(face);
                    plates[i].zRot = .07f * Mth.cos(age * .13f) + charge * .075f * Mth.sin(age * .32f);
                    plates[i].xScale = plates[i].zScale = 1 + charge * .17f;
                } else {
                    plates[i].y += bob;
                    plates[i].x += (i==0 ? -1 : 1)*.61f*charge;
                    plates[i].yRot = face.yRot;
                    plates[i].xRot = face.xRot;
                    plates[i].zRot = (i == 0 ? 1 : -1) * (.12f + charge * .55f);
                }
            }
        }
    }
}
