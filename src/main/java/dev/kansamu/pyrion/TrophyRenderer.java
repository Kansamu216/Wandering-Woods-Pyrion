package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

final class TrophyRenderer implements BlockEntityRenderer<TrophyBlock.Display> {
    static final class ItemView implements IClientItemExtensions {
        private BlockEntityWithoutLevelRenderer renderer;

        @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) {
                var mc = Minecraft.getInstance();
                renderer = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                                       MultiBufferSource buffers, int light, int overlay) {
                        draw(stack.is(Pyrion.STAG_TROPHY.get().asItem()), stack.get(Pyrion.HUNT_MARK.get()),
                                TrophyBlock.DURATION, Direction.SOUTH, pose, buffers, light, overlay);
                    }
                };
            }
            return renderer;
        }
    }

    @Override public void render(TrophyBlock.Display display, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var state = display.getBlockState();
        draw(state.is(Pyrion.STAG_TROPHY.get()), display.components().get(Pyrion.HUNT_MARK.get()),
                display.elapsed(partial), state.getValue(TrophyBlock.FACING), pose, buffers, light, overlay);
    }

    private static void draw(boolean stag, HuntTrophies.Mark mark, float tick, Direction facing,
                             PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.scale(1f / 16, 1f / 16, 1f / 16);
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        var model = new Carving(pose, out, light, overlay, tick);
        model.base(stag, mark != null && mark.first());
        if (stag) model.stag();
        else model.golem();
        pose.popPose();
    }

    private static final ResourceLocation BARK = Pyrion.id("block/forge/bark");
    private static final ResourceLocation WOOD = Pyrion.id("block/forge/wood");
    private static final ResourceLocation HIDE = Pyrion.id("block/forge/hide");
    private static final ResourceLocation BONE = Pyrion.id("block/forge/ivory_slip");
    private static final ResourceLocation CREAM = Pyrion.id("block/forge/flax");
    private static final ResourceLocation MOSS = Pyrion.id("block/forge/moss");
    private static final ResourceLocation LEAF = Pyrion.id("block/forge/fern");
    private static final ResourceLocation BUD = Pyrion.id("block/forge/braid");
    private static final ResourceLocation DARK = Pyrion.id("block/forge/soot");
    private static final ResourceLocation IRON = Pyrion.id("block/forge/indigo");
    private static final ResourceLocation EDGE = Pyrion.id("block/forge/steel_edge");
    private static final ResourceLocation SILVER = Pyrion.id("block/forge/pewter");
    private static final ResourceLocation BRONZE = Pyrion.id("block/forge/copper");
    private static final ResourceLocation RED = Pyrion.id("block/forge/claret_wrap");
    private static final ResourceLocation GOLD = Pyrion.id("block/forge/hot_coal");
    private static final ResourceLocation FIRE = Pyrion.id("block/forge/ember");

    private record Carving(PoseStack pose, VertexConsumer out, int light, int overlay, float tick) {
        // Coordinates are the centre of the lower face in model pixels. The viewer is on +Z.
        private void box(ResourceLocation material, float x, float y, float z, float w, float h, float d) {
            new WorkshopRenderer.Parts(pose.last(), out, light, overlay)
                    .box(material, x-w/2, y, z-d/2, x+w/2, y+h, z+d/2);
        }

        private void glow(ResourceLocation material, float power, float x, float y, float z, float w, float h, float d) {
            new WorkshopRenderer.Parts(pose.last(), out, light, overlay).warm(power)
                    .box(material, x-w/2, y, z-d/2, x+w/2, y+h, z+d/2);
        }

        private float ramp(float start, float end) {
            float t = Math.clamp((tick-start)/(end-start), 0f, 1f);
            return t*t*(3-2*t);
        }

        private void base(boolean stag, boolean first) {
            box(stag ? BARK : DARK, 0, 0, 0, 11, .55f, 10);
            box(stag ? WOOD : EDGE, 0, .55f, 0, 12, 1.3f, 11);
            for (int side = -1; side <= 1; side += 2) {
                box(stag ? BARK : IRON, 6.5f*side, .42f, 0, 1, 1.58f, 8);
                box(stag ? BARK : IRON, 3.8f*side, .35f, 5.36f, 3.1f, 1.6f, .55f);
                box(stag ? WOOD : BRONZE, 4.35f*side, .72f, 5.66f, 1.4f, .36f, .16f);
            }
            box(stag ? BONE : IRON, 0, 1.85f, 0, 11.9f, .45f, 10.6f);
            if (stag) {
                box(WOOD, 0, 2.3f, 0, 10.8f, .13f, 9.5f);
                box(BONE, 0, 2.43f, 0, 9.4f, .09f, 8.3f);
                box(MOSS, -4.7f, 1.96f, -1, 3.8f, .9f, 6.6f);
                box(LEAF, 3.85f, 1.8f, 4.2f, 4.55f, .86f, 2.5f);
                box(BUD, 5.5f, 2.56f, 3.1f, 1.45f, .56f, 1.75f);
            } else {
                box(DARK, -3.7f, 2.3f, 3.9f, .36f, .05f, 2.75f);
                box(DARK, -3.18f, 2.3f, 2.7f, .72f, .05f, .35f);
                box(EDGE, 4.7f, 2.3f, 2.28f, 1.45f, .1f, .52f);
                box(EDGE, 4.03f, 2.3f, 3.3f, 1.12f, .1f, .4f);
            }
            if (first) {
                box(DARK, 0, .39f, 5.55f, 2.8f, 1.54f, .35f);
                pose.pushPose();
                pose.translate(0, 1.16f, 5.8f);
                pose.mulPose(Axis.ZP.rotationDegrees(45));
                box(GOLD, 0, -.48f, 0, .96f, .96f, .22f);
                box(BARK, 0, -.2f, .12f, .4f, .4f, .1f);
                pose.popPose();
            }
        }

        private void stag() {
            box(BARK, 0, 2.5f, -.95f, 5.7f, 3.4f, 6.3f);
            box(HIDE, 0, 4, -1.25f, 5.42f, 2.3f, 6.56f);
            box(CREAM, 0, 4, -4.55f, 1.55f, 1.68f, 1.13f);
            for (int side = -1; side <= 1; side += 2) {
                box(WOOD, side*2.65f, 2.47f, -1.8f, 2.3f, 2.85f, 4);
                box(BONE, side*3.8f, 4.3f, -2.6f, .2f, .51f, .6f);
                box(BONE, side*3.8f, 3.86f, -1.65f, .2f, .35f, .42f);
                box(HIDE, side*2.1f, 2.52f, 2, 1.42f, 1.26f, 4.3f);
                box(DARK, side*2.1f, 2.51f, 4.33f, 1.46f, 1.21f, 1.14f);
            }
            box(MOSS, 0, 4.1f, 1.3f, 4.65f, 3.5f, 3.65f);
            box(BONE, 0, 3.7f, 2.68f, 2.84f, 3, 1.55f);
            box(CREAM, 0, 3.33f, 3.13f, 1.36f, 2.45f, 1.22f);
            float lift = ramp(0, 18)-ramp(35, 56);
            pose.pushPose();
            pose.translate(0, 7.48f + .38f*lift, 2.14f);
            pose.mulPose(Axis.YP.rotationDegrees(-10 + 14*lift));
            pose.mulPose(Axis.XP.rotationDegrees(22 - 29*lift));
            box(WOOD, 0, -1.24f, .86f, 3.65f, 3.1f, 3.1f);
            box(BONE, 0, -1.43f, 2.71f, 2.3f, 1.62f, 2.26f);
            box(DARK, 0, -.95f, 3.85f, 1.68f, .85f, .62f);
            box(CREAM, 0, .12f, 2.43f, .68f, 1.8f, .25f);
            for (int side = -1; side <= 1; side += 2) {
                box(DARK, 1.37f*side, -.04f, 2.36f, .74f, .7f, .32f);
                box(GOLD, 1.35f*side, .19f, 2.55f, .36f, .28f, .12f);
                pose.pushPose();
                pose.translate(1.6f*side, .82f, .55f);
                pose.mulPose(Axis.ZP.rotationDegrees(-side*55));
                box(HIDE, 0, 0, 0, 1.13f, 2.31f, .64f);
                box(BONE, 0, .38f, .33f, .65f, 1.59f, .13f);
                pose.popPose();
                antler(side);
            }
            box(BRONZE, 0, 5.06f, .68f, 3.27f, .32f, .51f);
            box(BRONZE, 0, 4.2f, .75f, .23f, 1.05f, .23f);
            glow(GOLD, 7 + 8*lift, 0, 3.34f, .75f, .78f, .92f, .78f);
            box(CREAM, -.14f, 3.84f, 1.16f, .25f, .27f, .1f);
            pose.popPose();
        }

        private void antler(int side) {
            float spread = ramp(6, 21)-ramp(38, 53);
            pose.pushPose();
            pose.translate(side*1.24f, 1.58f, .65f);
            pose.mulPose(Axis.ZP.rotationDegrees(-side*(9 + 5*spread)));
            box(BRONZE, 0, 0, 0, .88f, 2.05f, .9f);
            box(BONE, side*1.6f, 1.65f, -.12f, 3.95f, .8f, .96f);
            box(CREAM, side*3.26f, 2.45f, -.15f, .7f, 1.97f, .74f);
            box(BONE, side*3.95f, 3.97f, -.18f, 1.07f, .52f, .59f);
            box(CREAM, side*4.3f, 4.49f, -.18f, .46f, side > 0 ? .58f : 1.28f, .5f);
            box(BONE, side*1.18f, 2.45f, 0, .72f, 2.35f, .72f);
            box(CREAM, side*.66f, 4.32f, 0, .69f, 1.25f, .65f);
            box(MOSS, side*.3f, 3.06f, -.16f, 3.33f, .95f, 2.4f);
            box(LEAF, side*1.4f, 4.74f, -.53f, 3.1f + spread, 1.1f + .42f*spread, 2.95f);
            float tip = ramp(13, 29)-ramp(33, 47);
            float height = side > 0 ? 3.4f : 4.68f;
            box(MOSS, side*3.08f, height, -.67f, 3.3f, 1.12f, 2.34f);
            box(BUD, side*3.38f, height+1.12f, -.43f, 2.28f + tip, .72f + .55f*tip, 1.98f);
            box(LEAF, side*2.7f, height+.36f, .61f, 1.63f, .98f, 1.02f);
            box(BUD, side*2.13f, height+.26f, 1.08f, .46f, .62f, .55f);
            box(MOSS, side*4.29f, height-.65f, .26f, .69f, 1.05f, .81f);
            if (side < 0) {
                box(LEAF, -4.42f, height-1.3f, .32f, .37f, .71f, .36f);
                box(GOLD, -4.42f, height-1.63f, .32f, .4f, .36f, .38f);
            }
            if (side > 0) box(BUD, 4.77f, 4.9f, -.2f, .74f + tip*.64f, .55f, .89f);
            pose.popPose();
        }

        private void golem() {
            // One leg folded back, the other braced under the raised gauntlet.
            box(IRON, -2.2f, 2.28f, -.85f, 2.95f, 2.05f, 6.2f);
            box(BRONZE, -2.2f, 2.32f, 2.23f, 2.65f, 1.87f, .7f);
            box(EDGE, -2.2f, 4.3f, -.4f, 2.55f, 2.12f, 2.72f);
            box(IRON, 2.12f, 2.29f, 2.8f, 3, 1.62f, 4.4f);
            box(BRONZE, 2.12f, 2.6f, 5, 2.66f, .88f, .42f);
            box(DARK, 2.12f, 3.91f, 2.02f, 2.42f, 2.48f, 2.3f);
            box(EDGE, 2.12f, 5.04f, 1.26f, 2.85f, 1.92f, 4.45f);
            box(BRONZE, 2.12f, 5.23f, 3.55f, 2.28f, 1.5f, .29f);
            box(IRON, 2.12f, 5.4f, 3.71f, 1.86f, 1.12f, .14f);
            box(EDGE, 2.12f, 5.56f, 3.79f, .48f, .82f, .12f);
            box(RED, 0, 5.3f, -1, 5.7f, 1.5f, 3.8f);
            box(DARK, 0, 6.75f, -.72f, 5.54f, 4.82f, 3.6f);
            float ignition = ramp(7, 18)-ramp(29, 50);
            float turn = ramp(0, 19) + ramp(22, 42);
            gear(-1.57f, 10.6f, 45*turn);
            gear(1.57f, 10.6f, 22.5f - 45*turn);
            box(BRONZE, 0, 7.1f, 1.19f, 2.34f, 2.76f, .9f);
            box(DARK, 0, 7.37f, 1.68f, 1.7f, 2.22f, .24f);
            glow(ignition > .03f ? FIRE : RED, ignition*15, 0, 7.65f, 1.84f, 1.18f, 1.53f, .2f);
            if (ignition > 0) glow(GOLD, ignition*15, 0, 8, 1.96f, .51f*ignition, .82f, .12f);
            for (int side = -1; side <= 1; side += 2) {
                box(IRON, side*2, 7, 1.12f, 1.94f, 3.74f, 1.03f);
                for (int row=0; row<3; row++) {
                    float heat = ramp(9+row*3, 18+row*3) - ramp(31-row*2, 49-row*2);
                    float y = 7.52f + row*.9f;
                    box(EDGE, side*2, y, 1.64f, 1.8f, .58f, .3f);
                    if (heat > 0) glow(FIRE, 15*heat, side*(1.08f + heat*.75f), y-.21f, 1.69f, 1.5f*heat, .17f, .16f);
                }
                arm(side);
            }
            float lift = ramp(3, 23)-ramp(32, 56);
            pose.pushPose();
            pose.translate(0, 10.86f + .48f*lift, .76f);
            pose.mulPose(Axis.XP.rotationDegrees(26 - 30*lift));
            box(IRON, 0, -.45f, 0, 3.95f, 2.96f, 3.5f);
            box(BRONZE, 0, 2.51f, 0, 4.32f, .72f, 3.94f);
            box(EDGE, 0, 3.23f, -.3f, 3.2f, .49f, 2.85f);
            box(IRON, 0, 3.72f, -.3f, 1.08f, .18f, 2.64f);
            box(BRONZE, 0, 3.9f, -.3f, .48f, .13f, 2.54f);
            box(IRON, 0, 2.3f, 2, .89f, .78f, .28f);
            box(BRONZE, 0, 2.49f, 2.16f, .41f, .41f, .14f);
            box(DARK, 0, .24f, 1.72f, 3.57f, 2.18f, .54f);
            box(SILVER, 0, 1.77f, 2.03f, 3.83f, .65f, .66f);
            glow(ignition > .05f ? GOLD : RED, ignition*15, 0, 1.28f, 2.02f, 2.89f, .32f, .19f);
            box(BRONZE, 0, -.36f, 2.05f, 1.14f, 1.47f, .54f);
            for (int side = -1; side <= 1; side += 2) {
                box(EDGE, 1.13f*side, .02f, 2, .94f, 1.13f, .52f);
                box(BRONZE, 2*side, .66f, .31f, .58f, 1.58f, 1.78f);
            }
            pose.popPose();
        }

        private void arm(int side) {
            box(IRON, side*4.3f, 8.54f, -.31f, 3.02f, 2.63f, 4.32f);
            box(BRONZE, side*4.3f, 11.17f, -.31f, 3.45f, .55f, 4.68f);
            box(EDGE, side*4.3f, 11.72f, -.31f, 2.9f, .74f, 3.92f);
            box(IRON, side*4.3f, 12.46f, -.31f, 1.82f, .24f, 3.46f);
            box(RED, side*4.42f, 9.17f, 1.86f, 1.37f, 1.99f, .21f);
            box(BRONZE, side*4.42f, 9.54f, 2, .73f, .75f, .16f);
            box(DARK, side*5.85f, 9.09f, -.31f, .33f, 1.76f, 1.92f);
            box(BRONZE, side*6.05f, 9.45f, -.31f, .24f, 1.04f, 1.08f);
            box(RED, side*4.55f, 7.53f, -.18f, 2.1f, 1.1f, 2.1f);
            pose.pushPose();
            pose.translate(side*4.62f, 7.92f, .08f);
            pose.mulPose(Axis.XP.rotationDegrees(side < 0 ? -20 : -63));
            box(DARK, 0, -4.95f, 0, 1.98f, 5.23f, 2.03f);
            box(EDGE, 0, -3.42f, 0, 2.6f, 2.89f, 2.56f);
            box(IRON, 0, -2.93f, 1.3f, 1.6f, 2.17f, .23f);
            box(BRONZE, 0, -2.63f, 1.43f, .46f, 1.63f, .13f);
            box(BRONZE, 0, -3.63f, 0, 2.8f, .68f, 2.77f);
            for (int i=-1; i<=1; i++) box(IRON, .76f*i, -5.36f, .65f, .67f, 1.5f, 1.28f);
            pose.popPose();
        }

        private void gear(float x, float y, float angle) {
            pose.pushPose();
            pose.translate(x, y, -3.26f);
            pose.mulPose(Axis.ZP.rotationDegrees(angle));
            box(BRONZE, 0, -1.13f, 0, 2.26f, 2.26f, 1.52f);
            box(IRON, 0, -.78f, -.79f, 1.56f, 1.56f, .29f);
            box(SILVER, 0, -.41f, -.99f, .82f, .82f, .25f);
            for (int tooth = 0; tooth < 8; tooth++) {
                box(BRONZE, 0, 1, 0, .61f, .78f, 1.35f);
                pose.mulPose(Axis.ZP.rotationDegrees(45));
            }
            pose.popPose();
        }
    }
}
