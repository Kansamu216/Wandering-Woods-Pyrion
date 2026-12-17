package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

final class CompassRenderer implements IClientItemExtensions {
    private static final ResourceLocation WOOD = Pyrion.id("block/forge/bark");
    private static final ResourceLocation BRASS = Pyrion.id("block/forge/old_brass");
    private static final ResourceLocation GOLD = Pyrion.id("block/icon_gold");
    private static final ResourceLocation DIAL = Pyrion.id("block/forge/sage_wrap");
    private static final ResourceLocation INK = Pyrion.id("block/forge/blued");
    private static final ResourceLocation RED = Pyrion.id("block/forge/pyrion");
    private static final ResourceLocation TIP = Pyrion.id("block/icon_light");
    private static final ResourceLocation AMBER = Pyrion.id("block/forge/hot_coal");
    private static PyrionCompass.Fix fix;
    private BlockEntityWithoutLevelRenderer renderer;

    static void accept(PyrionCompass.Fix bearing) { fix = bearing; }

    static PyrionCompass.Fix bearing(net.minecraft.world.entity.player.Player player) {
        return fix != null && fix.applies(player) ? fix : null;
    }

    @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        if (renderer == null) {
            var mc = Minecraft.getInstance();
            renderer = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                                   MultiBufferSource buffers, int light, int overlay) {
                    var player = mc.player;
                    boolean local = player != null && (context.firstPerson()
                            || player.getMainHandItem() == stack || player.getOffhandItem() == stack);
                    var bearing = local ? bearing(player) : null;
                    float angle = -35;
                    if (bearing != null && !bearing.arrived()) {
                        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
                        double yaw = Math.toDegrees(Math.atan2(-bearing.dx(player), bearing.dz(player)));
                        angle = player.getViewYRot(partial) - (float) yaw;
                    }
                    pose.pushPose();
                    pose.translate(.5, .45, .5);
                    pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
                    var out = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
                    var part = new WorkshopRenderer.Parts(pose.last(), out, light, overlay);
                    drawCase(part);
                    if (bearing != null && bearing.arrived() && (!bearing.ore() || bearing.rich())) {
                        var stone = part.warm(bearing.rich() ? 14 : 8);
                        pose.mulPose(Axis.ZP.rotationDegrees(45));
                        stone.box(BRASS, -2.6f, -2.6f, 1.5f, 2.6f, 2.6f, 1.9f);
                        stone.box(bearing.rich() ? AMBER : DIAL, -2, -2, 1.9f, 2, 2, 2.2f);
                        stone.box(TIP, -.9f, -.9f, 2.2f, .9f, .9f, 2.4f);
                    } else {
                        pose.mulPose(Axis.ZP.rotationDegrees(angle));
                        part.box(BRASS, -.6f, -4.2f, 1.6f, .6f, 0, 2);
                        part.box(GOLD, -1, -3.5f, 2, 1, -2.2f, 2.2f);
                        part.warm(10).box(RED, -1.2f, 0, 1.65f, 1.2f, 2.6f, 2.1f);
                        part.warm(12).box(RED, -.8f, 2.6f, 1.65f, .8f, 4, 2.1f);
                        part.warm(13).box(TIP, -.45f, 4, 1.65f, .45f, 5.1f, 2.1f);
                        part.box(WOOD, -1.2f, -1.2f, 2.1f, 1.2f, 1.2f, 2.4f);
                        part.box(GOLD, -.7f, -.7f, 2.4f, .7f, .7f, 2.65f);
                    }
                    pose.popPose();
                }
            };
        }
        return renderer;
    }

    private static void drawCase(WorkshopRenderer.Parts part) {
        disk(part, WOOD, 7, -1.5f, .45f);
        disk(part, BRASS, 6.65f, .45f, 1);
        disk(part, INK, 5.7f, 1, 1.25f);
        disk(part, DIAL, 4.8f, 1.25f, 1.5f);
        for (int side = -1; side <= 1; side += 2) {
            float x = side * 5.55f;
            part.box(GOLD, x - .85f, -.45f, 1.25f, x + .85f, .45f, 1.6f);
            part.box(GOLD, -.45f, x - .85f, 1.25f, .45f, x + .85f, 1.6f);
            for (int corner = -1; corner <= 1; corner += 2) {
                float u = side * 3.75f, v = corner * 3.75f;
                part.box(BRASS, u - .4f, v - .4f, 1.25f, u + .4f, v + .4f, 1.55f);
            }
            float lug = side * 1.45f;
            part.box(BRASS, lug - .45f, 7, -.6f, lug + .45f, 8.2f, .65f);
        }
        part.box(GOLD, -1.9f, 8.2f, -.6f, 1.9f, 9, .65f);
    }

    private static void disk(WorkshopRenderer.Parts part, ResourceLocation material, float radius, float back, float front) {
        float flat = radius * .42f;
        float step = radius * .79f;
        part.box(material, -radius, -flat, back, radius, flat, front);
        part.box(material, -step, flat, back, step, step, front);
        part.box(material, -step, -step, back, step, -flat, front);
        part.box(material, -flat, step, back, flat, radius, front);
        part.box(material, -flat, -radius, back, flat, -step, front);
    }
}
