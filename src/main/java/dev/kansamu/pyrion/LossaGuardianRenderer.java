package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.pyrion.LossaGuardian.Kind;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class LossaGuardianRenderer extends EntityRenderer<LossaGuardian> {
    private final ResourceLocation skin;
    private final RenderType glow;
    private final ModelPart body;
    private final ModelPart[] joints;
    private final LossaTideRenderer tide;
    private final float scale;

    LossaGuardianRenderer(EntityRendererProvider.Context context, Kind kind) {
        super(context);
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(LossaTrials.type(kind)).getPath();
        skin = Pyrion.id("textures/entity/" + id + ".png");
        glow = RenderType.eyes(Pyrion.id("textures/entity/" + id + "_glow.png"));
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        switch (kind) {
            case MARLIN -> LossaMarlinModel.build(root);
            case GUARD -> LossaGuardModel.build(root);
            case EEL -> LossaEelModel.build(root);
        }
        body = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        tide = kind == Kind.GUARD ? new LossaTideRenderer(skin) : null;
        scale = switch (kind) {
            case EEL -> 2.22f;
            case MARLIN -> 1.95f;
            case GUARD -> 1.32f;
        };
        joints = kind == Kind.EEL ? new ModelPart[]{
                LossaEelModel.vertebra(false, false), LossaEelModel.vertebra(true, false),
                LossaEelModel.vertebra(false, true)
        } : new ModelPart[0];
    }

    @Override public ResourceLocation getTextureLocation(LossaGuardian guardian) { return skin; }

    @Override public void render(LossaGuardian guardian, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float time = guardian.tickCount + partial;
        float beat = time * .13f;
        float progress = guardian.progress(partial);
        Move move = guardian.move();
        switch (guardian.kind()) {
            case MARLIN -> LossaMarlinModel.animate(body, guardian, beat, partial);
            case GUARD -> LossaGuardModel.animate(body, guardian, beat, partial);
            case EEL -> LossaEelModel.animate(body, guardian, beat, partial);
        }
        pose.pushPose();
        pose.translate(0, guardian.getBbHeight() * .5 + .08 * Mth.sin(beat * .6f), 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partial, guardian.xRotO, guardian.getXRot())));
        float bank = Mth.clamp(Mth.wrapDegrees(guardian.getYRot() - guardian.yRotO) * 3, -12, 12);
        if (move == Move.RECOVER) bank += 24 * Mth.sin(Mth.PI * progress);
        if (guardian.kind() != Kind.GUARD) pose.mulPose(Axis.ZP.rotationDegrees(bank));
        pose.scale(-scale, -scale, scale);
        int ambient = LightTexture.pack(Math.max(guardian.kind() == Kind.GUARD ? 12 : 8, LightTexture.block(light)), LightTexture.sky(light));
        draw(body, pose, buffers, ambient);
        pose.popPose();
        if (guardian.behavior instanceof LossaEel eel) {
            renderSpine(guardian, eel, partial, pose, buffers, ambient);
        }
        if (tide != null && guardian.behavior instanceof LossaGuardCombat guard && guardian.isAlive()) {
            tide.render(guardian, guard.tide, partial, pose, buffers, ambient);
        }
        super.render(guardian, yaw, partial, pose, buffers, light);
    }

    private void draw(ModelPart part, PoseStack pose, MultiBufferSource buffers, int light) {
        part.render(pose, buffers.getBuffer(RenderType.entityCutout(skin)), light, OverlayTexture.NO_OVERLAY);
        part.render(pose, buffers.getBuffer(glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    private void renderSpine(LossaGuardian boss, LossaEel eel, float partial, PoseStack pose,
                             MultiBufferSource buffers, int ambient) {
        var origin = boss.getPosition(partial);
        var previous = origin.add(0, boss.getBbHeight() * .5, 0);
        float energy = LossaEelModel.charge(boss, partial);
        for (int i = 0; i < eel.links.length; i++) {
            var part = eel.links[i];
            var center = part.getPosition(partial).add(0, part.getBbHeight() * .5, 0);
            var direction = center.subtract(previous);
            if (direction.lengthSqr() > 36) return;
            var mid = center.lerp(previous, .5).subtract(origin);
            float width = LossaEel.thickness(i) * 1.16f;
            var segment = joints[LossaEel.node(i) ? 1 : i == eel.links.length - 1 ? 2 : 0];
            int light = ambient;
            if (LossaEel.node(i)) {
                var spine = segment.getChild("spine");
                spine.xRot = -.6f + energy * .57f;
                spine.yScale = .76f + energy * .52f;
                light = LightTexture.pack(Math.max(LightTexture.block(ambient), 10 + (int)(5 * energy)), LightTexture.sky(ambient));
            }
            pose.pushPose();
            pose.translate(mid.x, mid.y, mid.z);
            pose.mulPose(Axis.YP.rotation((float)Math.atan2(direction.x, direction.z)));
            pose.mulPose(Axis.XP.rotation((float)-Math.atan2(direction.y, direction.horizontalDistance())));
            pose.scale(-width, -width, (float)direction.length() + .36f);
            draw(segment, pose, buffers, light);
            pose.popPose();
            previous = center;
        }
    }
}
