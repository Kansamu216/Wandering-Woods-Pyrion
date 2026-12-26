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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class LossaFaunaRenderer extends EntityRenderer<LossaFauna> {
    private final ModelPart body;
    private final ResourceLocation skin;
    private final boolean hunter;

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WoodlandFauna.VEIL_CUTTLE.get(), context -> new LossaFaunaRenderer(context, false));
        event.registerEntityRenderer(WoodlandFauna.TRENCHJAW.get(), context -> new LossaFaunaRenderer(context, true));
    }

    private LossaFaunaRenderer(EntityRendererProvider.Context context, boolean hunter) {
        super(context);
        this.hunter = hunter;
        skin = Pyrion.id(hunter ? "textures/entity/trenchjaw.png" : "textures/entity/veil_cuttle.png");
        body = LayerDefinition.create(hunter ? trenchjaw() : cuttle(), 64, 32).bakeRoot();
        shadowRadius = .27f;
    }

    private static MeshDefinition cuttle() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("mantle", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -3, -2, 8, 6, 9)
                .texOffs(35, 0).addBox(-3.5f, -2, -6, 7, 5, 4)
                .texOffs(46, 14).addBox(-2, -2, 7, 4, 4, 2), PartPose.ZERO);
        for (int side : new int[]{-1, 1}) {
            root.addOrReplaceChild("eye" + side, CubeListBuilder.create().texOffs(0, 16)
                    .addBox(-1, -1.5f, -1.5f, 2, 3, 3), PartPose.offset(3.5f * side, -.5f, -4));
            root.addOrReplaceChild("veil" + side, CubeListBuilder.create().texOffs(26, 16)
                    .addBox(side < 0 ? -4 : 0, 0, 0, 4, 0, 9), PartPose.offset(4 * side, 0, -2));
            root.addOrReplaceChild("arms" + side, CubeListBuilder.create().texOffs(12, 16)
                    .addBox(-.5f, 0, -5, 1, 1, 5).texOffs(12, 16).addBox(-1.5f * side - .5f, 1, -4, 1, 1, 5),
                    PartPose.offset(2.2f * side, 1, -6));
        }
        return mesh;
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

    @Override public ResourceLocation getTextureLocation(LossaFauna animal) { return skin; }

    @Override public void render(LossaFauna animal, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float phase = (animal.tickCount + partial) * .31f + animal.getId();
        boolean warning = animal.isAggressive();
        if (hunter) {
            body.getChild("tail").yRot = (warning ? .83f : .47f) * Mth.sin(phase * 1.5f);
            body.getChild("jaw").xRot = warning ? .48f : .07f + .04f * Mth.sin(phase);
            body.getChild("lure").xRot = .65f + .17f * Mth.sin(phase);
            body.getChild("lure").visible = false;
            body.getChild("fin1").yRot = .55f + .17f * Mth.sin(phase);
            body.getChild("fin-1").yRot = -body.getChild("fin1").yRot;
        } else {
            body.getChild("veil1").zRot = .36f * Mth.sin(phase);
            body.getChild("veil-1").zRot = -body.getChild("veil1").zRot;
            body.getChild("arms1").xRot = .15f + .17f * Mth.sin(phase - .9f);
            body.getChild("arms-1").xRot = .15f + .17f * Mth.cos(phase);
        }
        pose.pushPose();
        pose.translate(0, animal.getBbHeight() / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-animal.getViewXRot(partial)));
        pose.scale(-1, -1, 1);
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
        int glow = LightTexture.pack(Math.max(hunter ? 6 : 8, LightTexture.block(light)), LightTexture.sky(light));
        body.render(pose, out, glow, OverlayTexture.NO_OVERLAY);
        if (hunter) {
            var bulb = body.getChild("lure");
            bulb.visible = true;
            bulb.render(pose, out, warning ? LightTexture.FULL_BRIGHT : LightTexture.pack(10, 0), OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
        super.render(animal, yaw, partial, pose, buffers, light);
    }
}
