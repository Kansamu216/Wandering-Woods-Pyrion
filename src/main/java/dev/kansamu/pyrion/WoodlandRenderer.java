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

/** Six walking legs share a gait. Head and forelimbs have separate local pivots. */
final class WoodlandRenderer extends EntityRenderer<WoodlandFauna> {
    private static final ResourceLocation SKIN = Pyrion.id("textures/entity/woodland_fauna.png");
    private final ModelPart crab = model(true);
    private final ModelPart beetle = model(false);

    WoodlandRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .24f;
    }

    @Override public ResourceLocation getTextureLocation(WoodlandFauna animal) {
        return SKIN;
    }

    private static ModelPart model(boolean crab) {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var shell = CubeListBuilder.create();
        if (crab) {
            shell.texOffs(0, 0).addBox(-4, -4, -3, 8, 3, 7)
                    .texOffs(0,0).addBox(-4.35f,-3.4f,-2,8.7f,1.4f,5);
        } else {
            shell.texOffs(32, 0).addBox(-3.5f, -4, -3, 7, 3, 7)
                    .texOffs(32, 12).addBox(-3, -5, -2, 6, 1, 6)
                    .texOffs(32,12).addBox(-2.4f,-5.5f,-1,2.1f,.5f,4).texOffs(32,12).addBox(.3f,-5.5f,-1,2.1f,.5f,4);
        }
        var body = root.addOrReplaceChild("body", shell, PartPose.ZERO);
        if (crab) {
            body.addOrReplaceChild("clay", CubeListBuilder.create()
                    .texOffs(0, 12).addBox(-3.5f, -6, -2, 7, 2, 6)
                    .texOffs(0, 22).addBox(-4, -7, -2.5f, 8, 1, 7)
                    .texOffs(0, 32).addBox(-3, -7.3f, -1.5f, 6, .3f, 5)
                    .texOffs(32, 48).addBox(-1, -8.3f, 0, 2, 1, 2), PartPose.ZERO);
            // Upside-down pot, with a flared rim resting on the shoulders.
            body.addOrReplaceChild("pot", CubeListBuilder.create()
                    .texOffs(0, 22).addBox(-4, -5, -2.5f, 8, 1, 7)
                    .texOffs(0, 0).addBox(-3, -8, -2, 6, 3, 6)
                    .texOffs(0, 12).addBox(-2.5f, -9, -1.5f, 5, 1, 5)
                    .texOffs(8, 44).addBox(-.5f, -9.1f, .5f, 1, .1f, 1), PartPose.ZERO);
        }
        var face = CubeListBuilder.create();
        if (!crab) face.texOffs(32, 22).addBox(-3, -2, -2.5f, 6, 3, 3);
        for (int side = -1; side <= 1; side += 2) {
            float eye = 2 * side - .5f;
            if (crab) face.texOffs(0, 44).addBox(eye, -2, -.5f, 1, 2, 1);
            face.texOffs(8, 44).addBox(eye, crab ? -3 : -1.5f, crab ? -.6f : -3, 1, 1, 1);
            if (crab) {
                int width = side > 0 ? 3 : 2;
                body.addOrReplaceChild("arm" + side, CubeListBuilder.create()
                        .texOffs(0, 50).addBox(-1, -.5f, -2, 2, 1, 3)
                        .texOffs(12, 50).addBox(-width * .5f, -1.5f, -3.5f, width, 3, 2)
                        .texOffs(0, 44).addBox(-.5f, -1.5f, -4.5f, 1, 1, 1)
                        .texOffs(0, 44).addBox(-.5f, .5f, -4.5f, 1, 1, 1),
                        PartPose.offset(side * 4, -2.5f, -2));
            } else {
                body.addOrReplaceChild("wing" + side, CubeListBuilder.create()
                        .texOffs(32, 32).mirror(side < 0).addBox(-1.5f, -1, 0, 3, 2, 6),
                        PartPose.offset(side * 1.6f, -5, -1.5f));
            }
            for (int pair = 0; pair < 3; pair++) {
                root.addOrReplaceChild("leg" + side + pair, CubeListBuilder.create()
                        .texOffs(crab ? 0 : 32, 56).addBox(side < 0 ? -3 : 0, -.5f, -.5f, 3, 1, 1)
                        .texOffs(crab ? 10 : 42, 56).addBox(side * 2.5f - .5f, .5f, -.5f, 1, 1, 1),
                        PartPose.offset(side * 3, -1.5f, (pair - 1) * 2));
            }
        }
        var head = body.addOrReplaceChild("head", face, PartPose.offset(0, -3, -3));
        if (!crab) for (int side = -1; side <= 1; side += 2) {
            head.addOrReplaceChild("feeler" + side, CubeListBuilder.create()
                    .texOffs(32, 56).addBox(-.3f, -.3f, -2.5f, .6f, .6f, 2.5f)
                    .texOffs(32, 48).addBox(-.5f, -.5f, -3.5f, 1, 1, 1),
                    PartPose.offset(side * 1.3f, -1.7f, -2));
        }
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    @Override public void render(WoodlandFauna animal, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        boolean carryingShell = animal.getType() == WoodlandFauna.CRAB.get();
        ModelPart root = carryingShell ? crab : beetle;
        var body = root.getChild("body");
        if (carryingShell) {
            body.getChild("clay").visible = !animal.wearsPot() && !animal.wearsFruit();
            body.getChild("pot").visible = animal.wearsPot();
        }
        var head = body.getChild("head");
        float time = WoodlandModel.idleTime(animal, animal.tickCount + partialTick);
        float stride = animal.walkAnimation.position(partialTick) * 3;
        float speed = animal.walkAnimation.speed(partialTick);
        float gait = Mth.sin(stride) * speed;
        float facing = Mth.rotLerp(partialTick, animal.yBodyRotO, animal.yBodyRot);
        float look = Mth.rotLerp(partialTick, animal.yHeadRotO, animal.yHeadRot);
        animate(root, carryingShell, animal.probing(), time, stride, speed, gait, Mth.wrapDegrees(look - facing));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing));
        float scale = carryingShell ? 1 : .74f;
        if (carryingShell && animal.wearsFruit()) {
            pose.pushPose();
            pose.translate(0, .25f - body.y / 16f, .065f);
            pose.mulPose(Axis.ZP.rotationDegrees(gait * 3));
            pose.scale(.77f, .78f, .72f);
            pose.translate(-.5, 0, -.5);
            net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                    Pyrion.FRUIT_HUSK.get().defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        ForestEffects.forage(animal, partialTick, facing, head.yRot, -body.y / 16, pose, buffers);
        pose.scale(-scale, -scale, scale);
        root.render(pose, buffers.getBuffer(RenderType.entityCutout(SKIN)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(animal, yaw, partialTick, pose, buffers, light);
    }

    private static void animate(ModelPart root, boolean carryingShell, boolean probing, float time,
                                float stride, float speed, float gait, float look) {
        var body = root.getChild("body");
        var head = body.getChild("head");
        head.yRot = Mth.clamp(look, -40, 40) * Mth.DEG_TO_RAD;
        head.xRot = probing ? -.46f + .13f * Mth.sin(time * .55f) : 0;
        body.y = -.32f * speed * Mth.sin(stride) * Mth.sin(stride) - .09f * (1 + Mth.sin(time * .1f));
        for (int side = -1; side <= 1; side += 2) {
            for (int pair = 0; pair < 3; pair++) {
                var leg = root.getChild("leg" + side + pair);
                int tripod = pair == 1 ? -side : side;
                leg.y = -1.5f - Math.max(0, gait * tripod);
                leg.yRot = side * ((1 - pair) * .28f + Mth.cos(stride) * speed * tripod * .35f);
            }
            if (carryingShell) {
                var claw = body.getChild("arm" + side);
                float search = Mth.sin(time * .28f + side * 1.3f);
                claw.xRot = .12f * side * gait - .12f + .08f * Mth.sin(time * .12f + side);
                if (probing) claw.xRot += .23f * search;
                claw.yRot = -side * (.19f + (probing ? .13f * search : 0));
            } else {
                var feeler = head.getChild("feeler" + side);
                feeler.yRot = -side * (.43f + .19f * Mth.sin(time * (probing ? .32f : .1f) + side * .82f));
                feeler.xRot = -.4f + .19f * Mth.sin(time * .21f + side);
                body.getChild("wing" + side).yRot = probing ? side * (.11f + .06f * Mth.sin(time * .36f + side * .34f)) : 0;
            }
        }
    }
}
