package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class WoodlandRenderer extends EntityRenderer<WoodlandFauna> {
    private final BlockRenderDispatcher blocks;

    WoodlandRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        shadowRadius = .26f;
    }

    @Override public ResourceLocation getTextureLocation(WoodlandFauna animal) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override public void render(WoodlandFauna animal, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        boolean crab = animal.getType() == WoodlandFauna.CRAB.get();
        float scale = (crab ? 1f : .74f) / 16;
        float gait = (float) Math.sin(animal.walkAnimation.position(partialTick) * 3) * animal.walkAnimation.speed(partialTick);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(scale, scale, scale);
        var body = new Body(pose, buffers, light);
        Block feet = crab ? Blocks.RED_TERRACOTTA : Blocks.BLACK_TERRACOTTA;
        for (int side : new int[]{-1, 1}) {
            for (int j = -1; j <= 1; j++) {
                float lift = Math.max(0, gait * side * (j == 0 ? 1 : -1));
                body.box(feet, 4 * side, lift, j * 2, 3, 2, 1);
            }
        }
        pose.translate(0, Math.abs(gait) * .4, 0);
        body.box(feet, 0, 1, 0, 8, 3, 7);
        if (crab) {
            body.box(Blocks.TERRACOTTA, 0, 4, -1, 7, 3, 6);
            body.box(Blocks.RED_TERRACOTTA, 0, 7, -1, 8, 1, 7);
            body.box(Blocks.BROWN_TERRACOTTA, 0, 8, -1, 6, .3f, 5);
        } else {
            body.box(Blocks.BROWN_TERRACOTTA, 0, 3, 0, 7, 2, 8);
        }
        for (int side : new int[]{-1, 1}) {
            if (crab) {
                body.box(Blocks.ORANGE_TERRACOTTA, side * 4, 2, 4, side > 0 ? 4 : 3, 2, 3);
                body.box(Blocks.BONE_BLOCK, side * 2, 3, 3, 1, 2, 1);
            } else {
                body.box(Blocks.YELLOW_TERRACOTTA, side * 1.8f, 5, -1, 3, 1, 6);
                body.box(Blocks.BLACK_TERRACOTTA, side * 3, 4, 4, 1, 2, 1);
            }
            body.box(Blocks.BLACK_CONCRETE, side * 2, crab ? 5 : 3, 3.5f, 1, 1, 1);
        }
        pose.popPose();
        super.render(animal, yaw, partialTick, pose, buffers, light);
    }

    private final class Body {
        final PoseStack pose;
        final MultiBufferSource buffers;
        final int light;
        Body(PoseStack pose, MultiBufferSource buffers, int light) {
            this.pose = pose;
            this.buffers = buffers;
            this.light = light;
        }
        void box(Block material, float x, float y, float z, float width, float height, float depth) {
            pose.pushPose();
            pose.translate(x - width / 2, y, z - depth / 2);
            pose.scale(width, height, depth);
            blocks.renderSingleBlock(material.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
