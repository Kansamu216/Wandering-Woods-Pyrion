package dev.kansamu.pyrion.forge.client.model;

import dev.kansamu.pyrion.forge.entity.WoodlandFaunaEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Small four-legged silhouette for the Forge woodland fauna slice. */
public final class PyrionFaunaModel extends HierarchicalModel<WoodlandFaunaEntity> {
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart legLeft;
    private final ModelPart legRight;
    private final ModelPart legBackLeft;
    private final ModelPart legBackRight;
    private final ModelPart earLeft;
    private final ModelPart earRight;

    public PyrionFaunaModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        legLeft = body.getChild("leg_left");
        legRight = body.getChild("leg_right");
        legBackLeft = body.getChild("leg_back_left");
        legBackRight = body.getChild("leg_back_right");
        earLeft = head.getChild("ear_left");
        earRight = head.getChild("ear_right");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -4F, -6F, 8F, 8F, 12F),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition head = body.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 20).addBox(-3.5F, -3F, -5F, 7F, 6F, 6F),
                PartPose.offset(0F, -2F, -6F));
        head.addOrReplaceChild("ear_left", CubeListBuilder.create().texOffs(28, 20)
                .addBox(-1F, -3F, -1F, 2F, 3F, 2F), PartPose.offset(-2.6F, -2F, 0F));
        head.addOrReplaceChild("ear_right", CubeListBuilder.create().texOffs(28, 20)
                .addBox(-1F, -3F, -1F, 2F, 3F, 2F), PartPose.offset(2.6F, -2F, 0F));
        body.addOrReplaceChild("leg_left", leg(), PartPose.offset(-2.4F, 4F, -3.5F));
        body.addOrReplaceChild("leg_right", leg(), PartPose.offset(2.4F, 4F, -3.5F));
        body.addOrReplaceChild("leg_back_left", leg(), PartPose.offset(-2.4F, 4F, 3.5F));
        body.addOrReplaceChild("leg_back_right", leg(), PartPose.offset(2.4F, 4F, 3.5F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static CubeListBuilder leg() {
        return CubeListBuilder.create().texOffs(32, 0).addBox(-1.4F, 0F, -1.4F, 2.8F, 7F, 2.8F);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(WoodlandFaunaEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        root().getAllParts().forEach(ModelPart::resetPose);
        float stride = limbSwing * 0.85F;
        float walk = Mth.clamp(limbSwingAmount, 0F, 1F);
        body.y = 12F + Mth.sin(ageInTicks * 0.12F) * 0.12F;
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.65F;
        head.xRot = headPitch * Mth.DEG_TO_RAD * 0.35F;
        legLeft.xRot = Mth.cos(stride) * 0.9F * walk;
        legBackRight.xRot = legLeft.xRot;
        legRight.xRot = Mth.cos(stride + Mth.PI) * 0.9F * walk;
        legBackLeft.xRot = legRight.xRot;
        earLeft.zRot = -0.08F + Mth.sin(ageInTicks * 0.17F) * 0.06F;
        earRight.zRot = 0.08F - Mth.sin(ageInTicks * 0.17F) * 0.06F;
    }
}
