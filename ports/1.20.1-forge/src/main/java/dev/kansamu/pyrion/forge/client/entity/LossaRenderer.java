package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.forge.combat.BossCombatController.Move;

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

import net.minecraft.client.renderer.culling.Frustum;

final class LossaRenderer<T extends PyrionBossEntity> extends EntityRenderer<T> {
    private final ModelPart body;
    private final ModelPart[] joints;
    private final MainlineSkins route;
    private final ResourceLocation skin;
    private final RenderType glow;
    private final float scale;

    LossaRenderer(EntityRendererProvider.Context context, MainlineSkins route) {
        super(context);
        this.route = route;
        skin = route.skin();
        glow = RenderType.eyes(route.glow());
        var mesh = new MeshDefinition();
        scale = switch (route) {
            case MARLIN -> { LossaMarlinModel.build(mesh.getRoot(), -1); yield 1.95f; }
            case GUARD -> { LossaGuardModel.build(mesh.getRoot()); yield 1.32f; }
            case EEL -> { LossaEelModel.build(mesh.getRoot()); yield 3.4f; }
            default -> throw new IllegalArgumentException(route.name());
        };
        body = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        joints = route == MainlineSkins.EEL ? new ModelPart[]{
                LossaEelModel.vertebra(false, false), LossaEelModel.vertebra(true, false),
                LossaEelModel.vertebra(false, true)} : new ModelPart[0];
        shadowRadius = .5f;
    }

    @Override public ResourceLocation getTextureLocation(T mob) { return skin; }

    @Override public boolean shouldRender(T mob, Frustum view, double x, double y, double z) {
        return super.shouldRender(mob, view, x, y, z) || (route == MainlineSkins.EEL
                && view.isVisible(mob.getBoundingBox().inflate(36)));
    }

    @Override public void render(T mob, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (mob.isInvisible()) return;
        float beat = (mob.tickCount + partial) * .13f;
        int ambient = LightTexture.pack(Math.max(route == MainlineSkins.GUARD ? 12 : 8,
                LightTexture.block(light)), LightTexture.sky(light));
        float stroke = (mob.tickCount + partial) * .215f;
        float energy = switch (mob.clientMove()) {
            case EEL_CHARGE -> Mth.clamp((mob.clientMoveAge() + partial) / 30, 0, 1);
            case EEL_SHOCK, EEL_REBOUND -> 1;
            default -> 0;
        };
        float tuck = mob.clientMove() == Move.EEL_DASH ? 1 : 0;
        switch (route) {
            case MARLIN -> LossaMarlinModel.animate(body, mob, beat, partial);
            case GUARD -> LossaGuardModel.animate(body, mob, beat, partial);
            case EEL -> LossaEelModel.animateHead(body, stroke, energy,
                    mob.clientMove() == Move.EEL_BITE ? .75f : .12f + .043f * Mth.sin(beat) + .48f * energy, tuck);
        }
        pose.pushPose();
        pose.translate(0, mob.getBbHeight() * .5 + .08f * Mth.sin(beat * .6f), 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-mob.getViewXRot(partial)));
        if (route != MainlineSkins.GUARD)
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.clamp(Mth.wrapDegrees(mob.getYRot() - mob.yRotO) * 3, -12, 12)));
        pose.pushPose();
        pose.scale(-scale, -scale, scale);
        draw(body, pose, buffers, ambient, true);
        pose.popPose();
        if (route == MainlineSkins.EEL) {
            // The Forge entity has no synchronized segment positions. Anchor a travelling wave to the head.
            float effort = mob.clientMove() == Move.EEL_DASH ? .04f : .24f;
            for (int i = 0; i < 20; i++) {
                boolean node = LossaEelModel.node(i);
                float width = LossaEelModel.thickness(i) * 1.13f;
                float wave = stroke - .67f * i;
                float turn = effort * Mth.sin(wave);
                pose.mulPose(Axis.YP.rotation(turn));
                pose.translate(0, 0, .84);
                pose.pushPose();
                float span = 1.9f + width * Math.abs(turn) * .5f;
                pose.scale(-width, -width, span);
                var segment = joints[node ? 1 : i == 19 ? 2 : 0];
                LossaEelModel.animateJoint(segment, i, wave, 8 * 1.68f / span, energy,
                        1 - .8f * tuck, tuck, mob.clientMove() == Move.EEL_BROKEN ? 1 : 0);
                draw(segment, pose, buffers, ambient, node);
                pose.popPose();
                pose.translate(0, 0, .84);
            }
        }
        pose.popPose();
        super.render(mob, yaw, partial, pose, buffers, light);
    }

    private void draw(ModelPart part, PoseStack pose, MultiBufferSource buffers, int light, boolean lit) {
        part.render(pose, buffers.getBuffer(RenderType.entityCutout(skin)), light, OverlayTexture.NO_OVERLAY);
        if (lit) part.render(pose, buffers.getBuffer(glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }
}
