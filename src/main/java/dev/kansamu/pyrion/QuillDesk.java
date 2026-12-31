package dev.kansamu.pyrion;

import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import static dev.kansamu.pyrion.ResearchPlan.Motion;
import static dev.kansamu.pyrion.ResearchTableRenderer.Scene;

/** The page, pen and ink belong to the desk. A specimen supplies the image to be bound. */
final class QuillDesk {
    private static final ResourceLocation PAPER = Pyrion.id("block/forge/milk");
    private static final ResourceLocation INK = Pyrion.id("block/forge/inkblue");
    private static final ResourceLocation SPINE = Pyrion.id("block/forge/binding");
    private static final ResourceLocation GOLD = Pyrion.id("block/forge/foiled");
    private static final ResourceLocation FIRE = Pyrion.id("block/forge/pollen");
    private static final ResourceLocation FEATHER = Pyrion.id("block/forge/selvage");
    private static final ResourceLocation LEAF = Pyrion.id("block/forge/fennel");
    private static final ResourceLocation BUD = Pyrion.id("block/forge/leaflight");
    private static final ResourceLocation BARK = Pyrion.id("block/jadevein_log");

    private static final ResourceLocation PALE=Pyrion.id("block/forge/nib");
    private static final ResourceLocation RED=Pyrion.id("block/forge/rouge");
    private static final ResourceLocation RAG=Pyrion.id("block/forge/rag");
    private static final ResourceLocation EDGE=Pyrion.id("block/forge/gilt_edge");
    private static final ResourceLocation CLOTH=Pyrion.id("block/forge/cover");
    private static final ResourceLocation SKIN=Pyrion.id("block/forge/leather");
    private static final ResourceLocation HEM=Pyrion.id("block/forge/stitch");
    private static final ResourceLocation LOWER=Pyrion.id("block/forge/penbase");
    private static final ResourceLocation CLAY=Pyrion.id("block/forge/porcelain");
    private static final ResourceLocation GLASS=Pyrion.id("block/forge/flask");
    private static final ResourceLocation WOOD=Pyrion.id("block/forge/joint");
    static void write(Scene scene) {
        float tree = scene.phase(Motion.TREE);
        float vein = scene.phase(Motion.VEIN);
        float time = Math.max(tree, vein);
        boolean sealed = scene.piece().sample.getItem() instanceof SpellPage;
        boolean grove = tree > 0 || scene.piece().sample.is(Pyrion.GROVE_PAGE.get());
        var pose = scene.pose();
        var parts = scene.parts(scene.light());
        // Bound cover, raised page edges, ribbon and a stoppered ink well.
        parts.box(SKIN, -6.9f, 0, -4, 6.9f, .55f, 5.4f);
        parts.box(SKIN, -.52f, 0, -4.1f, .52f, .7f, 5.5f);
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            pose.translate(side * 3.4, 0, 0);
            var leaf = scene.parts(scene.light());
            leaf.box(GOLD, -3.25f, .55f, -3.85f, 3.25f, .76f, 5.2f);
            leaf.box(RAG, -3.18f, .76f, -3.75f, 3.18f, 1.16f, 5.1f);
            leaf.box(PAPER, -3.1f, 1.16f, -3.67f, 3.1f, 1.28f, 5);
            leaf.box(SPINE, -2.36f, 1.28f, -2.82f, .76f, 1.33f, -2.45f);
            leaf.box(GOLD, 1.03f, 1.28f, -2.82f, 2.44f, 1.33f, -2.45f);
            pose.popPose();
        }
        parts.box(RED, -.28f, 1.17f, -.8f, .28f, 1.3f, 5.45f);
        parts.box(RED,-.28f,.1f,5.45f,.28f,1.3f,5.63f);
        parts.box(RED,-.28f,.05f,5.6f,.28f,.19f,7.3f);
        parts.box(GOLD,-.4f,.04f,7.3f,.4f,.24f,7.66f);
        parts.box(GLASS,4.03f,.45f,-7.14f,6.92f,1.59f,-4.36f);
        parts.box(EDGE,5.18f,.72f,-4.38f,5.8f,1.38f,-4.29f);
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
        stand.box(WOOD, -5.6f, 0, -7.1f, -2, .66f, -4.25f);
        stand.box(GOLD, -5.4f, .66f, -7, -2.2f, .95f, -4.35f);
        pose.pushPose();
        pose.translate(-3.8, 2.6 + 2.5 * Mth.sin(time * Mth.PI), -5.65);
        pose.mulPose(Axis.YP.rotationDegrees(30 + time * 270));
        float size = Math.min(1, (1 - time) * 5);
        pose.scale(size, size, size);
        var stone = scene.parts(WorkshopGlow.light(scene.light(), 9 + 6 * Mth.sin(time * Mth.PI)));
        stone.box(RED, -.5f, -1.6f, -.5f, .5f, 1.7f, .5f);
        stone.box(RED, -1.16f, -.87f, -1, 1.16f, 1, 1);
        stone.box(GOLD,-.49f,.98f,-.51f,.51f,1.38f,.51f);
        stone.box(FIRE,-.85f,-.7f,.998f,-.29f,.7f,1.055f);
        stone.box(PAPER,-.83f,.12f,1.053f,-.31f,.57f,1.08f);
        stone.box(FIRE,1.15f,-.55f,-.58f,1.19f,.58f,.36f);
        stone.box(GOLD,-1.18f,-.72f,-.39f,-1.15f,.21f,.22f);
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
        if(travel>.94f&&lift<.09f){
            var tip=scene.parts(LightTexture.FULL_BRIGHT);
            float h=.18f+.07f*Mth.cos(stride*2);
            tip.box(FIRE,-h,0,-h,h,h*1.6f,h);
            tip.box(PAPER,-h*.42f,-.02f,-h*1.04f,h*.42f,h*2.35f,h*1.04f);
        }
        float sweep = Mth.sin(lift * Mth.PI);
        pose.mulPose(Axis.ZP.rotationDegrees(-13 - travel * (10 + 3 * Mth.sin(4 * stride - .4f) - 13 * sweep)));
        pose.mulPose(Axis.XP.rotationDegrees(-14 + 6 * sweep));
        feather(scene.parts(scene.light()));
        pose.popPose();
    }
    static void feather(WorkshopRenderer.Parts pen){
        pen.box(INK,-.095f,0,-.09f,.095f,.48f,.09f);
        pen.box(GOLD,-.205f,.45f,-.19f,.205f,2.42f,.19f);
        pen.box(INK,-.258f,1.63f,-.238f,.258f,2.08f,.238f);
        pen.box(EDGE,-.254f,2.11f,-.22f,.254f,2.38f,.22f);
        pen.box(GOLD,-.115f,2.38f,-.2f,.115f,9.2f,.2f);
        for(int i=0;i<9;i++){
            float y=2.62f+i*.78f;
            float w=switch(i){case 0,8->.46f;case 1,7->.78f;case 2,6->1.07f;default->1.27f;};
            var a=i==8?PAPER:i>=5?PALE:i==0?LOWER:FEATHER;
            pen.box(a,.11f,y,-.135f,i==4?w*.65f:w,y+.78f,.135f);
            pen.box(i>6?PAPER:i>4?PALE:i>1?FEATHER:LOWER,-(i==2||i==6?w*.55f:w),y+.27f,-.12f,-.11f,y+1.05f,.12f);
        }
    }

    private static void imprint(Scene scene, boolean grove, float progress) {
        var marks = scene.parts(scene.light());
        String[] cells = grove
            ? new String[]{"...llg...","..lgggl..",".lgagggl.","ggggggagl",".gaggggg.","..gbbbg..","...bbb...","....b....","...aba..."}
            : new String[]{"a.......a","lag...gal","laaabaaal",".arabara.",".aaabaaa.","..rrbrr..",".aalblaa.",".a..b..a.","........."};
        int reveal=(int)(9*smooth((progress-.05f)*2.9f));
        for(int row=0;row<reveal;row++)for(int col=0;col<9;col++){
            char c=cells[row].charAt(col);
            if(c=='.')continue;
            var color=switch(c){case 'a'->GOLD;case 'b'->INK;case 'l'->grove?BUD:RAG;case 'r'->RED;default->grove?LEAF:RED;};
            float x=-5.61f+col*.49f,z=-1.53f+row*.54f;
            marks.box(color,x,1.28f,z,x+.49f,1.341f,z+.54f);
        }
        if(progress>.87f){
            float size=smooth((progress-.87f)*12);
            var pose=scene.pose();pose.pushPose();pose.translate(5.54f,1.325f,3.99f);pose.scale(size,size,size);
            var wax=scene.parts(scene.light());
            wax.box(RED,-.71f,0,-.48f,.71f,.15f,.48f);
            wax.box(RED,-.48f,0,-.71f,.48f,.161f,.71f);
            wax.box(EDGE,-.38f,.16f,-.105f,.38f,.22f,.105f);
            wax.box(EDGE,-.106f,.16f,-.45f,.106f,.23f,.45f);
            pose.popPose();
        }
    }

    static void cutting(Scene scene) {
        var pot = scene.parts(scene.light());
        pot.box(CLAY, -1.85f, 0, -1.85f, 1.85f, 1.8f, 1.85f);
        pot.box(GOLD, -2.2f, 1.8f, -2.2f, 2.2f, 2.25f, 2.2f);
        pot.box(WOOD, -1.85f, 2.25f, -1.85f, 1.85f, 2.43f, 1.85f);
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
            limb.box(LEAF,x-.66f,1.07f,-1.92f,x+.64f,1.91f,-.9f);
            limb.box(BUD,x-1.92f,1.29f,-.55f,x-1.01f,2.02f,.52f);
            limb.box(EDGE,x-.51f,2.46f,-.38f,x+.38f,2.71f,.37f);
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
            vein.box(RED, -.53f, 0, -.53f, .53f, height, .53f);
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
            wing.box(RAG,.85f,.44f,-.21f,2.66f,1.46f,.21f);
            wing.box(PAPER,2.45f,.84f,-.25f,3.43f,2.14f,.25f);
            wing.box(RED,1.32f,.43f,-.28f,2.15f,1.28f,.28f);
            wing.box(EDGE,1.54f,.71f,-.31f,1.96f,1.12f,.31f);
            wing.box(GOLD,.21f,1.43f,-.15f,.46f,2.36f,.15f);
            wing.box(FIRE, .35f, -1.25f, -.16f, 2.25f, 0, .16f);
            wing.box(PAPER, 1.12f, -2.4f, -.13f, 1.78f, -1.25f, .13f);
            pose.popPose();
        }
        pose.popPose();
    }
}
