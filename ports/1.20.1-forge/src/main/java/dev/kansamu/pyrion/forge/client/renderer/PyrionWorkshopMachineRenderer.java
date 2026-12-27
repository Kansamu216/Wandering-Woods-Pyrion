package dev.kansamu.pyrion.forge.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Small but real machine presentation layer. It exposes the active inventory
 * and progress above the normal block model without depending on a custom
 * texture or a shader being present.
 */
public final class PyrionWorkshopMachineRenderer<T extends WorkshopMachine>
        implements BlockEntityRenderer<T> {
    private final ItemRenderer itemRenderer;

    public PyrionWorkshopMachineRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = Minecraft.getInstance().getItemRenderer();
    }

    @Override
    public void render(T machine, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        ItemStack display = machine.getItem(WorkshopMachine.OUTPUT);
        if (display.isEmpty()) {
            display = machine.getItem(WorkshopMachine.INPUT);
        }
        if (display.isEmpty()) {
            display = machine.getItem(WorkshopMachine.AUXILIARY);
        }

        pose.pushPose();
        pose.translate(.5D, .92D, .5D);
        if (!display.isEmpty()) {
            pose.pushPose();
            float angle = (machine.getLevel() == null ? 0L : machine.getLevel().getGameTime())
                    * .08F + partialTick * .08F;
            pose.mulPose(Axis.YP.rotation(angle));
            pose.scale(.52F, .52F, .52F);
            itemRenderer.renderStatic(display, ItemDisplayContext.FIXED, packedLight,
                    OverlayTexture.NO_OVERLAY, pose, buffers, machine.getLevel(), machine.getBlockPos().hashCode());
            pose.popPose();
        }

        if (machine.progress() > 0) {
            pose.pushPose();
            pose.translate(0D, -.28D, 0D);
            pose.scale(.25F, .25F, .25F);
            itemRenderer.renderStatic(new ItemStack(Items.FIRE_CHARGE), ItemDisplayContext.FIXED,
                    packedLight, OverlayTexture.NO_OVERLAY, pose, buffers, machine.getLevel(),
                    machine.getBlockPos().hashCode() + 1);
            pose.popPose();
        }
        pose.popPose();
    }
}
