package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

final class AnvilRenderer implements BlockEntityRenderer<BenchAnvil.Work> {
    @Override public void render(BenchAnvil.Work work, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var piece = work.piece();
        if (piece.isEmpty()) return;
        if (piece.is(BenchAnvil.RAW_PYRION) || piece.is(Pyrion.CRUSHED.get())) {
            pose.pushPose();
            float size = .49f + work.fraction() * .10f;
            pose.translate(.5, 13.02 / 16 + size / 32, .5);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(size, size, size);
            Minecraft.getInstance().getItemRenderer().renderStatic(piece, ItemDisplayContext.FIXED,
                    light, overlay, pose, buffers, work.getLevel(), 0);
            pose.popPose();
            return;
        }
        boolean copper = piece.is(Items.COPPER_INGOT) || piece.is(Pyrion.COPPER_PLATE.get());
        var metal = Pyrion.id(copper ? "block/forge/copper" : "block/forge/pewter");
        var rim = Pyrion.id(copper ? "block/forge/fired" : "block/forge/steel_edge");
        float progress = work.fraction();
        float width = 3.4f + progress * 1.6f;
        float depth = 1.8f + progress * 2.1f;
        float height = 2.45f - progress * 1.92f;
        pose.pushPose();
        pose.translate(.5, 13.01 / 16, .5);
        pose.scale(1f / 16, 1f / 16, 1f / 16);
        var parts = new WorkshopRenderer.Parts(pose.last(),
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
        parts.box(metal, -width, 0, -depth, width, height * .78f, depth);
        float bevel = .1f + .45f * (1 - progress);
        parts.box(rim, -width + bevel, height * .78f, -depth + bevel, width - bevel, height, depth - bevel);
        pose.popPose();
    }

    static final class HammerView implements IClientItemExtensions {
        @Override public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                                                          ItemStack stack, float partial, float equip, float swing) {
            if (!player.isUsingItem() || player.getUseItem() != stack) return false;
            float tick = (player.getTicksUsingItem() + partial) % SmithingHammer.CYCLE;
            float angle;
            if (tick < 4) angle = -40 * (tick / 4);
            else if (tick < SmithingHammer.IMPACT) angle = -40 + 101 * (tick - 4) * (tick - 4) / 9;
            else angle = 61 * (SmithingHammer.CYCLE - tick) / (SmithingHammer.CYCLE - SmithingHammer.IMPACT);
            int side = arm == HumanoidArm.RIGHT ? 1 : -1;
            pose.translate(side * .47f, -.45f - .6f * equip, -.72f);
            pose.mulPose(Axis.YP.rotationDegrees(side * 18));
            pose.mulPose(Axis.XP.rotationDegrees(-angle));
            return true;
        }
    }
}
