package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LanternBlock;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** One lantern rig shared by placed, handheld and belt-mounted views. */
final class LanternRenderer implements BlockEntityRenderer<PyrionLantern.Light>, ICurioRenderer {
    private static final ResourceLocation WOOD = Pyrion.id("block/forge/wood");
    private static final ResourceLocation DARK = Pyrion.id("block/forge/bark");
    private static final ResourceLocation BRASS = Pyrion.id("block/forge/copper");
    private static final ResourceLocation WRAP = Pyrion.id("block/forge/claret_wrap");
    private static final ResourceLocation CORE = Pyrion.id("block/forge/ember");
    private static final ResourceLocation FIRE = Pyrion.id("block/forge/hot_coal");
    private static final ResourceLocation GLASS = Pyrion.id("block/tank_glass");
    private static final ResourceLocation WISP = Pyrion.id("block/alchemy/essence_dream");
    private static final ResourceLocation MOON = Pyrion.id("block/forge/ivory_slip");
    private static final ResourceLocation GOLD = Pyrion.id("block/alchemy/essence_guide");

    @Override public void render(PyrionLantern.Light lamp, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        boolean hanging = lamp.getBlockState().getValue(LanternBlock.HANGING);
        float time = lamp.getLevel().getGameTime() % 24000 + partial + (lamp.getBlockPos().asLong() & 63);
        pose.pushPose();
        pose.translate(.5, hanging ? 3 / 16f : 0, .5);
        draw(pose, buffers, light, time, .45f);
        int memory = lamp.getBlockState().getValue(PyrionLantern.MEMORY);
        if (memory != PyrionLantern.PLAIN) {
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            var mark = new WorkshopRenderer.Parts(pose.last(),
                    buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)),
                    LightTexture.FULL_BRIGHT, overlay);
            for (int side = 0; side < 4; side++) {
                var tone = memory == PyrionLantern.GUIDE ? GOLD : WISP;
                mark.box(tone, -.6f, 6.5f, -3.18f, .6f, 7.7f, -3.04f);
                mark.box(tone, -1.3f, 5.95f, -3.18f, 1.3f, 6.5f, -3.04f);
                pose.mulPose(Axis.YP.rotationDegrees(90));
            }
            if (memory > PyrionLantern.DREAM && lamp.getLevel().isNight()) {
                dream(pose, buffers, time, memory);
            }
        }
        pose.popPose();
    }

    private static void dream(PoseStack pose, MultiBufferSource buffers, float time, int animal) {
        float phase = time % 200 / 100f;
        if (phase >= 1) return;
        float stride = Mth.sin(phase * 8 * Mth.PI);
        float size = .69f * Mth.sin(phase * Mth.PI);
        if (size < .01f) return;
        pose.translate(0, 14.5 + 2 * size + .25 * Math.abs(stride), 0);
        pose.mulPose(Axis.YP.rotationDegrees(phase * 360));
        pose.translate(0, 0, 4.5 * size);
        pose.scale(size, size, size);
        var p = new WorkshopRenderer.Parts(pose.last(),
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        boolean doe = animal == PyrionLantern.DOE;
        float hip = doe ? 3.7f : 1.35f;
        p.box(WISP, -3, hip, -1.45f, 3, hip + 2.4f, 1.45f);
        if (doe) {
            p.box(WISP, 1.5f, 6.1f, -1, 3, 8.4f, 1);
            p.box(MOON, 1.7f, 8.4f, -1.1f, 4.4f, 10, 1.1f);
            p.box(MOON, -3.9f, 5, -.5f, -3, 6.6f, .5f);
        } else if (animal == PyrionLantern.TORTOISE) {
            p.box(MOON, -2.2f, 3.75f, -1.2f, 2.2f, 4.7f, 1.2f);
            p.box(MOON, 3, 1.6f, -.85f, 4.5f, 3.2f, .85f);
        } else {
            p.box(MOON, 3, 1.45f, -1, 4.85f, 3.2f, 1);
            p.box(WISP, -5.5f, 2, -.85f, -3, 3.45f, .85f);
        }
        for (int side = -1; side <= 1; side += 2) {
            if (doe) p.box(WISP, 1.3f, 10, side - .3f, 2.2f, 11.3f, side + .3f);
            for (int leg = -1; leg <= 1; leg += 2) {
                float offset = side * leg * stride;
                float x = leg * 2 + .45f * offset;
                p.box(WISP, x - .4f, Math.max(0, .85f * offset), side - .35f, x + .4f, hip, side + .35f);
            }
        }
    }

    @Override public <T extends LivingEntity, M extends EntityModel<T>> void render(
            ItemStack stack, SlotContext slot, PoseStack pose, RenderLayerParent<T, M> parent,
            MultiBufferSource buffers, int light, float swing, float amount, float partial,
            float age, float yaw, float pitch) {
        if (!(parent.getModel() instanceof HumanoidModel<?> humanoid)) return;
        var wearer = slot.entity();
        pose.pushPose();
        humanoid.body.translateAndRotate(pose);
        pose.translate(.315, .61, .17);
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.mulPose(Axis.XP.rotation(-humanoid.body.xRot));
        float sway = Mth.sin(swing * .67f) * Math.min(1, amount);
        pose.mulPose(Axis.XP.rotation(sway * (wearer.isCrouching() ? .06f : .28f)));
        pose.scale(.55f, .55f, .55f);
        pose.translate(0, -13 / 16f, 0);
        boolean stowing = wearer == Minecraft.getInstance().player && !wearer.isHolding(stack.getItem());
        draw(pose, buffers, light, age, stowing ? CarriedLight.opening(partial) : 0);
        pose.popPose();
    }

    static final class ItemView implements IClientItemExtensions {
        private BlockEntityWithoutLevelRenderer renderer;

        @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) {
                var mc = Minecraft.getInstance();
                renderer = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                                        MultiBufferSource buffers, int light, int overlay) {
                        boolean held = context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
                        float time = mc.level == null || context == ItemDisplayContext.GUI ? 0
                                : mc.level.getGameTime() % 24000 + partial;
                        boolean local = mc.player != null && (mc.player.getMainHandItem() == stack
                                || mc.player.getOffhandItem() == stack);
                        float open = context.firstPerson() || local ? CarriedLight.opening(partial) : 1;
                        pose.pushPose();
                        pose.translate(.5, .09, .5);
                        draw(pose, buffers, light, time, held ? open : 0);
                        pose.popPose();
                    }
                };
            }
            return renderer;
        }
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, int light, float time, float open) {
        pose.pushPose();
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        var frame = new WorkshopRenderer.Parts(pose.last(), vertices, light, OverlayTexture.NO_OVERLAY);
        frame.box(DARK, -3.5f, 0, -3.5f, 3.5f, 1, 3.5f);
        frame.box(BRASS, -4, 1, -4, 4, 1.65f, 4);
        frame.box(BRASS, -3.95f, 8.6f, -3.95f, 3.95f, 9.25f, 3.95f);
        frame.box(WOOD, -3.5f, 9.25f, -3.5f, 3.5f, 10.3f, 3.5f);
        for (int side : new int[]{-1, 1}) {
            float handle = side * 2.2f;
            frame.box(BRASS, handle - .37f, 10.3f, -.4f, handle + .37f, 12.4f, .4f);
            for (int end : new int[]{-1, 1}) {
                float x = side * (3.18f + open * .6f);
                float z = end * (3.18f + open * .6f);
                frame.box(WOOD, x - .43f, 1.65f, z - .43f, x + .43f, 8.6f, z + .43f);
                frame.box(BRASS, x - .56f, 1.68f, z - .56f, x + .56f, 2.75f, z + .56f);
                frame.box(WRAP, x - .51f, 7.55f, z - .51f, x + .51f, 8.5f, z + .51f);
            }
        }
        frame.box(DARK, -2.76f, 12, -.62f, 2.76f, 13, .62f);
        frame.box(WRAP, -1.4f, 11.91f, -.71f, 1.4f, 13.09f, .71f);
        pose.pushPose();
        pose.translate(0, 4.66f + open * .83f + .24f * Mth.sin(time * .105f), 0);
        pose.mulPose(Axis.YP.rotationDegrees(35 + time * 1.5f));
        pose.mulPose(Axis.ZP.rotationDegrees(12));
        var gem = new WorkshopRenderer.Parts(pose.last(), vertices, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        gem.box(FIRE, -.61f, -2.23f, -.61f, .61f, 2.23f, .61f);
        gem.box(CORE, -1.11f, -1.47f, -1.11f, 1.11f, 1.47f, 1.11f);
        gem.box(FIRE, -1.4f, -.72f, -1.4f, 1.4f, .53f, 1.4f);
        pose.popPose();
        var glass = new WorkshopRenderer.Parts(pose.last(),
                buffers.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)), light, OverlayTexture.NO_OVERLAY);
        glass.box(GLASS, -3, 1.66f, -3, 3, 8.59f, 3);
        pose.popPose();
    }
}
