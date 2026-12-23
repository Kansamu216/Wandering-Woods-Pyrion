package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import static dev.kansamu.pyrion.ResearchPlan.Motion;

/** All instruments share the table's surface origin and one animation clock, in sixteenths of a block. */
final class ResearchTableRenderer implements BlockEntityRenderer<ResearchTable.Top> {
    private static final ResourceLocation WOOD = Pyrion.id("block/forge/walnut");
    private static final ResourceLocation DARK = Pyrion.id("block/forge/blued");
    private static final ResourceLocation GOLD = Pyrion.id("block/forge/old_brass");
    private static final ResourceLocation STEEL = Pyrion.id("block/forge/pewter");
    private static final ResourceLocation EDGE = Pyrion.id("block/forge/steel_edge");
    private static final ResourceLocation IVORY = Pyrion.id("block/forge/ivory_slip");
    private static final ResourceLocation WRAP = Pyrion.id("block/forge/claret_wrap");
    private static final ResourceLocation EMBER = Pyrion.id("block/forge/ember");

    private interface Instrument {
        void draw(Scene scene);
    }

    private final Map<Item, Instrument> instruments = Map.of(
            Pyrion.CRUCIBLE.get(), ResearchTableRenderer::crucible,
            Pyrion.CRYSTAL.get(), QuillDesk::write,
            Pyrion.GROVE_PAGE.get(), QuillDesk::write,
            Pyrion.MOTH_PAGE.get(), QuillDesk::write,
            WorkshopTrees.JADEVEIN.sapling.get().asItem(), QuillDesk::cutting,
            Pyrion.REED_SPRING.get(), ResearchTableRenderer::reed,
            Pyrion.RING_BLOOM.get().asItem(), ResearchTableRenderer::flower,
            Items.IRON_INGOT, ResearchTableRenderer::ingot,
            Pyrion.RING_INGOT.get(), ResearchTableRenderer::ingot);

    record Scene(ResearchPiece piece, float partial, PoseStack pose, MultiBufferSource buffers,
                         int light, int overlay) {
        WorkshopRenderer.Parts parts(int brightness) {
            var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
            return new WorkshopRenderer.Parts(pose.last(), buffer, brightness, overlay);
        }

        float phase(Motion motion) { return piece.phase(motion, partial); }
    }

    @Override public AABB getRenderBoundingBox(ResearchTable.Top top) {
        var bounds = new AABB(top.getBlockPos()).inflate(.4, 0, .4).expandTowards(0, 1.25, 0);
        for (var piece : top.pieces) {
            if (piece.phase(Motion.WAVE, .5f) > 0 || piece.phase(Motion.TRACE, .5f) > 0
                    || piece.phase(Motion.INFUSE, .5f) > 0) {
                bounds = bounds.expandTowards(piece.from).expandTowards(piece.to);
            } else if (piece.phase(Motion.TREE, .5f) > 0 || piece.phase(Motion.VEIN, .5f) > 0) {
                bounds = bounds.expandTowards(piece.from);
            }
        }
        return bounds;
    }

    @Override public void render(ResearchTable.Top top, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        pose.pushPose();
        pose.translate(0, 1.001, 0);
        pose.scale(1f / 16, 1f / 16, 1f / 16);
        boolean showQuill = true;
        for (int i = 0; i < top.pieces.size(); i++) {
            var piece = top.pieces.get(i);
            if (piece.x > 9 && piece.z < 7) {
                showQuill = false;
                break;
            }
        }
        if (showQuill) {
            pose.pushPose();
            pose.translate(10.8, .04, 3.2);
            pose.scale(.68f, .68f, .68f);
            var parts = new WorkshopRenderer.Parts(pose.last(),
                    buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
            parts.box(IVORY, 0, 0, -3, 6.5f, .09f, 3.6f);
            parts.box(DARK, 4.8f, .09f, -3.4f, 6.9f, 1.55f, -1.3f);
            parts.box(GOLD, 5.1f, 1.55f, -3.1f, 6.6f, 1.83f, -1.6f);
            pose.translate(5.8, 1.8, -2.4);
            pose.mulPose(Axis.ZP.rotationDegrees(26));
            parts.box(GOLD, -.12f, -.2f, -.12f, .12f, 7.4f, .12f);
            for (int i = 0; i < 6; i++) {
                float width = Math.min(i + 1, 6 - i) * .37f;
                parts.box(IVORY, -width, i + 1.6f, -.1f, width, i + 2.6f, .1f);
            }
            pose.popPose();
        }
        for (var piece : top.pieces) {
            pose.pushPose();
            pose.translate(piece.x, 0, piece.z);
            var scene = new Scene(piece, partial, pose, buffers, light, overlay);
            PyrionEffects.transfer(scene);
            pose.mulPose(Axis.YP.rotationDegrees(180 - piece.facing.toYRot()));
            float size = piece.radius == 6 ? .82f : .88f;
            pose.scale(size, size, size);
            pose.translate(0, .38f * Mth.sin(scene.phase(Motion.PULSE) * Mth.PI), 0);
            instruments.getOrDefault(piece.sample.getItem(), ResearchTableRenderer::sample).draw(scene);
            if (scene.phase(Motion.INSCRIBE) > 0) {
                // The pen normally writes beside a specimen. Here the sheet is the specimen.
                if (piece.sample.is(Pyrion.RESEARCH_NOTE.get())) pose.translate(-2.34, .55, -5.2);
                QuillDesk.note(scene);
            }
            pose.popPose();
        }
        highlight(top, pose, buffers, overlay);
        pose.popPose();
    }

    private static void highlight(ResearchTable.Top top, PoseStack pose, MultiBufferSource buffers, int overlay) {
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || !mc.player.mayBuild()
                || !(mc.hitResult instanceof BlockHitResult hit) || !hit.getBlockPos().equals(top.getBlockPos())) return;
        var hand = mc.player.getMainHandItem();
        if (hand.is(Pyrion.RESEARCH_TABLE.get().asItem())) return;
        var target = top.target(hit);
        boolean placing = !mc.player.isShiftKeyDown() && !hand.isEmpty();
        if (!placing && target == null) return;
        var spot = placing ? top.spot(hit, hand, target) : new ResearchTable.Spot(target.top, target.x, target.z);
        if (spot == null) return;
        var offset = spot.owner().getBlockPos().subtract(top.getBlockPos());
        int x = spot.x() + offset.getX() * 16, z = spot.z() + offset.getZ() * 16;
        float radius = (placing ? ResearchPiece.radius(hand) : target.radius) - .12f;
        var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        var corners = new WorkshopRenderer.Parts(pose.last(), buffer, LightTexture.FULL_BRIGHT, overlay);
        var color = target == null ? GOLD : IVORY;
        for (int i = -1; i <= 1; i += 2) {
            for (int j = -1; j <= 1; j += 2) {
                float u = x + i * (radius - .77f), v = z + j * (radius - .77f);
                corners.box(color, u - .77f, 0, v + j * .6f - .15f, u + .77f, .05f, v + j * .6f + .15f);
                corners.box(color, u + i * .6f - .15f, 0, v - .75f, u + i * .6f + .15f, .045f, v + .75f);
            }
        }
    }

    private static void sample(Scene scene) {
        var item = scene.piece.sample;
        if (item.is(Pyrion.VIAL.get()) || item.getItem() instanceof SampleVial) {
            bottle(scene);
            return;
        }
        var renderer = Minecraft.getInstance().getItemRenderer();
        var model = renderer.getModel(item, scene.piece.top.getLevel(), null, 0);
        var pose = scene.pose;
        pose.pushPose();
        if (model.isGui3d()) {
            pose.translate(0, 3.5, 0);
            pose.scale(7, 7, 7);
        } else {
            pose.translate(0, .35, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(8.6f, 8.6f, 8.6f);
        }
        renderer.render(item, ItemDisplayContext.NONE, false, pose, scene.buffers, scene.light, scene.overlay, model);
        pose.popPose();
    }

    private static void bottle(Scene scene) {
        scene.pose.pushPose();
        scene.pose.scale(1.34f, 1.34f, 1.34f);
        ApothecaryRenderer.bottle(scene.piece.sample, scene.pose, scene.buffers, scene.light, scene.overlay);
        scene.pose.popPose();
    }

    private static void crucible(Scene scene) {
        var parts = scene.parts(scene.light);
        parts.box(DARK, -2.6f, 0, -2.6f, 2.6f, .6f, 2.6f);
        parts.box(GOLD, -2.2f, .6f, -2.2f, 2.2f, 1, 2.2f);
        parts.box(DARK, -3, 1, -3, 3, 2.85f, 3);
        for (int i = 0; i < 4; i++) {
            scene.pose.pushPose();
            scene.pose.mulPose(Axis.YP.rotationDegrees(90 * i));
            var edge = scene.parts(scene.light);
            edge.box(STEEL, -3, 2.85f, -3, 2.35f, 3.6f, -2.35f);
            edge.box(GOLD, -3.25f, 3.6f, -3.25f, 2.55f, 3.98f, -2.55f);
            edge.box(WRAP, -1.15f, 1.36f, -3.09f, 1.15f, 2.82f, -3);
            edge.box(GOLD, -.39f, 1.8f, -3.18f, .39f, 2.57f, -3.09f);
            if (i % 2 == 1) {
                edge.box(GOLD, -1.35f, 2.65f, -4.12f, 1.35f, 3.12f, -3);
                edge.box(WOOD, -1.55f, 2.5f, -4.44f, 1.55f, 3.3f, -4.12f);
            }
            scene.pose.popPose();
        }
        float t = scene.phase(Motion.INFUSE);
        if (t > 0) {
            float rise = .67f * Mth.sin(t * Mth.PI);
            scene.parts(LightTexture.FULL_BRIGHT).box(EMBER, -2.33f, 2.86f, -2.33f, 2.33f, 2.9f + rise, 2.33f);
        }
    }

    private static void reed(Scene scene) {
        var parts = scene.parts(scene.light);
        parts.box(WOOD, -3.5f, 0, -2, 3.5f, .8f, 2);
        parts.box(GOLD, -3, .8f, -1.5f, 3, 1.15f, 1.5f);
        parts.box(WRAP, -1.75f, 1.15f, -.9f, 1.75f, 2.1f, .9f);
        parts.box(DARK, -1.6f, 2.1f, -.55f, 1.6f, 2.8f, .55f);
        float t = scene.phase(Motion.PLUCK);
        float flex = Mth.sin(8 * Mth.PI * t) * (1 - t) * (1 - t);
        for (int side = -1; side <= 1; side += 2) {
            var pose = scene.pose;
            pose.pushPose();
            pose.translate(1.22f * side, 2.8, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(side * flex * 11));
            var tine = scene.parts(scene.light);
            tine.box(DARK, -.38f, 0, -.5f, .38f, 4.5f, .5f);
            tine.box(EDGE, -.26f, .3f, -.59f, .26f, 4.5f, -.5f);
            tine.box(GOLD, -.43f, 4.5f, -.55f, .43f, 4.95f, .55f);
            tine.box(IVORY, -.33f, 4.95f, -.45f, .33f, 5.25f, .45f);
            pose.popPose();
        }
    }

    private static void ingot(Scene scene) {
        boolean ringing = scene.piece.sample.is(Pyrion.RING_INGOT.get());
        var parts = scene.parts(scene.light);
        parts.box(ringing ? DARK : EDGE, -4, 0, -2, 4, .5f, 2);
        parts.box(ringing ? WRAP : STEEL, -3.85f, .5f, -1.9f, 3.85f, 1.65f, 1.9f);
        parts.box(ringing ? GOLD : EDGE, -3.6f, 1.65f, -1.7f, 3.6f, 1.95f, 1.7f);
        parts.box(ringing ? IVORY : STEEL, -3.35f, 1.95f, -1.5f, 3.35f, 2.2f, 1.5f);
        if (ringing) {
            parts.box(DARK, -1, 2.2f, -.5f, 1, 2.28f, .5f);
            parts.box(GOLD, -.5f, 2.28f, -.5f, .5f, 2.4f, .5f);
        }
    }

    private static void flower(Scene scene) {
        var parts = scene.parts(scene.light);
        parts.box(DARK, -2.5f, 0, -2.5f, 2.5f, .5f, 2.5f);
        parts.box(WRAP, -2.15f, .5f, -2.15f, 2.15f, 1.35f, 2.15f);
        parts.box(GOLD, -2.55f, 1.35f, -2.55f, 2.55f, 1.7f, 2.55f);
        parts.box(WOOD, -2.2f, 1.7f, -2.2f, 2.2f, 1.86f, 2.2f);
        float t = scene.phase(Motion.BLOOM);
        float opening = Mth.sin(Mth.PI * Mth.sqrt(t));
        var pose = scene.pose;
        pose.pushPose();
        pose.translate(0, 1.85, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(9 * Mth.sin(5 * Mth.PI * t) * (1 - t)));
        var core = scene.parts(WorkshopGlow.light(scene.light, 10 + 5 * opening));
        core.box(GOLD, -.85f, 0, -.85f, .85f, 2.1f, .85f);
        core.box(EMBER, -.55f, 2.1f, -.55f, .55f, 3.05f + opening, .55f);
        core.box(IVORY, -.4f, 3.05f + opening, -.4f, .4f, 3.55f + opening, .4f);
        for (int i = 0; i < 6; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(60 * i + 15));
            pose.translate(0, .3, .9);
            boolean outer = i % 2 == 0;
            pose.mulPose(Axis.XP.rotationDegrees((outer ? 41 : 17) + (outer ? 22 : 13) * opening));
            float length = outer ? 3.15f : 3.8f;
            var petal = scene.parts(WorkshopGlow.light(scene.light, 9 + 6 * opening));
            petal.box(WRAP, -.62f, 0, -.43f, .62f, length - 1, .43f);
            petal.box(GOLD, -.66f, length - 1, -.48f, .66f, length - .35f, .48f);
            petal.box(IVORY, -.52f, length - .35f, -.38f, .52f, length + .58f, .38f);
            petal.box(IVORY, -.27f, length + .58f, -.3f, .27f, length + 1, .3f);
            pose.popPose();
        }
        pose.popPose();
        if (t > 0) PyrionEffects.bloom(scene, t);
    }
}
