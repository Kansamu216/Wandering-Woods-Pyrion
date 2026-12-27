package dev.kansamu.pyrion.forge.client.model;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Shared water silhouette with a segmented tail and fin-driven motion. */
public final class PyrionAquaticModel<T extends LivingEntity> extends HierarchicalModel<T> {
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart tailTip;
    private final ModelPart finLeft;
    private final ModelPart finRight;

    public PyrionAquaticModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        tail = body.getChild("tail");
        tailTip = tail.getChild("tail_tip");
        finLeft = body.getChild("fin_left");
        finRight = body.getChild("fin_right");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -3F, -7F, 8F, 6F, 14F),
                PartPose.offset(0F, 0F, 0F));
        body.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 20).addBox(-4.5F, -3.5F, -5F, 9F, 7F, 6F)
                        .texOffs(32, 20).addBox(-4F, -2F, -7F, 8F, 4F, 3F),
                PartPose.offset(0F, 0F, -7F));
        PartDefinition tail = body.addOrReplaceChild("tail",
                CubeListBuilder.create().texOffs(0, 35).addBox(-3F, -2.5F, 0F, 6F, 5F, 9F),
                PartPose.offset(0F, 0F, 6F));
        tail.addOrReplaceChild("tail_tip",
                CubeListBuilder.create().texOffs(30, 35).addBox(-1.5F, -1.5F, 0F, 3F, 3F, 8F),
                PartPose.offset(0F, 0F, 8F));
        body.addOrReplaceChild("fin_left",
                CubeListBuilder.create().texOffs(44, 0).addBox(0F, -1F, -3F, 7F, 2F, 6F),
                PartPose.offset(3F, 0F, 0F));
        body.addOrReplaceChild("fin_right",
                CubeListBuilder.create().texOffs(44, 0).addBox(-7F, -1F, -3F, 7F, 2F, 6F),
                PartPose.offset(-3F, 0F, 0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        root().getAllParts().forEach(ModelPart::resetPose);
        float swim = ageInTicks * 0.32F + entity.getId() * 0.11F;
        float motion = 0.18F + Mth.clamp(limbSwingAmount, 0F, 1F) * 0.45F;
        body.xRot = headPitch * Mth.DEG_TO_RAD * 0.3F;
        body.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.25F;
        body.zRot = Mth.sin(swim * 0.7F) * motion * 0.35F;
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.55F;
        tail.yRot = Mth.sin(swim) * motion;
        tail.xRot = Mth.cos(swim * 0.8F) * motion * 0.24F;
        tailTip.yRot = Mth.sin(swim + 0.5F) * motion * 1.2F;
        tailTip.xRot = Mth.cos(swim + 0.6F) * motion * 0.35F;
        finLeft.zRot = 0.28F + Mth.sin(swim + 0.4F) * 0.25F;
        finRight.zRot = -0.28F - Mth.sin(swim + 0.4F) * 0.25F;
        finLeft.yRot = 0.18F + Mth.cos(swim) * 0.12F;
        finRight.yRot = -0.18F - Mth.cos(swim) * 0.12F;
    }
}
