package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Short legs, a tapering striped muzzle and shelf fungi tucked into the back fur. */
final class BadgerRenderer extends EntityRenderer<MossBadger> {
    private static final ResourceLocation FUR = Pyrion.id("textures/entity/bark_boar.png");
    private static final ResourceLocation PALE = Pyrion.id("textures/entity/silk_hare.png");
    private final ModelPart model;

    BadgerRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .42f;
        model = model();
    }

    private static ModelPart model() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("coat", CubeListBuilder.create().texOffs(0,0).addBox(-5,-10,-6,10,7,14)
                .texOffs(0,1).addBox(-2,-7,8,4,3,5)
                .texOffs(1,2).addBox(-3.5f,-10.7f,-5,7,1,7).texOffs(0,0).addBox(-1.5f,-6.5f,13,3,2,1), PartPose.ZERO);
        var head = root.addOrReplaceChild("mask", CubeListBuilder.create().texOffs(0,0).addBox(-4,-3,-5,8,6,5)
                .texOffs(0,0).addBox(-2,-1,-8,4,3,3), PartPose.offset(0,-6,-5));
        for (int side : new int[]{-1, 1}) {
            head.addOrReplaceChild("ear" + side, CubeListBuilder.create().texOffs(4,4).addBox(-1,-2,0,2,3,2),
                    PartPose.offsetAndRotation(side*3,-2,-2,.2f,0,side*.32f));
        }
        root.addOrReplaceChild("stripe", CubeListBuilder.create().texOffs(1,28).addBox(-1,-3.2f,-5.1f,2,3,5)
                .texOffs(2,30).addBox(-1,-1.2f,-7.8f,2,1,3)
                .texOffs(2,29).addBox(-4.1f,.2f,-5.1f,2,2,5)
                .texOffs(2,29).addBox(2.1f,.2f,-5.1f,2,2,5), PartPose.offset(0,-6,-5));
        root.addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(3,29).addBox(-3,-1.3f,-5.2f,1,1,1)
                .texOffs(3,29).addBox(2,-1.3f,-5.2f,1,1,1), PartPose.offset(0,-6,-5));
        root.addOrReplaceChild("mantle", CubeListBuilder.create().texOffs(0,26).addBox(-4,-10.5f,-4,8,2,10),PartPose.ZERO);
        root.addOrReplaceChild("caps", CubeListBuilder.create().texOffs(2,28).addBox(1,-11.4f,2,4,1,3)
                .texOffs(1,27).addBox(-5,-10.8f,-2,3,1,3),PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            root.addOrReplaceChild("foot" + i, CubeListBuilder.create().texOffs(0,4).addBox(-1.5f,0,-2,3,4,3),
                    PartPose.offset(i%2 == 0 ? -3 : 3,-4,i < 2 ? -4 : 6));
        }
        return LayerDefinition.create(mesh,64,64).bakeRoot();
    }

    @Override public ResourceLocation getTextureLocation(MossBadger animal) { return FUR; }

    @Override public void render(MossBadger animal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float cycle = animal.walkAnimation.position(partial) * 1.1f;
        float speed = animal.walkAnimation.speed(partial);
        float age = WoodlandModel.idleTime(animal, animal.tickCount + partial);
        float look = Mth.rotLerp(partial, animal.yHeadRotO, animal.yHeadRot);
        float pitch = Mth.lerp(partial, animal.xRotO, animal.getXRot());
        float meal = animal.mealPose(partial);
        animate(model, cycle, speed, age, Mth.wrapDegrees(look - yaw) * (1 - .75f * meal),
                pitch * (1 - meal) + animal.chew(partial) * Mth.RAD_TO_DEG, meal);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(-1,-1,1);
        var dark = buffers.getBuffer(RenderType.entityCutout(FUR));
        model.getChild("coat").render(pose, dark, light, OverlayTexture.NO_OVERLAY, 0xff8899a5);
        model.getChild("mask").render(pose, dark, light, OverlayTexture.NO_OVERLAY, 0xff505364);
        for (int i = 0; i < 4; i++) {
            model.getChild("foot" + i).render(pose, dark, light, OverlayTexture.NO_OVERLAY, 0xff494752);
        }
        var pale = buffers.getBuffer(RenderType.entityCutout(PALE));
        model.getChild("stripe").render(pose, pale, light, OverlayTexture.NO_OVERLAY);
        model.getChild("mantle").render(pose, pale, light, OverlayTexture.NO_OVERLAY, 0xff638066);
        model.getChild("caps").render(pose, pale, light, OverlayTexture.NO_OVERLAY, 0xffffb657);
        model.getChild("eyes").render(pose, pale, light, OverlayTexture.NO_OVERLAY, 0xffffc669);
        pose.popPose();
        super.render(animal, yaw, partial, pose, buffers, light);
    }

    private static void animate(ModelPart model, float cycle, float speed, float age, float look, float pitch, float meal) {
        float gait = Mth.cos(cycle) * speed;
        float lift = -.37f * gait * gait;
        var coat = model.getChild("coat");
        coat.y = lift;
        coat.zRot = -.054f * gait;
        model.getChild("mantle").copyFrom(coat);
        model.getChild("caps").copyFrom(coat);
        var head = model.getChild("mask");
        head.y = -6 + lift;
        head.yRot = Mth.clamp(look, -44, 44) * Mth.DEG_TO_RAD;
        float sniff = Math.max(0, Mth.sin(age * .09f)) * (1 - speed) * (1 - meal);
        head.xRot = pitch * Mth.DEG_TO_RAD + .14f + .12f * sniff * (1 + Mth.sin(age * .46f));
        model.getChild("stripe").copyFrom(head);
        model.getChild("eyes").copyFrom(head);
        for (int i = 0; i < 4; i++) {
            var leg = model.getChild("foot" + i);
            int side = i == 0 || i == 3 ? 1 : -1;
            leg.xRot = side * .63f * gait;
            leg.y = -4 - .63f * speed * Math.max(0, side * Mth.sin(cycle));
        }
    }
}
