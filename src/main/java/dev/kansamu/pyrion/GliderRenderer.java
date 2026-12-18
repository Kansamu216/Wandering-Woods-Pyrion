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
        body = model();
    }

    private static ModelPart model() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("back", CubeListBuilder.create().texOffs(0,0).addBox(-3,-3,-4,6,5,8), PartPose.ZERO);
        root.addOrReplaceChild("face", CubeListBuilder.create().texOffs(0,14).addBox(-3.04f,-5,-7,6.08f,5,5)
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
            root.addOrReplaceChild("fore"+s, CubeListBuilder.create().texOffs(42,14).addBox(-1,0,-1,2,3,2),
                    PartPose.offset(1.94f*s,1,-2.91f));
            root.addOrReplaceChild("hind"+s, CubeListBuilder.create().texOffs(42,14).addBox(-1,0,-1.5f,2,3,3),
                    PartPose.offset(1.94f*s,1,2.44f));
        }
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    @Override public ResourceLocation getTextureLocation(CanopyGlider animal) { return FUR; }
    @Override public void render(CanopyGlider animal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = WoodlandModel.idleTime(animal, animal.tickCount + partial);
        boolean glide = animal.spread();
        pose.pushPose();
        pose.translate(0,.25,0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        ForestEffects.glide(animal, partial, yaw, pose, buffers);
        pose.scale(-1,-1,1);
        float bank = Mth.clamp(Mth.wrapDegrees(animal.getYRot()-animal.yRotO)*.014f,-.22f,.22f);
        animate(body,glide,animal.carrying(),animal.walkAnimation.position(partial),
                animal.walkAnimation.speed(partial),age,bank);
        body.render(pose, buffers.getBuffer(RenderType.entityCutout(FUR)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(animal, yaw, partial, pose, buffers, light);
    }
    private static void animate(ModelPart body, boolean glide, boolean carrying,
                                float walk, float speed, float age, float bank) {
        float glideCycle = Mth.sin(age*.16f);
        float gait = speed * Mth.cos(walk*1.32f);
        body.zRot = glide ? bank : .035f*gait;
        body.getChild("tail").xRot = glide ? .08f + .09f*Mth.sin(age*.16f-.84f) : .86f + .14f*gait;
        body.getChild("tail").yRot = .14f * Mth.sin(age * .1f) - body.zRot;
        body.getChild("seed").visible = carrying;
        for (int s=-1;s<=1;s+=2) {
            var wing = body.getChild("wing"+s);
            wing.visible = glide;
            wing.zRot = s * (.06f*glideCycle - .14f) - .4f*body.zRot;
            var fore = body.getChild("fore"+s);
            var hind = body.getChild("hind"+s);
            fore.zRot = hind.zRot = glide ? -s * 1.24f : 0;
            fore.xRot = glide ? -.12f : s * .68f * gait;
            hind.xRot = glide ? .18f : -s * .68f * gait;
            body.getChild("ear"+s).zRot = s*(.25f + .08f*Mth.sin(age*.23f+s*.77f));
        }
    }
}
