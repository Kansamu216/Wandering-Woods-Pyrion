package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class BrushRenderer extends EntityRenderer<BrushAnimal> {
    private static final ResourceLocation BOAR = Pyrion.id("textures/entity/bark_boar.png");
    private static final ResourceLocation HARE = Pyrion.id("textures/entity/silk_hare.png");
    private final ModelPart boar = model(true);
    private final ModelPart hare = model(false);

    BrushRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .37f;
    }

    private static ModelPart model(boolean large) {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        if (large) {
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0,0).addBox(-6,-14,-7,12,10,15)
                    .texOffs(0,26).addBox(-5,-16,-6,10,3,7)
                    .texOffs(35,26).addBox(-4,-15,1,8,3,5)
                    .texOffs(0,26).addBox(-3,-16.8f,-4,6,1,5).texOffs(35,26).addBox(-3,-14.55f,6,6,2,2), PartPose.ZERO);
            var head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0,37).addBox(-4,-4,-6,8,8,7)
                    .texOffs(32,37).addBox(-3,0,-9,6,4,3), PartPose.offset(0,-9,-6));
            for (int side : new int[]{-1,1}) {
                head.addOrReplaceChild("ear" + side, CubeListBuilder.create().texOffs(50,37).addBox(-1,-3,0,2,4,2),
                        PartPose.offsetAndRotation(3*side,-3,-3,-.25f,0,side*.48f));
                head.addOrReplaceChild("tusk" + side, CubeListBuilder.create().texOffs(53,45).addBox(-.5f,-3,-1,1,4,2),
                        PartPose.offsetAndRotation(3*side,3,-7,.24f,0,side*.32f));
            }
        } else {
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0,0).addBox(-3,-8,-4,6,6,9)
                    .texOffs(32,0).addBox(-1,-6,5,2,3,3)
                    .texOffs(32,0).addBox(-1.5f,-7.1f,5.5f,3,2,2).texOffs(0,0).addBox(-2,-8.5f,-1,4,1,5), PartPose.ZERO);
            root.addOrReplaceChild("tuft", CubeListBuilder.create().texOffs(0,26).addBox(-3,-9,4,6,6,6)
                    .texOffs(25,26).addBox(-2,-11,6,4,3,4), PartPose.ZERO);
            var head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0,16).addBox(-2.5f,-3,-4,5,5,4)
                    .texOffs(20,16).addBox(-1,0,-5,2,2,1), PartPose.offset(0,-7,-3));
            for (int side : new int[]{-1,1}) {
                head.addOrReplaceChild("ear" + side, CubeListBuilder.create().texOffs(29,16).addBox(-1,-6,-1,2,7,1),
                        PartPose.offsetAndRotation(1.5f*side,-2,-1,-.46f,0,.21f*side));
            }
        }
        for (int i = 0; i < 4; i++) {
            int side = (i % 2 == 0) ? -1 : 1;
            boolean front = i < 2;
            var leg = CubeListBuilder.create().texOffs(0,53);
            if (large) leg.addBox(-1.5f,0,-2,3,6,4);
            else if (front) leg.addBox(-1,0,-1,2,3,2);
            else leg.addBox(-1.5f,0,-2,3,5,4);
            root.addOrReplaceChild("leg" + i, leg, PartPose.offset(side*(large ? 4 : 2),
                    large ? -6 : front ? -3 : -5, (front ? -1 : 1)*(large ? 5 : 3)));
        }
        return LayerDefinition.create(mesh,64,64).bakeRoot();
    }

    @Override public ResourceLocation getTextureLocation(BrushAnimal animal) { return animal.boar() ? BOAR : HARE; }

    @Override public void render(BrushAnimal animal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var root = animal.boar() ? boar : hare;
        float age = animal.tickCount + partial;
        float gait = Mth.cos(animal.walkAnimation.position(partial)*.86f)*animal.walkAnimation.speed(partial);
        var head = root.getChild("head");
        head.yRot = Mth.clamp(Mth.wrapDegrees(animal.getYHeadRot()-yaw),-45f,45f)*Mth.DEG_TO_RAD;
        head.xRot = animal.getXRot()*Mth.DEG_TO_RAD + .045f*Mth.sin(age*.13f);
        for (int i=0; i<4; i++) {
            root.getChild("leg" + i).xRot = (i == 0 || i == 3 ? .65f : -.65f) * gait;
        }
        if (!animal.boar()) {
            root.getChild("tuft").visible = animal.tufted();
            head.getChild("ear1").xRot = -.43f + .14f*Mth.sin(age*.21f);
            head.getChild("ear-1").xRot = -.53f + .13f*Mth.sin(age*.21f + 1.5f);
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(-1,-1,1);
        root.render(pose, buffers.getBuffer(RenderType.entityCutout(getTextureLocation(animal))), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(animal,yaw,partial,pose,buffers,light);
    }
}
