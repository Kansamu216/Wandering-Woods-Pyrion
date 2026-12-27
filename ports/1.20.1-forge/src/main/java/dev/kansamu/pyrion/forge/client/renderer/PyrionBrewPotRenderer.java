package dev.kansamu.pyrion.forge.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.pyrion.forge.machine.BrewPotBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Visible brewing feedback for the Forge brew pot. */
public final class PyrionBrewPotRenderer implements BlockEntityRenderer<BrewPotBlockEntity> {
    private final ItemRenderer itemRenderer;

    public PyrionBrewPotRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = Minecraft.getInstance().getItemRenderer();
    }

    @Override
    public void render(BrewPotBlockEntity pot, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        ItemStack output = pot.getItem(BrewPotBlockEntity.OUTPUT);
        ItemStack display = output.isEmpty() ? pot.getItem(BrewPotBlockEntity.SOURCE) : output;
        if (display.isEmpty() && pot.waterAmount() > 0) {
            display = new ItemStack(Items.WATER_BUCKET);
        }
        if (display.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(.5D, .92D, .5D);
        float angle = (pot.getLevel() == null ? 0L : pot.getLevel().getGameTime()) * .06F
                + partialTick * .06F;
        pose.mulPose(Axis.YP.rotation(angle));
        pose.scale(.42F, .42F, .42F);
        itemRenderer.renderStatic(display, ItemDisplayContext.FIXED, packedLight,
                OverlayTexture.NO_OVERLAY, pose, buffers, pot.getLevel(), pot.getBlockPos().hashCode());
        pose.popPose();
    }
}
