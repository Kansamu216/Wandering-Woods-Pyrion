package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.entity.ForgeGolemEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Shared land rig for the Crown Stag and Forge Golem routes. */
final class PyrionForgeLandBossModel<T extends PyrionBossEntity> extends HierarchicalModel<T> {
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart armLeft;
    private final ModelPart armRight;
    private final ModelPart legLeft;
    private final ModelPart legRight;
    private final ModelPart crest;

    PyrionForgeLandBossModel(ModelPart root) {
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

    static LayerDefinition createBodyLayer() {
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
        root.getAllParts().forEach(ModelPart::resetPose);
        BossCombatController.Move move = entity.clientMove();
        boolean stag = entity instanceof CrownStagEntity;
        boolean golem = entity instanceof ForgeGolemEntity;
        float walk = Mth.clamp(limbSwingAmount, 0F, 1F);
        float stride = limbSwing * (stag ? .56F : .72F);
        float breathing = Mth.sin(ageInTicks * .09F) * .04F;
        float action = actionProgress(entity, move);
        float recoil = Mth.clamp(entity.hurtTime / 10F, 0F, 1F) * .14F;
        float guard = entity.clientShield() > 1F || isShielded(move) ? .12F : 0F;
        float exposed = isExposed(move) ? .18F : 0F;

        body.y = 12F + breathing - exposed * Mth.sin(ageInTicks * .18F);
        chest.xRot = recoil - (stag ? .12F : .05F) * walk + action * (golem ? -.2F : -.12F) + guard;
        head.yRot = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD * .55F, -.7F, .7F);
        head.xRot = Mth.clamp(headPitch * Mth.DEG_TO_RAD * .45F, -.5F, .5F) - action * .08F;
        head.z = stag ? -1.4F : 0F;

        if (stag) {
            armLeft.xRot = -.34F + Mth.cos(stride) * .42F * walk + recoil - action * .32F;
            armRight.xRot = -.34F + Mth.cos(stride + Mth.PI) * .42F * walk - recoil - action * .32F;
            armLeft.zRot = -.12F;
            armRight.zRot = .12F;
            legLeft.xRot = .18F + Mth.cos(stride + Mth.PI) * .58F * walk - action * .15F;
            legRight.xRot = .18F + Mth.cos(stride) * .58F * walk - action * .15F;
        } else {
            float swing = golem ? .75F : .62F;
            armLeft.xRot = -.18F + Mth.cos(stride) * swing * walk + recoil - action * .85F;
            armRight.xRot = .18F - Mth.cos(stride) * swing * walk - recoil + action * .85F;
            armLeft.zRot = -.08F * walk - action * .12F;
            armRight.zRot = .08F * walk + action * .12F;
            legLeft.xRot = Mth.cos(stride) * .85F * walk;
            legRight.xRot = Mth.cos(stride + Mth.PI) * .85F * walk;
        }
        crest.xRot = Mth.sin(ageInTicks * .13F) * .035F + recoil * .5F + action * .12F;
        crest.zRot = entity.clientEnraged() ? Mth.sin(ageInTicks * .19F) * .08F : 0F;
    }

    private static float actionProgress(PyrionBossEntity entity, BossCombatController.Move move) {
        if (move == BossCombatController.Move.IDLE) {
            return 0F;
        }
        float duration = Math.max(1F, move.duration() - 1F);
        float progress = Mth.clamp(entity.clientMoveAge() / duration, 0F, 1F);
        float pulse = Mth.sin(progress * Mth.PI);
        if (move == BossCombatController.Move.STAG_RECOVER
                || move == BossCombatController.Move.GOLEM_RECOVER) {
            return .35F * (1F - progress);
        }
        return pulse;
    }

    private static boolean isShielded(BossCombatController.Move move) {
        return move == BossCombatController.Move.STAG_EVOLVE
                || move == BossCombatController.Move.STAG_RENEW
                || move == BossCombatController.Move.GOLEM_UNSEAL
                || move == BossCombatController.Move.GOLEM_INFUSE
                || move == BossCombatController.Move.GOLEM_OVERDRIVE;
    }

    private static boolean isExposed(BossCombatController.Move move) {
        return move == BossCombatController.Move.EXPOSED
                || move == BossCombatController.Move.GOLEM_VALVE_BREAK;
    }
}
