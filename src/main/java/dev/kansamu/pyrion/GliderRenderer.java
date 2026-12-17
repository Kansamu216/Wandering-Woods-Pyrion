package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class GliderRenderer extends EntityRenderer<CanopyGlider> {
    private static final ResourceLocation FUR = Pyrion.id("textures/entity/pouch_glider.png");
    private final ModelPart body;

    GliderRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .29f;
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("back", CubeListBuilder.create().texOffs(0,0).addBox(-3,-3,-4,6,5,8), PartPose.ZERO);
        root.addOrReplaceChild("face", CubeListBuilder.create().texOffs(0,14).addBox(-3,-5,-7,6,5,5)
                .texOffs(24,15).addBox(-1,-2,-8,2,2,1), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0,26).addBox(-2,-2,0,4,3,8)
                .texOffs(25,26).addBox(-2.5f,-2.5f,6,5,4,5)
                .texOffs(25,26).addBox(-1.5f,-2,11,3,3,2), PartPose.offset(0,0,3));
        root.addOrReplaceChild("seed", CubeListBuilder.create().texOffs(24,19).addBox(-1.5f,0,-7,3,3,3), PartPose.ZERO);
        for (int s : new int[]{-1,1}) {
            root.addOrReplaceChild("ear"+s, CubeListBuilder.create().texOffs(34,15).addBox(-1,-2,0,2,3,1), PartPose.offset(2*s,-4,-5));
            root.addOrReplaceChild("wing"+s, CubeListBuilder.create().texOffs(30,0).mirror(s<0)
                    .addBox(s<0?-5:0,0,-4,5,1,8)
                    .texOffs(31,0).addBox(s<0?-6:5,.1f,-3,1,.8f,5).texOffs(30,0).addBox(s<0?-4:1,.04f,4,3,.92f,1), PartPose.offset(2*s,-1,0));
            root.addOrReplaceChild("feet"+s, CubeListBuilder.create().texOffs(42,14).addBox(-1,0,-4,2,3,2)
                    .texOffs(42,14).addBox(-1,0,1,2,3,3), PartPose.offset(2*s,1,0));
        }
        body = LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    @Override public ResourceLocation getTextureLocation(CanopyGlider animal) { return FUR; }
    @Override public void render(CanopyGlider animal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = animal.tickCount + partial;
        boolean glide = animal.spread();
        pose.pushPose();
        pose.translate(0,.25,0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        ForestEffects.glide(animal, partial, yaw, pose, buffers);
        pose.scale(-1,-1,1);
        body.getChild("tail").xRot = (glide ? .08f : .86f) + .11f * Mth.sin(age * .15f);
        body.getChild("tail").yRot = .18f * Mth.sin(age * .1f);
        body.getChild("seed").visible = animal.carrying();
        for (int s : new int[]{-1,1}) {
            var wing = body.getChild("wing"+s);
            wing.visible = glide;
            wing.zRot = s * (.08f * Mth.cos(age*.45f) - .12f);
            var feet = body.getChild("feet"+s);
            feet.zRot = glide ? -s * 1.24f : 0;
            feet.xRot = glide ? 0 : s * animal.walkAnimation.speed(partial) * Mth.cos(age*.7f);
            body.getChild("ear"+s).zRot = s*(.25f + .11f * Mth.sin(age*.32f));
        }
        body.render(pose, buffers.getBuffer(RenderType.entityCutout(FUR)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(animal, yaw, partial, pose, buffers, light);
    }
}
