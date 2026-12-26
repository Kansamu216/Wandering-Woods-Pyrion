package dev.kansamu.pyrion;

import net.minecraft.resources.ResourceLocation;
import static dev.kansamu.pyrion.WorkshopMotion.ANVIL_Y;
import static dev.kansamu.pyrion.WorkshopMotion.BILLET_X;
import static dev.kansamu.pyrion.WorkshopMotion.BILLET_Z;

/** Small fittings use the centre of the striking face as their local origin. */
final class ForgeWorkpiece {
    private static final ResourceLocation SCALE = metal("indigo"), STEEL = metal("steel_edge"), POLISHED = metal("pewter");
    private static final ResourceLocation BRONZE = metal("copper"), GOLD = metal("stud"), LIGHT = metal("ivory_slip");
    private static final ResourceLocation RED = metal("pyrion"), WINE = metal("madder"), HOT = metal("ember");
    private static final ResourceLocation VIOLET = metal("lilac_silk"), CRYSTAL = metal("porcelain");
    private static final int[] SIDES = {-1, 1};
    private final WorkshopRenderer.Parts parts;
    private final float elapsed;
    private final int stage;
    private final Profile profile;
    private enum Layer { FULL, BODY, SEAM }
    private final Layer layer;

    private static ResourceLocation metal(String name) { return Pyrion.id("block/forge/" + name); }

    // The instanced hammer and native workpiece must agree on the actual contact surface.
    record Profile(int stage, float elapsed, float travel) {
        static Profile sample(int stage, float elapsed, float phase, int duration) {
            // Seat one component while the hammer rises. Stop motion before the free fall.
            int start = Math.ceilDiv(stage * duration, 4);
            int end = Math.ceilDiv((stage + 1) * duration, 4);
            float rise = Math.max(1, end - start - 5);
            float t = Math.clamp((phase * duration - start) / rise, 0f, 1f);
            return new Profile(stage, elapsed, stage + t * t * (3 - 2 * t));
        }

        float closing(int blow) { return Math.clamp(travel - blow + 1, 0f, 1f); }
        float gemHeight() { return closing(2) * (1.5f - .45f * closing(3) - .28f * closing(4)); }
        float inlayHeight() { return 3.25f - stage * .26f; }

        float height(ForgingPlan.Operation operation) {
            return switch (operation) {
                case ROLLING -> WorkshopMotion.forming(stage, elapsed).height();
                case INLAY -> inlayHeight();
                case ASSEMBLY -> {
                    if (stage == 0) yield 1;
                    float height = Math.max(1.75f, Math.max(1.7f + .88f * closing(2), 1.7f + 1.18f * closing(3)));
                    yield closing(4) > 0 ? Math.max(height, 2.58f + .48f * closing(4)) : height;
                }
                case FITTING -> 2 + gemHeight();
                case GENERIC -> .75f;
            };
        }
    }

    ForgeWorkpiece(WorkshopRenderer.Parts parts, Profile profile) {
        this(parts,profile,Layer.FULL);
    }

    private ForgeWorkpiece(WorkshopRenderer.Parts parts, Profile profile, Layer layer) {
        this.layer=layer;
        this.parts = parts.warm(12 * WorkshopGlow.decay(profile.elapsed(), 5));
        this.profile = profile;
        this.stage = profile.stage();
        this.elapsed = profile.elapsed();
    }

    private void box(ResourceLocation material, float x, float z, float bottom, float width, float depth, float height) {
        if (layer==Layer.SEAM) return;
        drawBox(material,x,z,bottom,width,depth,height);
    }

    private void drawBox(ResourceLocation material, float x, float z, float bottom, float width, float depth, float height) {
        if (height < .005f || width < .005f || depth < .005f) return;
        float left = BILLET_X + x - width / 2, front = BILLET_Z + z - depth / 2;
        parts.box(material, left, ANVIL_Y + bottom, front, left + width, ANVIL_Y + bottom + height, front + depth);
    }

    // A stepped, clipped corner has the same pixel pitch as the bands on the hammer.
    private void rim(ResourceLocation material, float bottom, float width, float depth, float height, float cut) {
        box(material, 0, 0, bottom, width, depth - 2 * cut, height);
        for (int side : SIDES) box(material, 0, side * (depth - cut) / 2, bottom, width - 2 * cut, cut, height);
    }

    private float closing(int blow) { return profile.closing(blow); }

    private void glowingSeam(float x, float z, float y, float width, float depth, float height) {
        if (layer==Layer.BODY) return;
        if (elapsed >= 8) {
            drawBox(RED, x, z, y, width, depth, height);
            return;
        }
        var lit = parts.warm(7 + 8 * WorkshopGlow.decay(elapsed, 8));
        float left = BILLET_X + x - width / 2, front = BILLET_Z + z - depth / 2;
        lit.box(HOT, left, ANVIL_Y + y, front, left + width, ANVIL_Y + y + height, front + depth);
    }

    // Mesh identities are fixed. Texture atlas changes are handled by MachineVisual's reload cache.
    private static final MachineAnimation.Part[] BODY=stages(Layer.BODY,8);
    private static final MachineAnimation.Part[] HOT_SEAM=stages(Layer.SEAM,2);
    private static final MachineAnimation.Part[] COOL_SEAM=stages(Layer.SEAM,8);

    private static MachineAnimation.Part[] stages(Layer layer,float elapsed) {
        var meshes=new MachineAnimation.Part[5];
        for (int i=0;i<meshes.length;i++) {
            var shape=new Profile(i,elapsed,i);
            meshes[i]=MachineAnimation.Part.boxes(parts -> new ForgeWorkpiece(parts,shape,layer).press());
        }
        return meshes;
    }

    static void instance(Profile form,com.mojang.blaze3d.vertex.PoseStack pose,MachineAnimation.HeatedOutput out) {
        int heat=Math.round(12*WorkshopGlow.decay(form.elapsed,5));
        int seam=Math.max(heat,Math.round(7+8*WorkshopGlow.decay(form.elapsed,8)));
        out.heated(BODY[form.stage],pose,heat);
        out.heated((form.elapsed<8?HOT_SEAM:COOL_SEAM)[form.stage],pose,seam);
    }

    void press() {
        var shape = WorkshopMotion.forming(stage, elapsed);
        float w = shape.width(), d = shape.depth(), h = shape.height(), b = shape.bevel();
        float base = h * .17f, shoulder = h - b * .66f;
        rim(SCALE, 0, w-.4f, d-.4f, base, b);
        box(STEEL, 0, 0, base, w, d-2*b, shoulder-base);
        box(POLISHED, 0, (d-b)/2, base, w-2*b, b, shoulder-base);
        float span = w - 2*b, front = (b-d)/2;
        float edge = (shoulder-base)*.32f;
        box(SCALE, 0, front, base, span, b, edge);
        for (int side : SIDES) {
            box(POLISHED, side*span*.35f, front, base+edge, span*.30f, b, shoulder-base-edge);
        }
        glowingSeam(0, front, base+edge, span*.4f, b, shoulder-base-edge);
        // Scale flakes away at each blow, revealing a wider silver shoulder and a hot central vein.
        float ledge = b*.32f;
        rim(STEEL, shoulder, w-b, d-b, ledge, b*.55f);
        float skin = h-shoulder-ledge, band = (d-2*b)/5;
        for (int i = 0; i < 5; i++) {
            float z = (i-2)*band, bend = (2-Math.abs(i-2))*.37f;
            float vein = .45f + .09f*stage;
            float half = span/2;
            box(i == 0 ? LIGHT : POLISHED, (bend-vein-half)/2, z, h-skin, half+bend-vein, band, skin);
            glowingSeam(bend, z, h-skin, 2*vein, band, skin);
            box(i == 0 ? LIGHT : i == 4 ? STEEL : POLISHED, (bend+vein+half)/2, z, h-skin, half-bend-vein, band, skin);
        }
    }

    void inlay() {
        float gap = 2.3f * (1 - closing(1)) + .6f * (1 - closing(2));
        float height = profile.inlayHeight();
        rim(WINE, 0, 4, 7, .5f, 1);
        rim(RED, .5f, 3.6f, 6.4f, height-1.1f, .85f);
        rim(HOT, height-.6f, 2.6f, 5, .38f, .75f);
        box(LIGHT, -.4f, -.35f, height-.22f, .7f, 2.6f, .22f);
        for (int side : SIDES) {
            float x = side * (2.9f + gap);
            box(SCALE, x, 0, 0, 1.8f, 5, .45f);
            box(VIOLET, x, 0, .45f, 1.8f, 4, .95f);
            box(CRYSTAL, x - side*.32f, 0, 1.4f, .62f, 2.5f, .25f);
            float grip = closing(3) * .45f;
            for (int end : SIDES) {
                box(GOLD, x, end*2.16f, .45f, 1.65f, .36f, 1.15f);
                box(BRONZE, x - side*.5f, end*1.72f, 1.4f, .7f, .65f, grip);
            }
        }
    }

    void assemble() {
        float gap = 1.05f * (1 - closing(1));
        for (int sx : SIDES) for (int sz : SIDES) {
            float x = sx*(2.2f + gap), z = sz*(2.2f + gap);
            box(SCALE,x,z,0,4.4f,4.4f,.42f);
            box(STEEL,x,z,.42f,4.25f,4.25f,.5f);
            box(POLISHED,x,z+sz*1.65f,.92f,3.2f,.6f,.08f);
        }
        if (stage == 0) return;
        rim(BRONZE, .92f, 7.1f, 7.1f, .42f, .95f);
        rim(SCALE, 1.34f, 6.4f, 6.4f, .36f, .8f);
        float insert = closing(2);
        float rail = closing(3);
        for (int side : SIDES) {
            float x = side*(2.05f - insert*.85f);
            box(WINE,x,0,1.7f,1.85f,4.1f,.56f*insert);
            if (insert > .01f) glowingSeam(x,0,1.7f+.56f*insert,1.1f,3,.32f*insert);
            float z = side*(2.95f - rail*.30f);
            box(GOLD,0,z,1.7f,5.2f,1,1.02f*rail);
            box(LIGHT,0,z,1.7f+1.02f*rail,2.6f,.48f,.16f*rail);
            for (int end : SIDES) {
                box(BRONZE,side*3.48f,end*3.48f,.92f,1.04f,1.04f,.6f);
                box(GOLD,side*3.48f,end*3.48f,1.52f,.55f,.55f,.23f);
            }
            box(BRONZE,side*2.65f,0,1.7f,.7f,4.2f,closing(4)*1.12f);
        }
        box(LIGHT,0,0,2.58f,1.6f,1.6f,closing(4)*.48f);
    }

    void fit() {
        float offset = 1.5f*(1-closing(1));
        rim(SCALE, 0, 7.6f, 7.6f, .6f, 1.6f);
        rim(BRONZE, .6f, 6.8f, 6.8f, .35f, 1.2f);
        rim(WINE, .95f, 5.2f, 5.2f, .66f, 1);
        rim(RED, 1.61f, 4, 4, .39f, .7f);
        for (int side : SIDES) {
            float x = side*(3.5f+offset);
            box(SCALE,x+side*.45f,0,0,.55f,4.9f,.95f);
            box(STEEL,x,0,.95f,1.55f,5.2f,.74f);
            box(GOLD,x,0,1.69f,1.2f,3.4f,.31f);
            box(GOLD,0,side*2.96f,.95f,3, .62f, closing(3)*1.2f);
            box(LIGHT,0,side*2.96f,2.15f,1.5f,.45f,closing(4)*.36f);
        }
        float gem = profile.gemHeight();
        rim(CRYSTAL, 2, 3, 3, gem*.72f,.6f);
        rim(LIGHT, 2+gem*.72f, 1.95f, 1.95f, gem*.28f,.4f);
    }
}
