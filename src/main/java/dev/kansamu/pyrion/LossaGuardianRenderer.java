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
    private record Variant(ModelPart body, ResourceLocation skin, RenderType glow) {
        static Variant bake(Kind kind, String id, int slot) {
            return bake(kind, id, slot, false);
        }

        static Variant bake(Kind kind, String id, int slot, boolean spirit) {
            var mesh = new MeshDefinition();
            var root = mesh.getRoot();
            switch (kind) {
                case MARLIN -> {
                    if (spirit) LossaSpiritModel.build(root, slot);
                    else LossaMarlinModel.build(root, slot);
                }
                case GUARD -> LossaGuardModel.build(root);
                case EEL -> LossaEelModel.build(root);
            }
            return new Variant(LayerDefinition.create(mesh, 128, 128).bakeRoot(),
                    Pyrion.id("textures/entity/" + id + ".png"),
                    RenderType.eyes(Pyrion.id("textures/entity/" + id + "_glow.png")));
        }
    }

    private final Variant base;
    private final Variant[] twins, spirits;
    private final ModelPart[] joints;
    private final LossaTideRenderer tide;
    private final float scale;

    LossaGuardianRenderer(EntityRendererProvider.Context context, Kind kind) {
        super(context);
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(LossaTrials.type(kind)).getPath();
        base = Variant.bake(kind, id, -1);
        twins = kind == Kind.MARLIN ? new Variant[]{
                Variant.bake(kind, id + "_surge", 0),
                Variant.bake(kind, id + "_depth", 1)
        } : new Variant[0];
        spirits = kind == Kind.MARLIN ? new Variant[]{
                Variant.bake(kind, "tide_spirit_surge", 0, true), Variant.bake(kind, "tide_spirit_depth", 1, true)
        } : new Variant[0];
        tide = kind == Kind.GUARD ? new LossaTideRenderer(base.skin) : null;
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

    private Variant variant(LossaGuardian guardian) {
        int slot = guardian.duoSlot();
        return slot < 0 ? base : guardian.sharedLife() ? spirits[slot] : twins[slot];
    }

    @Override public ResourceLocation getTextureLocation(LossaGuardian guardian) { return variant(guardian).skin; }

    @Override protected boolean shouldShowName(LossaGuardian guardian) {
        return !guardian.duo() && super.shouldShowName(guardian);
    }

    @Override public void render(LossaGuardian guardian, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var variant = variant(guardian);
        var body = variant.body;
        float time = guardian.tickCount + partial;
        float beat = time * .13f;
        float progress = guardian.progress(partial);
        Move move = guardian.move();
        var spirit = guardian.sharedLife() ? LossaStroke.sample(guardian, partial) : null;
        if (spirit != null) LossaSpiritModel.dance(body, spirit);
        else switch (guardian.kind()) {
            case MARLIN -> LossaMarlinModel.animate(body, guardian, beat, partial);
            case GUARD -> LossaGuardModel.animate(body, guardian, beat, partial);
            case EEL -> LossaEelModel.animate(body, guardian, beat, partial);
        }
        pose.pushPose();
        float bob = spirit != null ? spirit.bob() : .08f * Mth.sin(beat * .6f);
        pose.translate(0, guardian.getBbHeight() * .5 + bob, 0);
        float facing = guardian.sharedLife() ? Mth.rotLerp(partial, guardian.yRotO, guardian.getYRot()) : yaw;
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing));
        pose.mulPose(Axis.XP.rotationDegrees((spirit != null ? -.22f : -1) * Mth.lerp(partial, guardian.xRotO, guardian.getXRot())));
        float bank = Mth.clamp(Mth.wrapDegrees(guardian.getYRot() - guardian.yRotO) * 3, -12, 12);
        if (guardian.sharedLife()) bank = ((LossaMarlin)guardian.behavior).bank(partial) * .32f;
        else if (move == Move.RECOVER) bank += 24 * Mth.sin(Mth.PI * progress);
        if (guardian.kind() != Kind.GUARD) pose.mulPose(Axis.ZP.rotationDegrees(bank));
        float size = guardian.sharedLife() ? LossaStroke.SIZE : guardian.duo() ? LossaMarlin.DUO_SIZE : scale;
        pose.scale(-size, -size, size);
        int ambient = LightTexture.pack(Math.max(guardian.kind() == Kind.GUARD ? 12 : 8, LightTexture.block(light)), LightTexture.sky(light));
        draw(variant, body, pose, buffers, ambient);
        pose.popPose();
        if (guardian.duo() && guardian.isAlive() && guardian.behavior instanceof LossaMarlin)
            LossaDuetRenderer.render(guardian, partial, pose, buffers, spirit);
        if (guardian.behavior instanceof LossaEel eel) {
            renderSpine(guardian, eel, partial, pose, buffers, ambient);
        }
        if (tide != null && guardian.behavior instanceof LossaGuardCombat guard && guardian.isAlive()) {
            tide.render(guardian, guard.tide, partial, pose, buffers, ambient);
        }
        super.render(guardian, yaw, partial, pose, buffers, light);
    }

    private static void draw(Variant variant, ModelPart part, PoseStack pose, MultiBufferSource buffers, int light) {
        part.render(pose, buffers.getBuffer(RenderType.entityCutout(variant.skin)), light, OverlayTexture.NO_OVERLAY);
        part.render(pose, buffers.getBuffer(variant.glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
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
            draw(base, segment, pose, buffers, light);
            pose.popPose();
            previous = center;
        }
    }
}
