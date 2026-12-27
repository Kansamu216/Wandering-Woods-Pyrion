package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.entity.TrenchjawEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Trenchjaw model with a server-synchronized windup and lunge pose. */
final class PyrionForgeTrenchjawClientModel extends HierarchicalModel<TrenchjawEntity> {
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart jaw;
    private final ModelPart tail;
    private final ModelPart fin;

    PyrionForgeTrenchjawClientModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        jaw = body.getChild("jaw");
        tail = body.getChild("tail");
        fin = body.getChild("fin");
    }

    static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, -2.5F, -5F, 6F, 5F, 10F)
                        .texOffs(32, 0).addBox(-2F, -2F, -8F, 4F, 4F, 4F),
                PartPose.offset(0F, 0F, 0F));
        body.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 16)
                .addBox(-2.5F, 0F, -5F, 5F, 1.5F, 5F), PartPose.offset(0F, 1.2F, -5F));
        body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(24, 16)
                .addBox(-2F, -2F, 0F, 4F, 4F, 7F), PartPose.offset(0F, 0F, 4F));
        body.addOrReplaceChild("fin", CubeListBuilder.create().texOffs(46, 0)
                .addBox(-.5F, -4F, -2F, 1F, 4F, 4F), PartPose.offset(0F, -2F, 0F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(TrenchjawEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float swim = ageInTicks * .38F + entity.getId() * .09F;
        int state = entity.clientAttackState();
        float windup = state == TrenchjawEntity.ATTACK_WINDUP ? .22F : 0F;
        float lunge = state == TrenchjawEntity.ATTACK_LUNGE ? .42F : 0F;
        body.xRot = Mth.clamp(headPitch * Mth.DEG_TO_RAD * .2F, -.35F, .35F) - lunge;
        body.yRot = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD * .25F, -.4F, .4F);
        tail.yRot = Mth.sin(swim) * (.34F + lunge * .35F);
        tail.xRot = Mth.cos(swim * .8F) * .08F;
        jaw.xRot = windup + lunge + Mth.sin(ageInTicks * .3F) * .04F;
        fin.zRot = .16F + Mth.sin(swim + 1F) * .12F + lunge * .3F;
    }
}
