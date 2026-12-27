package dev.kansamu.pyrion.forge.client.model;

import dev.kansamu.pyrion.forge.client.PyrionForgeClientModelLayers;
import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Stable readable boss silhouette shared by the Forge 1.20.1 boss renderers. */
public final class PyrionBossModel<T extends PyrionBossEntity> extends HierarchicalModel<T> {
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart armLeft;
    private final ModelPart armRight;
    private final ModelPart legLeft;
    private final ModelPart legRight;
    private final ModelPart crest;

    public PyrionBossModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        chest = body.getChild("chest");
        head = chest.getChild("head");
        armLeft = chest.getChild("arm_left");
        armRight = chest.getChild("arm_right");
        legLeft = body.getChild("leg_left");
        legRight = body.getChild("leg_right");
        crest = head.getChild("crest");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 0).addBox(-5.5F, -8F, -3.5F, 11F, 12F, 7F),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition chest = body.addOrReplaceChild("chest",
                CubeListBuilder.create().texOffs(0, 20).addBox(-6.5F, -7F, -4F, 13F, 9F, 8F),
                PartPose.offset(0F, -5F, 0F));
        PartDefinition head = chest.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 38).addBox(-4F, -5F, -4F, 8F, 8F, 8F)
                        .texOffs(32, 38).addBox(-4.5F, 1F, -4.5F, 9F, 3F, 9F),
                PartPose.offset(0F, -8F, 0F));
        head.addOrReplaceChild("crest",
                CubeListBuilder.create().texOffs(48, 0).addBox(-1.5F, -6F, -1.5F, 3F, 7F, 3F)
                        .texOffs(48, 10).addBox(-3F, -5F, -1F, 6F, 2F, 2F)
                        .texOffs(48, 14).addBox(-5F, -4F, -1F, 2F, 6F, 2F)
                        .texOffs(56, 14).addBox(3F, -4F, -1F, 2F, 6F, 2F),
                PartPose.offset(0F, -4F, 0F));
        chest.addOrReplaceChild("arm_left",
                CubeListBuilder.create().texOffs(40, 20).addBox(-2F, -1F, -2F, 4F, 12F, 4F),
                PartPose.offset(-7F, -4F, 0F));
        chest.addOrReplaceChild("arm_right",
                CubeListBuilder.create().texOffs(40, 20).addBox(-2F, -1F, -2F, 4F, 12F, 4F),
                PartPose.offset(7F, -4F, 0F));
        body.addOrReplaceChild("leg_left",
                CubeListBuilder.create().texOffs(0, 55).addBox(-2.5F, 0F, -2.5F, 5F, 10F, 5F),
                PartPose.offset(-3.2F, 4F, 0F));
        body.addOrReplaceChild("leg_right",
                CubeListBuilder.create().texOffs(0, 55).addBox(-2.5F, 0F, -2.5F, 5F, 10F, 5F),
                PartPose.offset(3.2F, 4F, 0F));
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
        boolean stag = entity instanceof CrownStagEntity;
        float walk = Mth.clamp(limbSwingAmount, 0F, 1F);
        float stride = limbSwing * (stag ? 0.56F : 0.72F);
        float breathing = Mth.sin(ageInTicks * 0.09F) * 0.04F;
        float recoil = Mth.clamp(entity.hurtTime / 10F, 0F, 1F) * 0.14F;
        body.y = 12F + breathing;
        chest.xRot = recoil - (stag ? 0.12F : 0.05F) * walk;
        chest.zRot = 0F;
        head.yRot = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD * 0.55F, -0.7F, 0.7F);
        head.xRot = Mth.clamp(headPitch * Mth.DEG_TO_RAD * 0.45F, -0.5F, 0.5F);
        head.z = stag ? -1.4F : 0F;
        if (stag) {
            armLeft.xRot = -0.34F + Mth.cos(stride) * 0.42F * walk + recoil;
            armRight.xRot = -0.34F + Mth.cos(stride + Mth.PI) * 0.42F * walk - recoil;
            armLeft.zRot = -0.12F;
            armRight.zRot = 0.12F;
            legLeft.xRot = 0.18F + Mth.cos(stride + Mth.PI) * 0.58F * walk;
            legRight.xRot = 0.18F + Mth.cos(stride) * 0.58F * walk;
        } else {
            armLeft.xRot = -0.18F + Mth.cos(stride) * 0.75F * walk + recoil;
            armRight.xRot = 0.18F - Mth.cos(stride) * 0.75F * walk - recoil;
            armLeft.zRot = -0.08F * walk;
            armRight.zRot = 0.08F * walk;
            legLeft.xRot = Mth.cos(stride) * 0.85F * walk;
            legRight.xRot = Mth.cos(stride + Mth.PI) * 0.85F * walk;
        }
        crest.xRot = Mth.sin(ageInTicks * 0.13F) * 0.035F + recoil * 0.5F;
    }
}
