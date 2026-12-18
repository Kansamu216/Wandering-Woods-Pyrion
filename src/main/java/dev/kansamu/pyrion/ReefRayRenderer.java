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

final class ReefRayRenderer extends EntityRenderer<ReefRay> {
    private static final ResourceLocation SKIN = Pyrion.id("textures/entity/reef_ray.png");
    private static final RenderType MARKINGS = RenderType.eyes(Pyrion.id("textures/entity/reef_ray_glow.png"));
    private final ModelPart body;
    private final ModelPart[] wings = new ModelPart[2];
    private final ModelPart tail;

    ReefRayRenderer(EntityRendererProvider.Context context) {
        super(context);
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-6,-2,-9,12,4,17)
                .texOffs(0,22).addBox(-4,-1.5f,8,8,3,5)
                .texOffs(30,22).addBox(-1,-4,4,2,2,5), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0,32).addBox(-1,-1,0,2,2,9)
                .texOffs(0,45).addBox(-.5f,-.5f,9,1,1,15), PartPose.offset(0,0,13));
        for (int side : new int[]{-1,1}) {
            root.addOrReplaceChild("horn" + side, CubeListBuilder.create().texOffs(45,22)
                    .addBox(-1,-1,-5,2,2,5).texOffs(45,30).addBox(-1,-2,-6,2,3,1),
                    PartPose.offset(4 * side,0,-9));
            root.addOrReplaceChild("eye" + side, CubeListBuilder.create().texOffs(58,0)
                    .addBox(-1,-1,-1,2,2,1), PartPose.offset(5 * side,-1,-9));
            var joint = root;
            for (int i = 0; i < 4; i++) {
                int span = 7;
                int chord = 15 - 3 * i;
                float height = 2.6f - .52f * i;
                var fin = CubeListBuilder.create().texOffs(64, i * 21).mirror(side < 0)
                        .addBox(side < 0 ? -span : 0, -height / 2, -7 + 3 * i, span, height, chord);
                joint = joint.addOrReplaceChild("fin" + side + "_" + i, fin,
                        PartPose.offset(side * (i == 0 ? 6 : span),0,0));
            }
        }
        body = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        tail = body.getChild("tail");
        wings[0] = body.getChild("fin-1_0");
        wings[1] = body.getChild("fin1_0");
    }

    @Override public ResourceLocation getTextureLocation(ReefRay ray) { return SKIN; }

    @Override public void render(ReefRay ray, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float beat = (ray.tickCount + partial) * .075f;
        for (int index = 0; index < wings.length; index++) {
            int sign = index == 0 ? -1 : 1;
            var part = wings[index];
            for (int i = 0; i < 4; i++) {
                part.zRot = sign * (.18f * Mth.sin(beat - i * .7f) - .04f);
                if (i < 3) part = part.getChild("fin" + sign + "_" + (i + 1));
            }
        }
        tail.yRot = Mth.sin(beat * .68f) * .12f;
        tail.xRot = -.09f + .055f * Mth.sin(beat - 1.5f);
        pose.pushPose();
        pose.translate(0, .55, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        float climb = -Mth.lerp(partial, ray.xRotO, ray.getXRot());
        float bank = Mth.clamp(Mth.wrapDegrees(ray.getYRot() - ray.yRotO) * 5, -10, 10);
        pose.mulPose(Axis.XP.rotationDegrees(climb + 2 * Mth.sin(beat + .6f)));
        pose.mulPose(Axis.ZP.rotationDegrees(bank));
        pose.scale(-2.65f,-2.65f,2.65f);
        int ambient = LightTexture.pack(Math.max(6, LightTexture.block(light)), LightTexture.sky(light));
        body.render(pose, buffers.getBuffer(RenderType.entityCutout(SKIN)), ambient, OverlayTexture.NO_OVERLAY);
        body.render(pose, buffers.getBuffer(MARKINGS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(ray, yaw, partial, pose, buffers, light);
    }
}
