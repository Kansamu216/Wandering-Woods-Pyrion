package dev.kansamu.pyrion.forge.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.pyrion.forge.TankBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Resource-free tank feedback that still exposes fluid and stored item state. */
public final class PyrionTankBlockEntityRenderer implements BlockEntityRenderer<TankBlockEntity> {
    private final ItemRenderer itemRenderer;

    public PyrionTankBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = Minecraft.getInstance().getItemRenderer();
    }

    @Override
    public void render(TankBlockEntity tank, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        pose.pushPose();
        pose.translate(.5D, .9D, .5D);
        ItemStack stack = tank.storedItem();
        if (stack.isEmpty() && tank.fluidAmount() > 0) {
            stack = new ItemStack(Items.WATER_BUCKET);
        }
        if (!stack.isEmpty()) {
            float angle = (tank.getLevel() == null ? 0L : tank.getLevel().getGameTime())
                    * .035F + partialTick * .035F;
            pose.mulPose(Axis.YP.rotation(angle));
            pose.scale(.48F, .48F, .48F);
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, packedLight,
                    OverlayTexture.NO_OVERLAY, pose, buffers, tank.getLevel(), tank.getBlockPos().hashCode());
        }
        pose.popPose();
    }
}
