package dev.kansamu.pyrion;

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

final class GoldsailRenderer extends EntityRenderer<Goldsail> {
    private static final ResourceLocation SKIN = Pyrion.id("textures/entity/goldsail.png");
    private final ModelPart body;
    private final ModelPart tail;
    private final ModelPart sail;
    private final ModelPart left;
    private final ModelPart right;

    GoldsailRenderer(EntityRendererProvider.Context context) {
        super(context);
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("flank", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5f,-3,-5,3,6,9)
                .texOffs(25,0).addBox(-1,-1,-6,2,2,1), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0,16)
                .addBox(0,-3,0,0,6,5), PartPose.offset(0,0,4));
        root.addOrReplaceChild("sail", CubeListBuilder.create().texOffs(10,15)
                .addBox(0,-5,0,0,5,10), PartPose.offset(0,-3,-3));
        for (int side : new int[]{-1, 1}) {
            root.addOrReplaceChild("fin" + side, CubeListBuilder.create().texOffs(0,26)
                    .addBox(0,0,0,0,2,4), PartPose.offset(1.5f * side,.5f,-2));
        }
        body = LayerDefinition.create(mesh, 32, 32).bakeRoot();
        tail = body.getChild("tail");
        sail = body.getChild("sail");
        left = body.getChild("fin-1");
        right = body.getChild("fin1");
    }

    @Override public ResourceLocation getTextureLocation(Goldsail fish) { return SKIN; }

    @Override public void render(Goldsail fish, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float beat = (fish.tickCount + partial) * .41f + fish.getId();
        float effort = Mth.clamp((float)fish.getDeltaMovement().length() * 4, .18f, 1);
        tail.yRot = (.29f + effort * .54f) * Mth.sin(beat);
        sail.yRot = .08f * Mth.sin(beat - .8f);
        left.yRot = -.48f + .24f * Mth.sin(beat + 1.6f);
        right.yRot = -left.yRot;
        pose.pushPose();
        pose.translate(0, fish.getBbHeight() / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-fish.getViewXRot(partial)));
        if (!fish.isInWater()) pose.mulPose(Axis.ZP.rotationDegrees(90));
        pose.scale(-1.12f, -1.12f, 1.12f);
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN));
        int scales = LightTexture.pack(Math.max(9, LightTexture.block(light)), LightTexture.sky(light));
        int crest = LightTexture.pack(Math.max(13, LightTexture.block(light)), LightTexture.sky(light));
        sail.visible = false;
        body.render(pose, out, scales, OverlayTexture.NO_OVERLAY);
        sail.visible = true;
        sail.render(pose, out, crest, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(fish, yaw, partial, pose, buffers, light);
    }
}
