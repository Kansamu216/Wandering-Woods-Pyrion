package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.entity.TrenchjawEntity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class TrenchjawRenderer extends EntityRenderer<TrenchjawEntity> {
    private final ResourceLocation skin = MainlineSkins.TRENCHJAW.skin();
    private final ModelPart body = LayerDefinition.create(trenchjaw(), 64, 32).bakeRoot();

    TrenchjawRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .27f;
    }

    private static MeshDefinition trenchjaw() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-3.5f, -4, -5, 7, 7, 10), PartPose.ZERO);
        root.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(36, 0).addBox(-3.5f, 0, -6, 7, 2, 6)
                .texOffs(36, 10).addBox(-3, -2, -6, 1, 2, 1).addBox(2, -2, -6, 1, 2, 1), PartPose.offset(0, 2, 0));
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(24, 17)
                .addBox(0, -4, 0, 0, 8, 6), PartPose.offset(0, 0, 5));
        root.addOrReplaceChild("lure", CubeListBuilder.create().texOffs(9, 18)
                .addBox(-.5f, -4, -.5f, 1, 4, 1).texOffs(14, 18).addBox(-1, -5, -1, 2, 2, 2),
                PartPose.offset(0, -4, -3));
        for (int side : new int[]{-1, 1}) {
            root.addOrReplaceChild("eye" + side, CubeListBuilder.create().texOffs(0, 18)
                    .addBox(-1, -1, -1, 2, 2, 2), PartPose.offset(3.5f * side, -1.5f, -3));
            root.addOrReplaceChild("fin" + side, CubeListBuilder.create().texOffs(38, 17)
                    .addBox(0, -1, 0, 0, 3, 5), PartPose.offset(3.5f * side, 0, -1));
        }
        return mesh;
    }

    @Override public ResourceLocation getTextureLocation(TrenchjawEntity animal) { return skin; }

    @Override public void render(TrenchjawEntity animal, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float phase = (animal.tickCount + partial) * .31f + animal.getId();
        if (animal.isInvisible()) return;
        boolean warning = animal.clientAttackState() != TrenchjawEntity.ATTACK_IDLE || animal.isAggressive();
        body.getChild("tail").yRot = (warning ? .83f : .47f) * Mth.sin(phase * 1.5f);
        body.getChild("jaw").xRot = warning ? .48f : .07f + .04f * Mth.sin(phase);
        body.getChild("lure").xRot = .65f + .17f * Mth.sin(phase);
        body.getChild("lure").visible = false;
        body.getChild("fin1").yRot = .55f + .17f * Mth.sin(phase);
        body.getChild("fin-1").yRot = -body.getChild("fin1").yRot;
        pose.pushPose();
        pose.translate(0, animal.getBbHeight() / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-animal.getViewXRot(partial)));
        pose.scale(-1, -1, 1);
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
        int glow = LightTexture.pack(Math.max(6, LightTexture.block(light)), LightTexture.sky(light));
        body.render(pose, out, glow, OverlayTexture.NO_OVERLAY);
        {
            var bulb = body.getChild("lure");
            bulb.visible = true;
            bulb.render(pose, out, warning ? LightTexture.FULL_BRIGHT : LightTexture.pack(10, 0), OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
        super.render(animal, yaw, partial, pose, buffers, light);
    }
}
