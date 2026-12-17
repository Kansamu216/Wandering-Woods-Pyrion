package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

final class WoodlandCurioRenderer implements ICurioRenderer {
    private static final ResourceLocation CORD = Pyrion.id("block/forge/braid");
    private static final ResourceLocation WOOD = Pyrion.id("block/forge/bark");
    private static final ResourceLocation LEAF = Pyrion.id("block/forge/fern");
    private static final ResourceLocation HORN = Pyrion.id("block/forge/ivory_slip");
    private static final ResourceLocation COPPER = Pyrion.id("block/forge/copper");
    private static final ResourceLocation IRON = Pyrion.id("block/forge/blued");
    private static final ResourceLocation WRAP = Pyrion.id("block/forge/claret_wrap");
    private static final ResourceLocation AMBER = Pyrion.id("block/forge/hot_coal");

    @Override public <T extends LivingEntity, M extends EntityModel<T>> void render(
            ItemStack stack, SlotContext slot, PoseStack pose, RenderLayerParent<T, M> parent,
            MultiBufferSource buffers, int light, float swing, float amount, float partial,
            float age, float yaw, float pitch) {
        if (!(parent.getModel() instanceof HumanoidModel<?> model)) return;
        boolean pendant = stack.is(Pyrion.WIND_PENDANT.get()) || stack.is(Pyrion.ANTLER_PENDANT.get());
        boolean armored = !slot.entity().getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        pose.pushPose();
        (pendant ? model.body : model.leftArm).translateAndRotate(pose);
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        if (pendant) pose.translate(0, 0, armored ? -3.65 : -2.38);
        var parts = new WorkshopRenderer.Parts(pose.last(),
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)),
                light, OverlayTexture.NO_OVERLAY);
        if (pendant) necklace(parts, stack.is(Pyrion.ANTLER_PENDANT.get()));
        else bracelet(parts, stack.is(Pyrion.RING_IRON_CUFF.get()), armored);
        pose.popPose();
    }

    private static void necklace(WorkshopRenderer.Parts parts, boolean antler) {
        for (int side : new int[]{-1, 1}) {
            for (int i = 0; i < 4; i++) {
                float x = side * (2.45f - .6f * i);
                parts.box(CORD, x - .34f, i, -.22f, x + .34f, i + 1.05f, .1f);
            }
            if (antler) {
                float x = side * 1.5f;
                parts.box(HORN, x - .32f, 3.65f, -.52f, x + .32f, 5.7f, -.2f);
                parts.box(HORN, x - .78f, 4.35f, -.48f, x + .78f, 4.9f, -.24f);
            }
        }
        parts.box(COPPER, -.92f, 3.65f, -.4f, .92f, 4.5f, .08f);
        parts.box(antler ? HORN : WOOD, -1.32f, 4.5f, -.45f, 1.32f, 6.1f, .06f);
        parts.box(antler ? WRAP : LEAF, -.83f, 4.75f, -.66f, .83f, 6.48f, -.46f);
        parts.box(antler ? COPPER : LEAF, -.4f, 6.48f, -.55f, .4f, 7.15f, -.24f);
    }

    private static void bracelet(WorkshopRenderer.Parts parts, boolean iron, boolean armored) {
        float radius = armored ? 3.25f : 2.35f;
        float height = iron ? 1.25f : .68f;
        parts.box(iron ? IRON : CORD, 1 - radius, 8 - height, -radius, 1 + radius, 8 + height, radius);
        for (int side : new int[]{-1, 1}) {
            float y = 8 + side * height;
            parts.box(COPPER, .95f - radius, y - .16f, -radius - .05f, 1.05f + radius, y + .16f, radius + .05f);
        }
        for (int i = -1; i <= 1; i++) {
            float z = i * 1.35f;
            var bead = iron ? WRAP : AMBER;
            parts.box(i == 0 ? bead : COPPER, 1 + radius, 7.38f, z - .61f, 1.48f + radius, 8.62f, z + .61f);
        }
    }
}
