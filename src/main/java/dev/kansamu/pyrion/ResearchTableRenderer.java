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
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import static dev.kansamu.pyrion.ResearchPlan.Motion;

/** All instruments share the table's surface origin and one animation clock, in sixteenths of a block. */
final class ResearchTableRenderer implements BlockEntityRenderer<ResearchTable.Top> {
    private static final ResourceLocation WOOD = Pyrion.id("block/forge/pear");
    private static final ResourceLocation DARK = Pyrion.id("block/forge/inkblue");
    private static final ResourceLocation GOLD = Pyrion.id("block/forge/foiled");
    private static final ResourceLocation STEEL = Pyrion.id("block/forge/pewter");
    private static final ResourceLocation EDGE = Pyrion.id("block/forge/steel_edge");
    private static final ResourceLocation IVORY = Pyrion.id("block/forge/milk");
    private static final ResourceLocation WRAP = Pyrion.id("block/forge/binding");
    private static final ResourceLocation EMBER = Pyrion.id("block/forge/ember");
    private static final ResourceLocation THREAD = Pyrion.id("block/forge/gilt_edge");
    private static final ResourceLocation FEATHER = Pyrion.id("block/forge/selvage");
    private static final ResourceLocation PALE = Pyrion.id("block/forge/nib");
    private static final ResourceLocation PEN_BASE = Pyrion.id("block/forge/penbase");
    private static final ResourceLocation HERB = Pyrion.id("block/forge/fennel");
    private static final ResourceLocation RAG = Pyrion.id("block/forge/rag");
    private static final ResourceLocation RED = Pyrion.id("block/forge/rouge");
    private static final ResourceLocation BASE = Pyrion.id("block/forge/joint");
    private static final ResourceLocation BRONZE = Pyrion.id("block/forge/bronze");
    private static final ResourceLocation POT = Pyrion.id("block/forge/porcelain");
    private static final ResourceLocation BOTTLE = Pyrion.id("block/forge/flask");
    private static final ResourceLocation LEATHER = Pyrion.id("block/forge/leather");
    private static final ResourceLocation TRIM = Pyrion.id("block/forge/padedge");
    private static final ResourceLocation SILVER = Pyrion.id("block/forge/silver");
    private static final ResourceLocation IRON = Pyrion.id("block/forge/metal");

    private interface Instrument {
        void draw(Scene scene);
    }

    private final Map<Item, Instrument> instruments = Map.of(
            Pyrion.CRUCIBLE.get(), ResearchTableRenderer::crucible,
            Pyrion.CRYSTAL.get(), ResearchTableRenderer::writingDesk,
            Pyrion.GROVE_PAGE.get(), ResearchTableRenderer::writingDesk,
            Pyrion.MOTH_PAGE.get(), ResearchTableRenderer::writingDesk,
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
        if (top.pieces.isEmpty()) desk(top, pose, buffers, light, overlay);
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

    private static boolean hasBook(ResearchPiece piece) {
        return piece.sample.is(Pyrion.CRYSTAL.get()) || piece.sample.getItem() instanceof SpellPage;
    }

    private static boolean besideBook(ResearchTable.Top top) {
        if (top.getLevel() == null) return false;
        var state = top.getBlockState();
        for (var side : Direction.Plane.HORIZONTAL) {
            if (!state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side))) continue;
            var other = top.neighbor(side.getStepX(), side.getStepZ());
            if (other == null) continue;
            for (var piece : other.pieces) {
                if (hasBook(piece)) return true;
            }
        }
        return false;
    }

    private static void desk(ResearchTable.Top top, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = top.getBlockState();
        boolean north = state.getValue(PipeBlock.NORTH);
        boolean east = state.getValue(PipeBlock.EAST);
        boolean west = state.getValue(PipeBlock.WEST);
        boolean solo = !north && !east && !west && !state.getValue(PipeBlock.SOUTH);
        var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        var parts = new WorkshopRenderer.Parts(pose.last(), buffer, light, overlay);
        if (solo) {
            parts.box(BASE, 1.32f, .01f, 2.03f, 12.6f, .14f, 13.73f);
            parts.box(WRAP, 1.52f, .14f, 2.19f, 12.4f, .23f, 13.54f);
            for (int i = 0; i < 2; i++) {
                float x = i == 0 ? 1.93f : 11.8f;
                parts.box(TRIM, x, .23f, 2.72f, x + .18f, .262f, 13.1f);
                for (int j = 0; j < 2; j++) {
                    float z = j == 0 ? 2.69f : 12.62f;
                    parts.box(THREAD, x - .13f, .265f, z, x + .34f, .29f, z + .47f);
                }
            }
            pose.pushPose();
            pose.translate(6.89, .24, 8.3);
            pose.mulPose(Axis.YP.rotationDegrees(-10));
            specimenPage(new WorkshopRenderer.Parts(pose.last(), buffer, light, overlay));
            pose.popPose();
        } else {
            parts.box(WOOD, 7.09f, .01f, 7.9f, 8.91f, .034f, 8.1f);
            parts.box(WOOD, 7.9f, .012f, 7.09f, 8.1f, .035f, 8.91f);
            parts.box(THREAD, 7.75f, .035f, 7.75f, 8.25f, .05f, 8.25f);
            // Keep seams free for the open book and its own moving quill.
            if (north || (east && west) || besideBook(top)) return;
        }
        boolean left = !solo && !west;
        pose.pushPose();
        pose.translate(left ? 2.61 : 13.49, .04, left ? 4.88 : 3.01);
        var ink = new WorkshopRenderer.Parts(pose.last(), buffer, light, overlay);
        ink.box(DARK, -1.13f, 0, -1.13f, 1.13f, 1.35f, 1.13f);
        ink.box(BOTTLE, -1.21f, .4f, -1.21f, 1.21f, 1.22f, 1.21f);
        ink.box(GOLD, -.91f, 1.33f, -.91f, .91f, 1.68f, .91f);
        ink.box(DARK, -.64f, 1.68f, -.64f, .64f, 1.79f, .64f);
        pose.translate(0, 1.74, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(left ? -19 : 24));
        pose.mulPose(Axis.YP.rotationDegrees(left ? 17 : -14));
        pose.scale(.83f, .83f, .83f);
        feather(new WorkshopRenderer.Parts(pose.last(), buffer, light, overlay));
        pose.popPose();
    }

    private static void specimenPage(WorkshopRenderer.Parts page) {
        page.box(RAG, -3.49f, 0, -3.87f, 3.42f, .1f, 3.78f);
        page.box(IVORY, -3.24f, .1f, -4.43f, 3.68f, .21f, 3.47f);
        page.box(WRAP, -2.5f, .21f, -3.5f, .8f, .26f, -3.12f);
        page.box(GOLD, 1.14f, .21f, -3.49f, 2.91f, .26f, -3.1f);
        page.box(HERB, -1.41f, .21f, -.77f, -1.18f, .27f, 2.61f);
        page.box(HERB, -2.51f, .21f, -.73f, -1.36f, .29f, .51f);
        page.box(HERB, -1.22f, .21f, -1.61f, -.25f, .29f, -.42f);
        for (int i = 0; i < 3; i++) {
            float z = i * 1.05f;
            page.box(DARK, .47f, .21f, z - 1.43f, i == 2 ? 1.97f : 2.97f, .25f, z - 1.16f);
        }
        page.box(RED, 2, .21f, 1.83f, 3.07f, .39f, 2.8f);
        page.box(THREAD, 2.36f, .39f, 2.11f, 2.72f, .41f, 2.52f);
    }

    private static void feather(WorkshopRenderer.Parts pen) {
        pen.box(DARK, -.095f, 0, -.09f, .095f, .48f, .09f);
        pen.box(GOLD, -.205f, .45f, -.19f, .205f, 2.42f, .19f);
        pen.box(DARK, -.258f, 1.63f, -.238f, .258f, 2.08f, .238f);
        pen.box(THREAD, -.254f, 2.11f, -.22f, .254f, 2.38f, .22f);
        pen.box(GOLD, -.115f, 2.38f, -.2f, .115f, 9.2f, .2f);
        for (int i = 0; i < 9; i++) {
            float y = 2.62f + i * .78f;
            float width = switch (i) {
                case 0, 8 -> .46f;
                case 1, 7 -> .78f;
                case 2, 6 -> 1.07f;
                default -> 1.27f;
            };
            var right = i == 8 ? IVORY : i >= 5 ? PALE : i == 0 ? PEN_BASE : FEATHER;
            var left = i > 6 ? IVORY : i > 4 ? PALE : i > 1 ? FEATHER : PEN_BASE;
            pen.box(right, .11f, y, -.135f, i == 4 ? width * .65f : width, y + .78f, .135f);
            pen.box(left, i == 2 || i == 6 ? -width * .55f : -width, y + .27f, -.12f, -.11f, y + 1.05f, .12f);
        }
    }

    private static void writingDesk(Scene scene) {
        var parts = scene.parts(scene.light);
        parts.box(LEATHER, -7.93f, 0, -7.57f, 7.93f, .12f, 6.55f);
        parts.box(WRAP, -7.81f, .12f, -7.45f, 7.81f, .19f, 6.41f);
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? -7.57f : 7.43f;
            parts.box(TRIM, x, .19f, -7.1f, x + .14f, .24f, 6.03f);
            for (int j = 0; j < 2; j++) {
                float z = j == 0 ? -7.15f : 5.6f;
                parts.box(THREAD, x - .2f, .24f, z, x + .32f, .3f, z + .51f);
            }
        }
        scene.pose.pushPose();
        scene.pose.translate(0, .19, 0);
        QuillDesk.write(scene);
        scene.pose.popPose();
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
        pose.pushPose();
        // Lift the guide above the paper or binding without changing the hit surface.
        if (spot.owner().pieces.isEmpty()) pose.translate(0, .68, 0);
        else if (target != null && hasBook(target)) pose.translate(0, .27, 0);
        var corners = new WorkshopRenderer.Parts(pose.last(), buffer, LightTexture.FULL_BRIGHT, overlay);
        var color = target == null ? GOLD : IVORY;
        for (int i = -1; i <= 1; i += 2) {
            for (int j = -1; j <= 1; j += 2) {
                float u = x + i * (radius - .77f), v = z + j * (radius - .77f);
                corners.box(color, u - .77f, 0, v + j * .6f - .15f, u + .77f, .05f, v + j * .6f + .15f);
                corners.box(color, u + i * .6f - .15f, 0, v - .75f, u + i * .6f + .15f, .045f, v + .75f);
            }
        }
        pose.popPose();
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
        parts.box(BRONZE, -1.75f, 1.15f, -.9f, 1.75f, 2.1f, .9f);
        parts.box(IRON, -1.6f, 2.1f, -.55f, 1.6f, 2.8f, .55f);
        float t = scene.phase(Motion.PLUCK);
        float flex = Mth.sin(8 * Mth.PI * t) * (1 - t) * (1 - t);
        for (int side = -1; side <= 1; side += 2) {
            var pose = scene.pose;
            pose.pushPose();
            pose.translate(1.22f * side, 2.8, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(side * flex * 11));
            var tine = scene.parts(scene.light);
            tine.box(IRON, -.38f, 0, -.5f, .38f, 4.5f, .5f);
            tine.box(SILVER, -.26f, .3f, -.59f, .26f, 4.5f, -.5f);
            tine.box(GOLD, -.43f, 4.5f, -.55f, .43f, 4.95f, .55f);
            tine.box(IVORY, -.33f, 4.95f, -.45f, .33f, 5.25f, .45f);
            pose.popPose();
        }
    }

    private static void ingot(Scene scene) {
        boolean ringing = scene.piece.sample.is(Pyrion.RING_INGOT.get());
        var parts = scene.parts(scene.light);
        parts.box(ringing ? IRON : EDGE, -4, 0, -2, 4, .5f, 2);
        parts.box(ringing ? SILVER : STEEL, -3.85f, .5f, -1.9f, 3.85f, 1.65f, 1.9f);
        parts.box(ringing ? IRON : EDGE, -3.6f, 1.65f, -1.7f, 3.6f, 1.95f, 1.7f);
        parts.box(ringing ? SILVER : STEEL, -3.35f, 1.95f, -1.5f, 3.35f, 2.2f, 1.5f);
        if (ringing) {
            float wave = scene.phase(Motion.WAVE);
            float flux = wave <= .23f || wave >= .82f ? 0 : Mth.sin((wave - .23f) * Mth.PI / .59f);
            for (int sign = -1; sign <= 1; sign += 2) {
                float x = sign * 2.34f;
                parts.box(BRONZE, x - .18f, 2.2f, -1.47f, x + .18f, 2.25f, 1.49f);
                parts.box(GOLD, x - .14f, .6f, 1.898f, x + .14f, 1.56f, 1.93f);
                if (flux > 0) {
                    float glow = Mth.clamp(1 - 6 * Math.abs(wave - (.5f + sign * .115f)), 0, 1);
                    if (glow > 0) {
                        var shine = scene.parts(LightTexture.FULL_BRIGHT);
                        shine.box(THREAD, x - .17f, 2.255f, -1.4f * glow, x + .17f, 2.3f, 1.4f * glow);
                    }
                }
            }
            if (flux > 0) {
                var wavelet = scene.parts(LightTexture.FULL_BRIGHT);
                float h = 2.4f + flux * 2.8f;
                float w = .27f * flux;
                wavelet.box(THREAD, -w, h - w * 2.65f, -w, w, h + w * 2.65f, w);
                wavelet.box(IVORY, -w * 2.2f, h - w, -w - .02f, w * 2.2f, h + w, w + .02f);
            }
            parts.box(THREAD, -1, 2.2f, -.5f, 1, 2.28f, .5f);
            parts.box(GOLD, -.5f, 2.28f, -.5f, .5f, 2.4f, .5f);
        }
    }

    private static void flower(Scene scene) {
        var parts = scene.parts(scene.light);
        parts.box(BASE, -2.5f, 0, -2.5f, 2.5f, .5f, 2.5f);
        parts.box(POT, -2.15f, .5f, -2.15f, 2.15f, 1.35f, 2.15f);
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
            petal.box(RED, -.62f, 0, -.43f, .62f, length - 1, .43f);
            petal.box(GOLD, -.66f, length - 1, -.48f, .66f, length - .35f, .48f);
            petal.box(IVORY, -.52f, length - .35f, -.38f, .52f, length + .58f, .38f);
            petal.box(IVORY, -.27f, length + .58f, -.3f, .27f, length + 1, .3f);
            pose.popPose();
        }
        pose.popPose();
        if (t > 0) PyrionEffects.bloom(scene, t);
    }
}
