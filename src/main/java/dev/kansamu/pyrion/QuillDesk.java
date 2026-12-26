package dev.kansamu.pyrion;

import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import static dev.kansamu.pyrion.ResearchPlan.Motion;
import static dev.kansamu.pyrion.ResearchTableRenderer.Scene;

/** The page, pen and ink belong to the desk. A specimen supplies the image to be bound. */
final class QuillDesk {
    private static final ResourceLocation PAPER = Pyrion.id("block/forge/ivory_slip");
    private static final ResourceLocation INK = Pyrion.id("block/forge/inkplume");
    private static final ResourceLocation SPINE = Pyrion.id("block/forge/claret_wrap");
    private static final ResourceLocation GOLD = Pyrion.id("block/forge/old_brass");
    private static final ResourceLocation FIRE = Pyrion.id("block/forge/ember");
    private static final ResourceLocation FEATHER = Pyrion.id("block/forge/river");
    private static final ResourceLocation LEAF = Pyrion.id("block/forge/fern");
    private static final ResourceLocation BUD = Pyrion.id("block/forge/sage_mat");
    private static final ResourceLocation BARK = Pyrion.id("block/jadevein_log");

    static void write(Scene scene) {
        float tree = scene.phase(Motion.TREE);
        float vein = scene.phase(Motion.VEIN);
        float time = Math.max(tree, vein);
        boolean sealed = scene.piece().sample.getItem() instanceof SpellPage;
        boolean grove = tree > 0 || scene.piece().sample.is(Pyrion.GROVE_PAGE.get());
        var pose = scene.pose();
        var parts = scene.parts(scene.light());
        // Bound cover, raised page edges, ribbon and a stoppered ink well.
        parts.box(SPINE, -6.9f, 0, -4, 6.9f, .55f, 5.4f);
        parts.box(INK, -.52f, 0, -4.1f, .52f, .7f, 5.5f);
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            pose.translate(side * 3.4, 0, 0);
            var leaf = scene.parts(scene.light());
            leaf.box(GOLD, -3.25f, .55f, -3.85f, 3.25f, .76f, 5.2f);
            leaf.box(PAPER, -3.18f, .76f, -3.75f, 3.18f, 1.16f, 5.1f);
            leaf.box(PAPER, -3.1f, 1.16f, -3.67f, 3.1f, 1.28f, 5);
            leaf.box(SPINE, -2.36f, 1.28f, -2.82f, .76f, 1.33f, -2.45f);
            leaf.box(GOLD, 1.03f, 1.28f, -2.82f, 2.44f, 1.33f, -2.45f);
            pose.popPose();
        }
        parts.box(SPINE, -.28f, 1.17f, -.8f, .28f, 1.3f, 6.65f);
        parts.box(GOLD, -.32f, 1.17f, 6.65f, .32f, 1.36f, 7);
        parts.box(INK, 4.1f, 0, -7.1f, 6.85f, 1.9f, -4.4f);
        parts.box(GOLD, 4.38f, 1.9f, -6.8f, 6.57f, 2.22f, -4.7f);
        parts.box(INK, 4.65f, 2.22f, -6.5f, 6.3f, 2.45f, -5);

        if (!sealed) crystal(scene, time);
        float progress = sealed ? 1 : smooth(time / .84f);
        script(scene, progress, time > 0, grove);
        if (time > 0 || sealed) imprint(scene, grove, sealed ? 1 : time);
        if (time == 0) return;
        PyrionEffects.inscription(scene, grove, time);
        float appear = smooth((time - .245f) * 3.55f);
        float fold = smooth((1 - time) * 6);
        if (appear <= 0) return;
        pose.pushPose();
        pose.translate(-3.4, 1.45 + fold * (.62 + .28 * Mth.sin(time * 12)), 1);
        pose.mulPose(Axis.YP.rotationDegrees(25 - time * 48));
        pose.scale(fold, fold, fold);
        if (grove) tree(scene, appear);
        else wingedVein(scene, appear, time);
        pose.popPose();
    }

    private static float smooth(float t) {
        float f = Mth.clamp(t, 0, 1);
        return f * f * (3 - 2 * f);
    }

    private static void crystal(Scene scene, float time) {
        var pose = scene.pose();
        var stand = scene.parts(scene.light());
        stand.box(INK, -5.6f, 0, -7.1f, -2, .66f, -4.25f);
        stand.box(GOLD, -5.4f, .66f, -7, -2.2f, .95f, -4.35f);
        pose.pushPose();
        pose.translate(-3.8, 2.6 + 2.5 * Mth.sin(time * Mth.PI), -5.65);
        pose.mulPose(Axis.YP.rotationDegrees(30 + time * 270));
        float size = Math.min(1, (1 - time) * 5);
        pose.scale(size, size, size);
        var stone = scene.parts(WorkshopGlow.light(scene.light(), 9 + 6 * Mth.sin(time * Mth.PI)));
        stone.box(SPINE, -.5f, -1.6f, -.5f, .5f, 1.7f, .5f);
        stone.box(SPINE, -1.16f, -.87f, -1, 1.16f, 1, 1);
        stone.box(FIRE, -.78f, -.64f, -1.06f, .18f, .68f, -1);
        stone.box(PAPER, -.73f, .13f, -1.1f, -.24f, .62f, -1.06f);
        pose.popPose();
    }

    static void note(Scene scene) {
        var pose = scene.pose();
        pose.pushPose();
        pose.translate(0, -.77, 4.6);
        pose.scale(.72f, .72f, .63f);
        scene.parts(scene.light()).box(PAPER, 0, 1.28f, -2.4f, 6.5f, 1.33f, 4.3f);
        script(scene, scene.phase(Motion.INSCRIBE), true, scene.piece().sample.is(Pyrion.RING_INGOT.get()));
        pose.popPose();
    }

    private static void script(Scene scene, float progress, boolean active, boolean full) {
        var parts = scene.parts(scene.light());
        int count = full ? 5 : 3;
        float lines = progress * count;
        for (int line = 0; line < lines; line++) {
            float z = -1.5f + line * 1.27f;
            float end = 1 + (4.6f - line % 3 * .5f) * Math.min(1, (lines - line) / .76f);
            parts.box(INK, 1, 1.33f, z, end, 1.37f, z + .24f);
            if (end > 3) parts.box(GOLD, 1.45f, 1.33f, z + .39f, end - .8f, 1.37f, z + .52f);
        }
        var pose = scene.pose();
        pose.pushPose();
        float line = Math.min(lines, count - .001f);
        int row = (int) line;
        float phase = line - row;
        float lift = row == count - 1 ? 0 : smooth((phase - .76f) / .24f);
        float stroke = Math.min(1, phase / .76f) * (1 - lift);
        float stride = line * 2 * Mth.PI;
        float travel = active ? smooth(progress * 10) * smooth((1 - progress) * 9) : 0;
        float x = 1 + stroke * (4.6f - row % 3 * .5f);
        float z = -1.5f + (row + lift) * 1.27f + .16f * Mth.sin(4 * stride);
        float height = 2.43f - 1.05f * travel + Mth.sin(travel * Mth.PI) * 2 + .75f * Mth.sin(lift * Mth.PI);
        pose.translate(Mth.lerp(travel, 5.48f, x), height,
                Mth.lerp(travel, -5.74f, z));
        PyrionEffects.nib(scene, travel, (x - 1) * (1 - lift));
        float sweep = Mth.sin(lift * Mth.PI);
        pose.mulPose(Axis.ZP.rotationDegrees(-13 - travel * (10 + 3 * Mth.sin(4 * stride - .4f) - 13 * sweep)));
        pose.mulPose(Axis.XP.rotationDegrees(-14 + 6 * sweep));
        var pen = scene.parts(scene.light());
        pen.box(INK, -.11f, 0, -.11f, .11f, .6f, .11f);
        pen.box(GOLD, -.22f, .6f, -.22f, .22f, 2.35f, .22f);
        pen.box(PAPER, -.11f, 2.35f, -.2f, .11f, 9.7f, .2f);
        for (int i = 0; i < 7; i++) {
            float width = Math.min(1.45f, Math.min(.54f + .42f * i, (7 - i) * .42f));
            float y = 2.7f + i;
            pen.box(i > 4 ? PAPER : FEATHER, .11f, y, -.12f, width, y + .99f, .12f);
            if (i != 2) pen.box(i < 2 ? INK : FEATHER, -width, y + .34f, -.12f, -.11f, y + 1.34f, .12f);
        }
        pose.popPose();
    }

    private static void imprint(Scene scene, boolean grove, float progress) {
        var marks = scene.parts(scene.light());
        marks.box(INK, -3.63f, 1.28f, -.2f, -3.27f, 1.33f, 3.5f);
        if (progress < .18f) return;
        for (int side = -1; side <= 1; side += 2) {
            float x = -3.45f + side;
            marks.box(grove ? LEAF : SPINE, x - .78f, 1.28f, -.74f, x + .78f, 1.33f, 1.05f);
            marks.box(grove ? BUD : GOLD, x - .45f, 1.28f, 1.05f, x + .45f, 1.33f, 1.92f);
        }
        if (grove) marks.box(LEAF, -4.17f, 1.28f, -1.44f, -2.72f, 1.34f, -.74f);
        if (progress > .87f) marks.box(SPINE, 4.42f, 1.34f, 3.25f, 5.72f, 1.53f, 4.56f);
    }

    static void cutting(Scene scene) {
        var pot = scene.parts(scene.light());
        pot.box(SPINE, -1.85f, 0, -1.85f, 1.85f, 1.8f, 1.85f);
        pot.box(GOLD, -2.2f, 1.8f, -2.2f, 2.2f, 2.25f, 2.2f);
        pot.box(INK, -1.85f, 2.25f, -1.85f, 1.85f, 2.43f, 1.85f);
        pot.box(BARK, -.28f, 2.43f, -.28f, .28f, 7.26f, .28f);
        var pose = scene.pose();
        for (int i = 0; i < 5; i++) {
            pose.pushPose();
            pose.translate(0, 3.3 + .85 * i, 0);
            pose.mulPose(Axis.YP.rotationDegrees(137 * i + 35));
            pose.mulPose(Axis.XP.rotationDegrees(61 - i * 8 + 16 * Mth.sin(scene.phase(Motion.PULSE) * Mth.PI)));
            var leaf = scene.parts(scene.light());
            leaf.box(LEAF, -.8f, 0, -.26f, .8f, 1.9f, .26f);
            leaf.box(BUD, -.51f, 1.9f, -.21f, .51f, 2.68f, .21f);
            pose.popPose();
        }
    }

    private static void tree(Scene scene, float growth) {
        var stem = scene.parts(LightTexture.FULL_BRIGHT);
        stem.box(GOLD, -.51f, 0, -.5f, .51f, 8.7f * growth, .5f);
        stem.box(PAPER, -.16f, 0, -.56f, .16f, 8.7f * growth, -.5f);
        for (int i = 0; i < 5; i++) {
            float bud = smooth((growth - .35f - i * .09f) * 3.5f);
            if (bud == 0) continue;
            var pose = scene.pose();
            pose.pushPose();
            pose.translate(0, (3.75f + i * 1.13f) * growth, 0);
            pose.mulPose(Axis.YP.rotationDegrees(i * 147 + 184));
            pose.scale(bud, bud, bud);
            var limb = scene.parts(LightTexture.FULL_BRIGHT);
            float x = i == 4 ? .62f : 3.1f - i * .16f;
            limb.box(GOLD, 0, 0, -.26f, x + .31f, .55f, .26f);
            limb.box(PAPER, x - .18f, -1.16f, -.16f, x + .18f, 1.23f, .16f);
            limb.box(FIRE, x - .4f, -2, -.4f, x + .4f, -.92f, .4f);
            limb.box(PAPER, x - .28f, -2.32f, -.28f, x + .28f, -2, .28f);
            limb.box(LEAF, x - 1.9f, .52f, -1.12f, x + 1.82f, 1.71f, 1.12f);
            limb.box(LEAF, x - 1.22f, .63f, -1.76f, x + 1.18f, 1.58f, 1.76f);
            limb.box(BUD, x - 1.16f, 1.71f, -1, x + 1.21f, 2.48f, .95f);
            pose.popPose();
        }
    }

    private static void wingedVein(Scene scene, float growth, float time) {
        var pose = scene.pose();
        for (int i = -1; i <= 1; i++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(24 * i));
            float height = growth * (i == 0 ? 4.7f : 3.1f);
            var vein = scene.parts(LightTexture.FULL_BRIGHT);
            vein.box(SPINE, -.53f, 0, -.53f, .53f, height, .53f);
            vein.box(FIRE, -.4f, height, -.4f, .4f, height + .73f, .4f);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0, (7.5 + .56 * Mth.sin(time * 25)) * growth, .8f);
        pose.mulPose(Axis.YP.rotationDegrees(26 * Mth.sin(time * 11)));
        pose.scale(growth, growth, growth);
        scene.parts(scene.light()).box(INK, -.32f, -1, -.42f, .32f, 1.66f, .42f);
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(side * (24 + 30 * Mth.sin(time * 40)) + (side < 0 ? 180 : 0)));
            var wing = scene.parts(LightTexture.FULL_BRIGHT);
            wing.box(GOLD, .3f, 0, -.14f, 3.22f, 1.77f, .14f);
            wing.box(PAPER, 1.42f, 1.77f, -.13f, 3.8f, 2.73f, .13f);
            wing.box(PAPER, .85f, .44f, -.21f, 2.66f, 1.46f, .21f);
            wing.box(FIRE, .35f, -1.25f, -.16f, 2.25f, 0, .16f);
            wing.box(PAPER, 1.12f, -2.4f, -.13f, 1.78f, -1.25f, .13f);
            pose.popPose();
        }
        pose.popPose();
    }
}
