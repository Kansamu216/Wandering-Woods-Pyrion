package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import dev.kansamu.pyrion.forge.entity.LossaEelEntity;
import dev.kansamu.pyrion.forge.entity.LossaGuardianEntity;
import dev.kansamu.pyrion.forge.entity.LossaMarlinEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Shared water rig with route-specific swim and attack poses. */
final class PyrionForgeAquaticBossModel<T extends PyrionBossEntity> extends HierarchicalModel<T> {
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart tailTip;
    private final ModelPart finLeft;
    private final ModelPart finRight;

    PyrionForgeAquaticBossModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        tail = body.getChild("tail");
        tailTip = tail.getChild("tail_tip");
        finLeft = body.getChild("fin_left");
        finRight = body.getChild("fin_right");
    }

    static LayerDefinition createBodyLayer() {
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
        root.getAllParts().forEach(ModelPart::resetPose);
        BossCombatController.Move move = entity.clientMove();
        float swim = ageInTicks * .24F + entity.getId() * .11F;
        float action = actionProgress(entity, move);
        boolean eel = entity instanceof LossaEelEntity;
        boolean marlin = entity instanceof LossaMarlinEntity;
        boolean guardian = entity instanceof LossaGuardianEntity;
        float motion = eel ? .62F : marlin ? .44F : .28F;
        float wave = Mth.sin(swim) * motion * (1F + action * .85F);

        body.y = Mth.sin(ageInTicks * .13F + entity.getId()) * .3F;
        body.yRot = eel && isOrbitMove(move) ? Mth.sin(swim * .45F) * .18F : 0F;
        body.xRot = Mth.clamp(headPitch * Mth.DEG_TO_RAD * .35F, -.65F, .65F);
        if (move == BossCombatController.Move.EEL_CHARGE
                || move == BossCombatController.Move.MARLIN_DASH
                || move == BossCombatController.Move.MARLIN_BREACH) {
            body.xRot -= .16F + action * .34F;
        }
        head.yRot = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD * .5F, -.8F, .8F);
        head.xRot = Mth.clamp(headPitch * Mth.DEG_TO_RAD * .25F, -.45F, .45F);
        tail.yRot = wave;
        tail.xRot = Mth.cos(swim * .8F) * .08F + action * (eel ? .16F : .08F);
        tailTip.yRot = Mth.sin(swim + 1F) * motion * .8F + wave * .45F;
        finLeft.zRot = .16F + Mth.sin(swim + 1F) * .12F + action * .16F;
        finRight.zRot = -.16F - Mth.sin(swim + 1F) * .12F - action * .16F;

        if (guardian) {
            float shell = entity.clientShield() > 1F || move == BossCombatController.Move.GUARD_SHELL
                    || move == BossCombatController.Move.GUARD_TIDE ? .18F : 0F;
            body.xRot += shell;
            finLeft.zRot -= shell * .6F;
            finRight.zRot += shell * .6F;
        }
        if (entity.clientDuoDown()) {
            body.xRot += .08F;
            finLeft.zRot *= .35F;
            finRight.zRot *= .35F;
        }
    }

    private static float actionProgress(PyrionBossEntity entity, BossCombatController.Move move) {
        if (move == BossCombatController.Move.IDLE) {
            return 0F;
        }
        float duration = Math.max(1F, move.duration() - 1F);
        float progress = Mth.clamp(entity.clientMoveAge() / duration, 0F, 1F);
        return Mth.sin(progress * Mth.PI);
    }

    private static boolean isOrbitMove(BossCombatController.Move move) {
        return move == BossCombatController.Move.EEL_COIL
                || move == BossCombatController.Move.EEL_ABYSS
                || move == BossCombatController.Move.EEL_REBOUND
                || move == BossCombatController.Move.MARLIN_SPIRAL;
    }
}
