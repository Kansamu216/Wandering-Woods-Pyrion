package dev.kansamu.pyrion.forge.anvil;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class AnvilRenderer implements BlockEntityRenderer<BenchAnvil.Work> {
    private static final ResourceLocation COPPER = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "block/forge/copper");
    private static final ResourceLocation PEWTER = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "block/forge/pewter");
    private static final ResourceLocation FIRED = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "block/forge/fired");
    private static final ResourceLocation STEEL_EDGE = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "block/forge/steel_edge");

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PyrionForgeContentCoverageRegistries.ANVIL_WORK.get(), ctx -> new AnvilRenderer());
    }

    @Override public void render(BenchAnvil.Work work, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var piece = work.piece();
        if (piece.isEmpty()) return;
        if (piece.is(BenchAnvil.RAW_PYRION) || piece.is(PyrionForgeRegistries.CRUSHED_RAW_PYRION.get())) {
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
        boolean copper = piece.is(Items.COPPER_INGOT) || piece.is(PyrionForgeRegistries.COPPER_PLATE.get());
        var metal = copper ? COPPER : PEWTER;
        var rim = copper ? FIRED : STEEL_EDGE;
        float progress = work.fraction();
        float width = 3.4f + progress * 1.6f;
        float depth = 1.8f + progress * 2.1f;
        float height = 2.45f - progress * 1.92f;
        pose.pushPose();
        pose.translate(.5, 13.01 / 16, .5);
        pose.scale(1f / 16, 1f / 16, 1f / 16);
        var parts = new Parts(pose.last(),
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
        parts.box(metal, -width, 0, -depth, width, height * .78f, depth);
        float bevel = .1f + .45f * (1 - progress);
        parts.box(rim, -width + bevel, height * .78f, -depth + bevel, width - bevel, height, depth - bevel);
        pose.popPose();
    }

    // Sample the same twelve-tick stroke from either side of the workbench.
    record HammerStroke(float lift, float impact, float rebound) {
        static HammerStroke sample(float useTicks) {
            float tick = useTicks % SmithingHammer.CYCLE;
            float top = SmithingHammer.IMPACT - 3;
            if (tick < top) return new HammerStroke(ease(tick / top), 0, 0);
            if (tick < SmithingHammer.IMPACT) {
                float fall = (tick - top) / (SmithingHammer.IMPACT - top);
                return new HammerStroke(1 - fall * fall, fall * fall, 0);
            }
            float after = tick - SmithingHammer.IMPACT;
            float settle = ease(after / (SmithingHammer.CYCLE - SmithingHammer.IMPACT));
            float rebound = ease(after / 1.1f) - ease((after - 1.1f) / 2);
            return new HammerStroke(0, 1 - settle, rebound);
        }
    }

    private static float ease(float t) {
        float x = Mth.clamp(t, 0, 1);
        return x * x * (3 - 2 * x);
    }

    @Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, value = Dist.CLIENT)
    public static final class HammerView {
        @SubscribeEvent
        public static void renderHand(RenderHandEvent event) {
            var mc = Minecraft.getInstance();
            var player = mc.player;
            if (player == null || !player.isUsingItem() || player.getUsedItemHand() != event.getHand()
                    || !event.getItemStack().is(PyrionForgeRegistries.SMITHING_HAMMER.get())) return;
            var arm = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
            var pose = event.getPoseStack();
            var stroke = HammerStroke.sample(SmithingHammer.DURATION - player.getUseItemRemainingTicks() + event.getPartialTick());
            float angle = -40 * stroke.lift + 61 * stroke.impact - 10 * stroke.rebound;
            int side = arm == HumanoidArm.RIGHT ? 1 : -1;
            pose.pushPose();
            pose.translate(side * .47f, -.45f - .6f * event.getEquipProgress(), -.72f);
            pose.mulPose(Axis.YP.rotationDegrees(side * 18));
            pose.mulPose(Axis.XP.rotationDegrees(-angle));
            mc.gameRenderer.itemInHandRenderer.renderItem(player, event.getItemStack(),
                    side > 0 ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    side < 0, pose, event.getMultiBufferSource(), event.getPackedLight());
            pose.popPose();
            event.setCanceled(true);
        }
    }

    private record Parts(PoseStack.Pose transform, VertexConsumer out, int light, int overlay) {
        void box(ResourceLocation texture, float x, float y, float z, float X, float Y, float Z) {
            var sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(texture);
            face(sprite, light, Direction.NORTH, X,Y,z, x,Y,z, x,y,z, X,y,z);
            face(sprite, light, Direction.SOUTH, x,Y,Z, X,Y,Z, X,y,Z, x,y,Z);
            face(sprite, light, Direction.WEST, x,Y,z, x,Y,Z, x,y,Z, x,y,z);
            face(sprite, light, Direction.EAST, X,Y,Z, X,Y,z, X,y,z, X,y,Z);
            face(sprite, light, Direction.UP, x,Y,z, X,Y,z, X,Y,Z, x,Y,Z);
            face(sprite, light, Direction.DOWN, x,y,Z, X,y,Z, X,y,z, x,y,z);
        }

        private void face(TextureAtlasSprite sprite, int brightness, Direction normal,
                          float x, float y, float z, float X, float Y, float Z,
                          float a, float b, float c, float A, float B, float C) {
            float u = (Math.abs(X-x) + Math.abs(Z-z));
            float v = (Math.abs(b-Y) + Math.abs(c-Z));
            vertex(sprite, brightness, normal, x,y,z, 0,0);
            vertex(sprite, brightness, normal, A,B,C, 0,v);
            vertex(sprite, brightness, normal, a,b,c, u,v);
            vertex(sprite, brightness, normal, X,Y,Z, u,0);
        }

        private void vertex(TextureAtlasSprite sprite, int brightness, Direction normal,
                            float x, float y, float z, float u, float v) {
            out.vertex(transform.pose(), x, y, z).color(255, 255, 255, 255)
                    .uv(sprite.getU(Math.min(16, u)), sprite.getV(Math.min(16, v)))
                    .overlayCoords(overlay).uv2(brightness)
                    .normal(transform.normal(), normal.getStepX(), normal.getStepY(), normal.getStepZ()).endVertex();
        }
    }
}
