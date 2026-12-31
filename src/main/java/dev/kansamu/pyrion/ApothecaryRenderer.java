package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import dev.kansamu.fx.minecraft.FxCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ApothecaryRenderer implements BlockEntityRenderer<Apothecary.Contents> {
    private static final float RIM = 12.48f;
    private static final float SOCKET = 5.83f;
    // Front bevel, centre and rear bevel of the mechanical pot in tools/mechanical-brew-pot.cjs.
    private static final float[][] LIQUID_SURFACE = {
            {-.56f, -1}, {-1, -.56f}, {1, -.56f}, {.56f, -1},
            {-1, -.56f}, {-1, .56f}, {1, .56f}, {1, -.56f},
            {-1, .56f}, {-.56f, 1}, {.56f, 1}, {1, .56f}
    };
    private static final ResourceLocation BRASS = Pyrion.id("block/forge/old_brass");
    private static final ResourceLocation CORK = Pyrion.id("block/forge/walnut");
    private static final ResourceLocation GLASS = Pyrion.id("block/forge/pewter");
    private static final ResourceLocation WATER = Pyrion.id("block/alchemy/tide");
    private static final ResourceLocation GLOW = Pyrion.id("block/alchemy/glow");
    private static final ResourceLocation IRON = Pyrion.id("block/forge/blued");
    private static final ResourceLocation[] ESSENCE_COLORS = Alchemy.ESSENCES.stream()
            .map(essence -> Pyrion.id("block/alchemy/essence_" + essence.key())).toArray(ResourceLocation[]::new);
    private static final Infusion[] INFUSIONS = Infusion.values();
    private static final ResourceLocation[] COLORS = {
            Pyrion.id("block/alchemy/echo"), WATER, Pyrion.id("block/alchemy/drift"),
            Pyrion.id("block/alchemy/rime"), Pyrion.id("block/alchemy/cinder")
    };

    static ResourceLocation color(SampleVial vial) {
        if (vial.essence != null) return ESSENCE_COLORS[vial.essence.ordinal()];
        if (vial == Pyrion.GLOW_VIAL.get()) return GLOW;
        for (var signature : INFUSIONS) if (signature.vial.get() == vial) return COLORS[signature.ordinal()];
        return GLASS;
    }

    private static WorkshopRenderer.Parts parts(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        return new WorkshopRenderer.Parts(pose.last(), buffer, light, overlay);
    }

    private static final ResourceLocation GLASS_TEXTURE = Pyrion.id("textures/block/apothecary/drop.png");
    private static final ResourceLocation PEARL = material("drop"), GILT = material("gold"),
            LIGHT = material("shine"), RED = material("wood"), THREAD = material("sap"),
            OXIDE = material("clay"), POOL = material("pool"), STOKE = material("stoke"),
            OCEAN = material("ocean"), FIRE = material("fire"), SPRING = material("spring");
    private static final ResourceLocation HEART = retortColor("heart"), SHINE = retortColor("shine"),
            GOLD = retortColor("gold"), COPPER = retortColor("copper"), MALACHITE = retortColor("malachite"),
            FITTING = retortColor("fitting"), RIM_METAL = retortColor("rim"), WRAPPED = retortColor("wrapped");

    private static ResourceLocation material(String key) { return Pyrion.id("block/apothecary/" + key); }
    private static ResourceLocation retortColor(String key) { return Pyrion.id("block/retort35/" + key); }

    // Narrow corner bevels, broad flat panes. Depth stops increasing before the front width.
    private static final float[][] BEVEL = {{.84f, -1}, {-.84f, -1}, {-1, -.84f}, {-1, .84f}, {-.84f, 1}, {.84f, 1}, {1, .84f}, {1, -.84f}};
    // Palette and stopper silhouettes follow the approved icons. The large facets use clean planes.
    private static int mix(int a, int b, double t) {
        int c = 0;
        for (int i = 0; i <= 16; i += 8) c|=(int)(((a>>i)&255)*(1-t)+((b>>i)&255)*t)<<i;
        return c;
    }
    // Samples of the approved icon pixels. Front colour, middle shade, base, reflection.
    private record Pigment(int body, int shade, int base, int glint) {}
    private static final Map<String, Pigment> PALETTE = Map.ofEntries(
            Map.entry("cinder_vial", new Pigment(0xfc7848, 0xe46048, 0x843c30, 0xfcb490)),
            Map.entry("drift_vial", new Pigment(0xfcf0a8, 0xe4c090, 0x847860, 0xfcfcc0)),
            Map.entry("echo_vial", new Pigment(0xfcc054, 0xe49c48, 0x84603c, 0xfce49c)),
            Map.entry("essence_bond", new Pigment(0xf09c30, 0xcc8430, 0x785430, 0xfccc84)),
            Map.entry("essence_bubble", new Pigment(0x90e4fc, 0x90b4d8, 0x546c84, 0xccf0f0)),
            Map.entry("essence_conduct", new Pigment(0xf09060, 0xcc7860, 0x784848, 0xfcc0a8)),
            Map.entry("essence_crystal", new Pigment(0xc090fc, 0xa878d8, 0x6c4884, 0xe4ccf0)),
            Map.entry("essence_dew", new Pigment(0x54b4f0, 0x6090c0, 0x3c5478, 0xa8d8f0)),
            Map.entry("essence_dream", new Pigment(0xc084f0, 0xa86ccc, 0x6c4884, 0xe4c0f0)),
            Map.entry("essence_echo", new Pigment(0xfcb448, 0xd89048, 0x84543c, 0xfcd890)),
            Map.entry("essence_ember", new Pigment(0xfc9054, 0xe47854, 0x90483c, 0xfccc9c)),
            Map.entry("essence_feather", new Pigment(0xd8f0fc, 0xc0c0cc, 0x787884, 0xf0fcf0)),
            Map.entry("essence_filter", new Pigment(0x78b49c, 0x789090, 0x486060, 0xc0d8c0)),
            Map.entry("essence_float", new Pigment(0xfce49c, 0xd8b490, 0x846c60, 0xfcf0c0)),
            Map.entry("essence_growth", new Pigment(0x84d848, 0x84a848, 0x546c3c, 0xc0f090)),
            Map.entry("essence_guide", new Pigment(0xfcc054, 0xe49c48, 0x84603c, 0xfce49c)),
            Map.entry("essence_heat", new Pigment(0xfc6c48, 0xe45448, 0x903c30, 0xfcb490)),
            Map.entry("essence_imprint", new Pigment(0xd878c0, 0xc060a8, 0x783c6c, 0xf0c0d8)),
            Map.entry("essence_kindle", new Pigment(0xfc7824, 0xe46030, 0x843c30, 0xfcc084)),
            Map.entry("essence_light", new Pigment(0xfce460, 0xd8b454, 0x846c3c, 0xfcf09c)),
            Map.entry("essence_lure", new Pigment(0xfcd8b4, 0xe4b49c, 0x846c60, 0xfcf0cc)),
            Map.entry("essence_night", new Pigment(0x8484f0, 0x846ccc, 0x544884, 0xccc0f0)),
            Map.entry("essence_preserve", new Pigment(0xa8c0fc, 0x909cd8, 0x606084, 0xd8e4f0)),
            Map.entry("essence_tide", new Pigment(0x60ccf0, 0x60a8c0, 0x486078, 0xb4f0f0)),
            Map.entry("essence_ward", new Pigment(0xf05430, 0xcc4830, 0x783030, 0xfca884)),
            Map.entry("essence_warmth", new Pigment(0xfc9090, 0xd87884, 0x844854, 0xfcccc0)),
            Map.entry("essence_wind", new Pigment(0xb4e490, 0x9cb484, 0x606c54, 0xd8f0b4)),
            Map.entry("glow_vial", new Pigment(0xbedd4e, 0x73923c, 0x40303a, 0xfffeba)),
            Map.entry("rime_vial", new Pigment(0xc0a8fc, 0xb490d8, 0x6c5490, 0xe4d8fc)),
            Map.entry("sealed_vial", new Pigment(0x9c8490, 0x60546c, 0x3c2430, 0xccc0c0)),
            Map.entry("tide_vial", new Pigment(0x6cc0fc, 0x6c9cd8, 0x486084, 0xc0e4f0)));
    private static final class Glass {
        final com.mojang.blaze3d.vertex.VertexConsumer out;
        final PoseStack.Pose m;
        final int light, overlay;
        Glass(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            out = buffers.getBuffer(RenderType.entityCutoutNoCull(GLASS_TEXTURE));
            m = pose.last();
            this.light = light;
            this.overlay = overlay;
        }
        static float depth(double r) {return (float)(r <= .95 ? r : .95+.57*(r-.95)); }
        void vert(int i, float r, float y, int rgb) {
            float[] a = BEVEL[i%8];
            out.addVertex(m.pose(), a[0]*r, y, a[1]*depth(r)).setColor(0xff000000|rgb)
             .setUv(.5f, .5f).setOverlay(overlay).setLight(light).setNormal(m, 0, .66f, -.75f);
        }
        void point(int i, double r, double y, double x, int rgb) {
            float[] a = BEVEL[i], b = BEVEL[(i+1)%8];
            float u = (float)((a[0]*(1-x)+b[0]*x)*r), v = (float)((a[1]*(1-x)+b[1]*x)*depth(r));
            out.addVertex(m.pose(), u, (float)y, v).setColor(0xff000000|rgb).setUv(.5f, .5f).setOverlay(overlay).setLight(light).setNormal(m, 0, .83f, -.56f);
        }
        void band(double lo, double hi, double b, double t, int rgb) {
            paint(lo, hi, b, t, null, rgb);
        }
        // Hand-placed glass glints and wear on opposing faces. No speckle or radial mirroring.
        void paint(double lo, double hi, double b, double t, String row, int... inks) {
            int rgb = inks[0];
            for (int i = 0; i < 8; i++) {
                if (row != null && (i == 0 || i == 4)) {
                    int n = row.length();
                    for (int x = 0; x < n; ) {
                        int x2 = x+1;
                        while (x2<n && row.charAt(x2) == row.charAt(x)) x2++;
                        int c = inks[row.charAt(x)-'0'];
                        double a = (double)x/n, z = (double)x2/n;
                        point(i, b, lo, a, c);
                        point(i, b, lo, z, c);
                        point(i, t, hi, z, c);
                        point(i, t, hi, a, c);
                        x = x2;
                    }
                } else {
                    int c = switch (i) {
                        case 7 -> mix(rgb, 0x847890, .36);
                        case 0 -> rgb;
                        case 1, 5 -> mix(rgb, 0x30243c, .54);
                        case 2, 3 -> mix(rgb, 0x30243c, .40);
                        case 6 -> mix(rgb, 0x695670, .36);
                        default -> mix(rgb, 0x503049, .24);
                    };
                    vert(i, (float)b, (float)lo, c);
                    vert(i+1, (float)b, (float)lo, c);
                    vert(i+1, (float)t, (float)hi, c);
                    vert(i, (float)t, (float)hi, c);
                }
            }
        }
    }

    static void bottle(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        bottle(stack, pose, buffers, light, overlay, false);
    }

    private static void bottle(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay, boolean open) {
        var essence = Alchemy.Essence.of(stack);
        boolean cut = essence != null;
        String key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        int kind = Math.floorMod(key.hashCode(), 3);
        Pigment pig = PALETTE.getOrDefault(key, PALETTE.get("sealed_vial"));
        int c = pig.body(), shade = pig.shade(), deep = pig.base();
        int glaze = mix(c, shade, .42), foam = pig.glint(), bell = 0xd8ccc0, spark = 0xfcfcd8;
        // Keep the approved hue in the centre. Broaden the coloured shadow only on pale liquids.
        boolean pale = key.equals("drift_vial") || key.equals("glow_vial");
        if (!cut && !key.equals("sealed_vial")) {
            shade = mix(shade, deep, pale ? .36 : .17);
            deep = mix(deep, 0x312335, pale ? .36 : .2);
        }
        boolean rim = key.equals("essence_dream") || key.equals("essence_filter") || key.equals("essence_crystal")
                || key.equals("essence_imprint") || key.equals("essence_conduct") || key.equals("essence_ward");
        boolean soft = key.equals("essence_light") || key.equals("essence_lure") || key.equals("essence_feather") || key.equals("essence_float");
        if (rim) glaze = mix(c, foam, .21);
        int gray = 0x6a5a70, clay = 0x56353b, aged = 0x986039, flax = 0xb5834f, honey = 0xe6b56c;
        Glass g = new Glass(pose, buffers, light, overlay);
        if (cut) {
            g.band(0, 0.19, 1.28, 1.44, 0x2d2035);
            g.paint(0.19, 0.39, 1.44, 1.44, "00111022", 0x544854, 0x847890, 0x332538);
            g.paint(0.39, 0.62, 1.44, 1.44, "01111002", 0x544854, rim ? 0xb6a8ae : 0x847890, 0x392c40);
            g.paint(0.62, 1.05, 1.44, 1.44, "11000022", deep, rim ? glaze : shade, 0x45354b);
            g.paint(1.05, 1.42, 1.44, 1.44, "01110022", shade, glaze, deep);
            g.paint(1.42, 1.95, 1.44, 1.44, rim ? "11000022" : "11000223", shade, c, deep, 0x49364e);
            g.paint(1.95, 2.25, 1.44, 1.44, rim ? "11000223" : "10002223", c, foam, shade, deep);
            g.paint(2.25, 2.57, 1.44, 1.44, rim ? "11000223" : soft ? "10002233" : "10000223", c, bell, shade, deep);
            g.paint(2.57, 2.91, 1.44, 1.44, "11000223", c, spark, shade, deep);
            g.paint(2.91, 3.2, 1.44, 1.44, "12220033", c, spark, foam, shade);
            g.paint(3.2, 3.5, 1.44, 1.44, soft ? "10002233" : "11000223", glaze, foam, shade, deep);
            g.paint(3.5, 3.77, 1.44, 1.44, "11000022", 0x9c90a8, 0xd8ccc0, 0x544854);
            g.paint(3.77, 3.99, 1.44, 1.22, "11220003", 0x847890, 0xd8ccc0, 0xa89c9c, 0x544854);
            g.paint(3.99, 4.04, 1.22, 0.73, "12000033", 0x847890, 0xf0e4db, 0xb3a49f, 0x544854);
            g.paint(4.04, 4.48, 0.73, 0.73, "10022", 0x847890, 0xd8ccc0, 0x544854);
            g.band(4.48, 4.63, 0.73, 0.83, 0x77412f);
            g.paint(4.63, 4.86, 0.83, 0.83, "110022", flax, 0xdca661, aged);
            g.band(4.86, 4.96, 0.83, 0.96, 0x5e3930);
            g.paint(4.96, 5.24, 0.96, 0.96, "2110033", aged, honey, 0xd79442, clay);
            g.paint(5.24, 5.38, 0.96, 0.73, "1122003", 0x8a623f, 0xf8bd62, 0xc98444, 0x806445);
            g.paint(5.38, 5.71, 0.73, 0.73, kind == 1 ? "11020" : "01220", clay, 0xba6442, 0x884533);
            g.paint(5.71, 5.82, 0.73, 0.61, "11022", 0xb66c45, 0xd59452, 0x94492c);
            g.band(5.82, 5.82, 0.61, 0, 0x915837);
        } else {
            g.band(0, 0.2, 1.48, 1.65, 0x2d2035);
            g.paint(0.2, 0.37, 1.65, 1.65, "00111022", 0x544854, 0x847890, 0x332538);
            g.paint(0.37, 0.6, 1.65, 1.65, "01111002", 0x544854, 0x847890, 0x352641);
            g.paint(0.6, 0.94, 1.65, 1.65, pale ? "00002222" : "10002222", shade, c, deep);
            g.paint(0.94, 1.24, 1.65, 1.65, pale ? "00022233" : "00002223", c, glaze, shade, deep);
            g.paint(1.24, 1.6, 1.65, 1.65, pale ? "00002233" : "00000223", c, glaze, shade, deep);
            g.paint(1.6, 1.87, 1.65, 1.65, pale ? "10000223" : "10000023", c, foam, shade, deep);
            g.paint(1.87, 2.16, 1.65, 1.65, pale ? "21100033" : "21110003", c, foam, spark, shade);
            g.paint(2.16, 2.41, 1.65, 1.65, "10000022", c, foam, shade);
            g.paint(2.41, 2.61, 1.65, 1.65, "11000022", foam, spark, 0x847890);
            g.paint(2.61, 2.87, 1.65, 1.65, "12220003", 0xa89c9c, 0xfcfcd8, 0xd8ccc0, 0x544854);
            g.paint(2.87, 3.19, 1.65, 1.3, "12200033", 0x847890, 0xd8ccc0, 0xb8adb2, gray);
            g.paint(3.19, 3.25, 1.3, 0.75, "12200033", 0x847890, 0xd8ccc0, 0xb8adb2, gray);
            g.paint(3.25, 3.65, 0.75, 0.75, "100023", 0x847890, 0xd8ccc0, 0x675462, 0x544854);
            g.band(3.65, 3.8, 0.75, 0.8, 0x674939);
            g.paint(3.8, 4.02, 0.8, 0.8, "110002", flax, 0xd8b48c, aged);
            if (open) {
                g.band(4.02, 4.02, .8, .51, 0xe7c89f);
                g.band(4.02, 4.02, .51, 0, 0x3d293b);
                return;
            }
            g.band(4.02, 4.1, 0.8, 0.94, 0x804937);
            g.paint(4.1, 4.32, 0.94, 0.94, "1120003", 0x8a6c59, 0xf0d8a9, 0xe7bf83, gray);
            g.band(4.32, 4.39, 0.94, 0.68, 0xa47c56);
            g.band(4.39, 4.61, 0.68, 0.7, 0x713f33);
            g.paint(4.61, 4.93, 0.7, 0.76, kind == 2 ? "110220" : "100022", 0x843c30, 0xca8244, clay);
            g.paint(4.93, 5.16, 0.76, 0.76, kind == 0 ? "111200" : "110002", 0x8a623f, 0xfcb454, 0x8b4e32);
            g.paint(5.16, 5.24, 0.76, 0.65, "11000", 0x9a6840, 0xc99055);
            g.band(5.24, 5.24, 0.65, 0, 0x765039);
        }
        var p = parts(pose, buffers, light, overlay);
        if (cut) {
            // Braided flax follows the shoulder. Old copper carries a single small jewel.
            for (int j = 0; j < 4; j++) {
              float x = -.46f-.145f*j, y = 4.32f-.24f*j, z = -.71f-.19f*j;
              p.box(j == 2 ? GILT : THREAD, x-.21f, y, z-.10f, x+.05f, y+.29f, z+.18f);
            }
            float y = 2.46f+(kind-1)*.11f;
            p.box(THREAD, -1.095f, y+.22f, -1.298f, -.86f, 3.82f, -1.1f);
            pose.pushPose();
            pose.translate(-.965, y, -1.285);
            pose.mulPose(Axis.ZP.rotationDegrees(41+4*kind));
            var q = parts(pose, buffers, light, overlay);
            q.box(OXIDE, -.39f, -.39f, -.08f, .39f, .39f, .28f);
            q.box(GILT, -.33f, -.32f, -.14f, .32f, .33f, -.08f);
            q.box(color((SampleVial)stack.getItem()), -.19f, -.19f, -.18f, .19f, .19f, -.14f);
            pose.popPose();
        } else {
            p.box(OXIDE, -.77f, 3.56f, -.78f, -.39f, 3.99f, -.35f);
            p.box(RED, -.72f, 3.34f, -.91f, -.50f, 3.69f, -.57f);
        }
    }

    private static final float[] DEPTH = {-4.33f, -3.47f, -2.62f, 2.62f, 3.47f, 4.33f};
    private static final float[] WIDTH = {2.62f, 3.47f, 4.33f, 3.47f, 2.62f};

    private static void broth(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float h, boolean hot) {
        var s = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(hot ? FIRE : SPRING);
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        var m = pose.last();
        for (int i = 0; i < WIDTH.length; i++) for (int j = 0; j < 4; j++) {
            float x = j < 2 ? -WIDTH[i] : WIDTH[i], z = DEPTH[i+((j == 1 || j == 2) ? 1 : 0)];
            out.addVertex(m.pose(), x, h, z).setColor(-1).setUv(s.getU(.5f+x*.114f), s.getV(.5f+z*.114f)).setOverlay(overlay).setLight(light).setNormal(m, 0, 1, 0);
        }
    }

    private static void glint(WorkshopRenderer.Parts p, ResourceLocation t, double x, double y, double z, double radius) {
        float a = (float)x, b = (float)y, c = (float)z, r = (float)radius;
        if (r < .025f) return;
        p.box(t, a-r, b-r, c-r, a+r, b+r, c+r);
    }

    private static void decoct(PoseStack pose, MultiBufferSource buffers, int light, int overlay, ResourceLocation liquid, float h, float f, boolean mounted) {
        broth(pose, buffers, light, overlay, h, mounted && f > 0);
        if (f <= 0 || f >= 1) return;
        var shine = parts(pose, buffers, LightTexture.FULL_BRIGHT, overlay);
        var glow = mounted ? LIGHT : POOL;
        double strength = Math.sin(Math.PI*f), rot = f*Math.PI*2;
        for (int i = 0; i < 2; i++) {
            for (int k = 0; k < 11; k++) {
                double a = rot*1.32+i*Math.PI+.145*k;
                double r = 3.3-.48*Math.sin(f*9+k*.18);
                glint(shine, k == 0 ? PEARL : glow, r*Math.cos(a), h-.024, r*Math.sin(a), (.25-.013*k)*strength);
            }
        }
        for (int i = 0; i < 7; i++) {
            double u = (f*2.4+i*.347)%1, sz = (.16+.18*(i%3))*Math.sin(Math.PI*u)*strength;
            double a = i*4.31+f*2.3;
            double x = (2.3+u)*Math.cos(a)+.3*Math.sin(7*u), z = 2.5*Math.sin(a), y = h+u*(3+(i%3)*1.54);
            glint(shine, glow, x, y, z, sz*.71);
            glint(shine, PEARL, x, y, z, sz*.4);
            if (i%3 == 1) for (int j = -1; j <= 1; j += 2) {
                glint(shine, PEARL, x, y+j*sz, z, sz*.32);
            glint(shine, PEARL, x+j*sz, y, z, sz*.27);
            }
        }
        // Raised enamel in the crescent follows the liquid.
        float r = (float)(.46*Math.sqrt(strength));
        pose.pushPose();
        pose.translate(0, 5.88, -7.64);
        pose.mulPose(Axis.ZP.rotationDegrees(45));
        var q = parts(pose, buffers, LightTexture.FULL_BRIGHT, overlay);
        q.box(glow, -r, -r, -.08f, r, r, .04f);
        q.box(PEARL, -r*.55f, -r*.55f, -.11f, r*.55f, r*.55f, -.07f);
        pose.popPose();
        if (f > .70f) {
            double t = (f-.70)/.30;
            double x0 = mounted ? -SOCKET : -2.4, y0 = mounted ? RIM+2.85 : h+.55;
            for (int i = 0; i < 9; i++) {
                double u = t-i*.024;
                if (u < 0) break;
                double x = x0+(SOCKET-x0)*u, y = y0+(RIM+3.38-y0)*u+7*u*(1-u), z = -1.6*Math.sin(u*Math.PI);
                glint(shine, i == 0 ? PEARL : i < 4 ? glow : liquid, x, y, z, (.225-i*.019)*Math.min(1, (1-t)*8));
            }
        }
    }

    @Override public AABB getRenderBoundingBox(Apothecary.Contents contents) {
        var box = new AABB(contents.getBlockPos());
        if (!contents.mechanical()) return box;
        var front = contents.getBlockState().getValue(WorkshopFrame.FACING);
        var frame = Pyrion.MECHANICAL_POT.get();
        var root = contents.getBlockPos();
        return box.minmax(new AABB(frame.location(root, front, frame.count() - frame.width)))
                .minmax(new AABB(frame.location(root, front, frame.count() - 1)));
    }

    @Override public void render(Apothecary.Contents contents, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        var state = contents.getBlockState();
        float yaw = 180 - state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(.0625f, .0625f, .0625f);
        if (state.is(Pyrion.VIAL_RACK.get())) {
            for (int slot = 0; slot < 6; slot++) {
                var stack = contents.items.get(slot);
                if (stack.isEmpty()) continue;
                pose.pushPose();
                pose.translate((slot % 3 - 1) * 4.45, slot < 3 ? 1.15 : 8.5, 0);
                pose.mulPose(Axis.YP.rotationDegrees((slot % 3 - 1) * 5));
                bottle(stack, pose, buffers, light, overlay);
                pose.popPose();
            }
        } else if (contents.mechanical()) {
            retort(contents, pose, buffers, light, overlay, contents.animationPhase(partial), contents.working());
        } else {
            kettle(contents, partial, pose, buffers, light, overlay, yaw);
        }
        pose.popPose();
    }

    static void retort(Apothecary.Contents pot, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float phase = pot.hasLevel() ? pot.animationPhase(0) : 0;
        retort(pot, pose, buffers, light, overlay, phase, pot.working());
    }

    // Recipe scenes supply their own phase without modifying the machine's work clock.
    static void retort(Apothecary.Contents pot, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                       float phase, boolean running) {
        float f = Mth.clamp(phase, 0, 1);
        pose.pushPose();
        pose.translate(-24, 0, -8);
        var note = pot.items.get(Apothecary.NOTE);
        if (!note.isEmpty()) renderItem(pot, note, pose, buffers, light, overlay, 39, 16, 7, 8);
        var base = pot.items.get(Apothecary.BASE);
        if (!base.isEmpty()) renderItem(pot, base, pose, buffers, light, overlay, 32, 19, 8, 5);
        var mounted = pot.items.get(Apothecary.TOOL);
        boolean hot = !mounted.isEmpty();
        boolean brewing = running && pot.water > 0 && f > 0 && f < 1;
        float spin = (float)(f-Math.sin(2*Math.PI*f)*.32/(2*Math.PI));
        double pulse = Math.sin(Math.PI*f);
        var glow = hot ? LIGHT : POOL;
        var dye = hot ? STOKE : OCEAN;
        // The brass rim stays still, with one light-tipped spoke marking the turn.
        pose.pushPose();
        pose.translate(8, 15.97, 4.21);
        pose.mulPose(Axis.ZP.rotationDegrees(-spin*720));
        var wheel = parts(pose, buffers, light, overlay);
        for (int k = 0; k < 4; k++) {
            wheel.box(HEART, -.47f, .55f, -.29f, .47f, 3.44f, .29f);
            wheel.box(k == 1 ? SHINE : GOLD, -.37f, 2.32f, -.41f, .37f, 3.07f, .31f);
            pose.mulPose(Axis.ZP.rotationDegrees(90));
        }
        pose.mulPose(Axis.ZP.rotationDegrees(45));
        wheel.box(COPPER, -1.08f, -1.08f, -.72f, 1.08f, 1.08f, .41f);
        wheel.box(GOLD, -.8f, -.8f, -.82f, .8f, .8f, -.7f);
        wheel.box(MALACHITE, -.51f, -.51f, -.96f, .51f, .51f, -.8f);
        pose.popPose();
        if (hot) renderItem(pot, mounted, pose, buffers, light, overlay, 40, 23.42, 21, 6.4f);
        var bottle = pot.items.get(Apothecary.RECEIVER);
        if (bottle.is(Pyrion.VIAL.get())) {
            pose.pushPose();
            pose.translate(40, 6.96, 8);
            bottle(bottle, pose, buffers, light, overlay, true);
            pose.popPose();
        } else displayReceiver(pot, bottle, pose, buffers, light, overlay, 40, 6.96, 8, 1f);
        // Warm intake glow and a single point in the raised leaf setting.
        if (brewing) {
            float r = (float)(.58*Math.sqrt(pulse));
            pose.pushPose();
            pose.translate(24, 10.84, 2.62);
            pose.mulPose(Axis.ZP.rotationDegrees(45));
            var jewel = parts(pose, buffers, LightTexture.FULL_BRIGHT, overlay);
            jewel.box(glow, -r, -r, -.09f, r, r, .06f);
            jewel.box(PEARL, -r*.49f, -r*.49f, -.13f, r*.49f, r*.49f, -.08f);
            pose.popPose();
            var lit = parts(pose, buffers, LightTexture.FULL_BRIGHT, overlay);
            for (int k = 0; k < 3; k++) {
                double step = (f*1.6+.3333*k)%1;
                glint(lit, k == 0 ? LIGHT : STOKE, 24+6*(step-.5), 5.42, 7.47, .22*pulse);
            }
        }
        pose.pushPose();
        pose.translate(24, 0, 15);
        float h = 14.775f+2.88f*pot.water/Apothecary.CAPACITY+.16f*(float)pulse*Mth.sin(f*21);
        if (pot.water > 0) {
            pose.pushPose();
            pose.scale(1.56f, 1, 1.56f);
            int liquidLight = running ? LightTexture.pack(12, LightTexture.sky(light)) : light;
            surface(pose, buffers, liquidLight, overlay, hot && f > .15 && f < 1 ? FIRE : SPRING, h);
            pose.popPose();
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(spin*720));
        var rotor = parts(pose, buffers, light, overlay);
        rotor.box(FITTING, -.58f, 11.8f, -.58f, .58f, 21.9f, .58f);
        rotor.box(GOLD, -.91f, 19.46f, -.91f, .91f, 20.24f, .91f);
        rotor.box(RIM_METAL, -5.56f, 12.15f, -.46f, 5.56f, 13.6f, .46f);
        for (int k = 0; k < 2; k++) {
            rotor.box(WRAPPED, 4.46f, 13.31f, -.52f, 5.63f, 18.18f, .52f);
            rotor.box(GOLD, 4.29f, 18.18f, -.57f, 5.76f, 18.73f, .57f);
            pose.mulPose(Axis.YP.rotationDegrees(180));
        }
        pose.popPose();
        if (brewing) {
            var gleam = parts(pose, buffers, LightTexture.FULL_BRIGHT, overlay);
            for (int k = 0; k < 2; k++) for (int i = 0; i < 14; i++) {
                double angle = Math.PI*k-spin*Math.PI*4+i*.108;
                double rad = 5.38+.106*i;
                glint(gleam, i < 2 ? PEARL : glow, rad*Math.cos(angle), h-.04, rad*Math.sin(angle), (.412-i*.019)*pulse);
            }
            for (int i = 0; i < 9; i++) {
                double u = (f*2.61+i*.293)%1, a = i*4.1+f*2.7;
                double x = (5.2+u)*Math.cos(a), z = (5.2+u)*Math.sin(a), y = h+u*(3.8+1.27*(i%3));
                double r = (.25+.153*(i%3))*Math.sin(Math.PI*u)*pulse;
                glint(gleam, glow, x, y, z, r);
                if (i%4 == 0) for (int j = -1; j <= 1; j += 2) {
                    glint(gleam, PEARL, x+j*r*1.15, y, z, r*.46);
                    glint(gleam, PEARL, x, y+j*r*1.4, z, r*.5);
                }
            }
        }
        var sample = pot.items.get(Apothecary.SOURCE);
        if (pot.water > 0 && !pot.ready() && !sample.isEmpty() && f > 0 && f <= .5f) {
            float yaw = 180 - pot.getBlockState().getValue(WorkshopFrame.FACING).toYRot();
            pose.pushPose();
            pose.scale(1.58f, 1.5f, 1.58f);
            var fx = new FxCanvas(pose, buffers, PyrionEffects.WORKSHOP, yaw,
                    PyrionEffects.distance(pot.getBlockPos().getCenter()));
            hints(fx, sample, f * 2, h / 1.5f);
            pose.popPose();
        }
        for (int slot = Apothecary.SOURCE; slot <= Apothecary.CRYSTAL && f < .78f; slot++) {
            var input = pot.items.get(slot);
            if (input.isEmpty()) continue;
            int side = slot == Apothecary.SOURCE ? 1 : -1;
            double release = Mth.smoothstep(Math.min(1, f / .19));
            double angle = (f - .19) * 6.4 + .39;
            float fade = (float) Mth.smoothstep(Math.clamp((f - .52) / .26, 0, 1));
            pose.pushPose();
            pose.translate(Mth.lerp(release, -5.8, -side * 3.08 * Math.cos(angle)),
                    Mth.lerp(release * release, 20.5, h + 1.9 - fade * 1.78 + .22 * Math.sin(f * 29)),
                    Mth.lerp(release, -side * 2.85, -side * 3.08 * Math.sin(angle)));
            pose.mulPose(Axis.YP.rotationDegrees(6 + Mth.sin(f * 11) * 24));
            pose.mulPose(Axis.ZP.rotationDegrees(-14 + f * 64));
            renderItem(pot, input, pose, buffers, light, overlay, 0, 0, 0, (3.05f + 1.41f * (float) release) * (1 - fade));
            pose.popPose();
        }
        pose.popPose();
        if (brewing && !bottle.isEmpty() && f > .64f) {
            var lit = parts(pose, buffers, LightTexture.FULL_BRIGHT, overlay);
            // Condensate beads leave the nozzle and accelerate to the open neck.
            for (int i = 0; i < 3; i++) {
                double u = (f-.64-i*.089)/.174;
                if (u < 0 || u > 1) continue;
                double y = 14.26-3.23*u*u;
                double r = .215+.17*Math.sin(u*Math.PI);
                glint(lit, dye, 40, y, 8, r);
                glint(lit, glow, 40, y+.07, 8-r*.63, r*.68);
                glint(lit, PEARL, 40, y+.13, 8-r, r*.36);
                glint(lit, glow, 40, y+r, 8, .126);
            }
        }
        pose.popPose();
    }

    static void kettle(Apothecary.Contents pot, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay, float yaw) {
        float time = pot.progress / (float) Apothecary.BREW_TIME;
        if (pot.due > 0 && pot.hasLevel()) {
            time += Mth.clamp(Apothecary.STEEP_TIME - (pot.due - pot.getLevel().getGameTime() - partial),
                    0, Apothecary.STEEP_TIME) / Apothecary.BREW_TIME;
        }
        kettle(pot, partial, pose, buffers, light, overlay, yaw, time, pot.due != 0);
    }

    static void kettle(Apothecary.Contents pot, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay, float yaw, float phase, boolean running) {
        float time = Mth.clamp(phase, 0, 1);
        var sample = pot.items.get(Apothecary.SOURCE);
        var mounted = pot.items.get(Apothecary.TOOL);
        var receiver = pot.items.get(Apothecary.RECEIVER);
        displayReceiver(pot, receiver, pose, buffers, light, overlay, SOCKET, RIM, 0, .69f);
        if (!mounted.isEmpty()) {
            renderItem(pot, mounted, pose, buffers, light, overlay, -SOCKET, RIM + 1.8, 0, 4.12f);
        }
        float surface = 9.85f + 1.92f * pot.water / Apothecary.CAPACITY;
        float swell = Mth.sin(Mth.clamp(time, 0, 1) * Mth.PI);
        surface += .13f * swell * Mth.sin(time * 8 * Mth.PI);
        if (pot.water > 0) {
            int liquidLight = running ? LightTexture.pack(12, LightTexture.sky(light)) : light;
            var signature = time == 0 ? null : liquidSignature(pot, sample);
            var liquid = signature == null ? WATER : color(signature);
            decoct(pose, buffers, liquidLight, overlay, liquid, surface, time, !mounted.isEmpty());
            if (!pot.ready() && !sample.isEmpty() && time > 0) {
                var fx = new FxCanvas(pose, buffers, PyrionEffects.WORKSHOP, yaw,
                        PyrionEffects.distance(pot.getBlockPos().getCenter()));
                float clock = pot.hasLevel() ? (pot.getLevel().getGameTime() % 24000 + partial) / 40f : time * 2;
                if (time <= .5f) hints(fx, sample, clock, surface);
                if (running && time > .5f) {
                    int tint = signature == null ? 0xe7ca88 : signature.tint;
                    pour(fx, time, tint, !mounted.isEmpty(), surface);
                }
            }
        }
        float dissolve = (float) Mth.smoothstep(Mth.clamp((time - .55f) / .32f, 0, 1));
        if (dissolve >= 1) return;
        for (int i = Apothecary.SOURCE; i <= Apothecary.CRYSTAL; i++) {
            var stack = pot.items.get(i);
            if (stack.isEmpty()) continue;
            pose.pushPose();
            float bob = .26f * swell * Mth.sin(time * 12 + i);
            float height = pot.water == 0 ? 5.65f : surface + .95f + bob;
            double theta = time*4.95+.28, rad = (i == 1 ? -1 : 1)*(1.78-.86*dissolve);
            pose.translate(rad*Math.cos(theta), height+.31*swell-.7*dissolve, rad*Math.sin(theta));
            pose.mulPose(Axis.YP.rotationDegrees(time * 360 + 20));
            pose.mulPose(Axis.ZP.rotationDegrees(bob * 34));
            renderItem(pot, stack, pose, buffers, light, overlay, 0, 0, 0, 2.65f * (1 - dissolve));
            pose.popPose();
        }
    }

    private static SampleVial liquidSignature(Apothecary.Contents pot, ItemStack sample) {
        if (!pot.ready() && sample.getItem() instanceof SampleVial input) return input;
        var extracted = Alchemy.recipes().extract(sample, pot.tool());
        if (extracted != null) return extracted.vial.get();
        var result = pot.ready() ? pot.items.getFirst().getItem() : pot.product();
        return result instanceof SampleVial vial ? vial : SampleVial.from(sample);
    }

    private static void displayReceiver(Apothecary.Contents pot, ItemStack receiver, PoseStack pose,
                                        MultiBufferSource buffers, int light, int overlay,
                                        double x, double y, double z, float scale) {
        if (receiver.isEmpty()) return;
        if (receiver.is(Pyrion.VIAL.get()) || receiver.getItem() instanceof SampleVial) {
            pose.pushPose();
            pose.translate(x, y, z);
            pose.scale(scale, scale, scale);
            bottle(receiver, pose, buffers, light, overlay);
            pose.popPose();
        } else {
            renderItem(pot, receiver, pose, buffers, light, overlay, x, y + 2.6 * scale, z, 5.3f * scale);
        }
    }

    static void surface(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                ResourceLocation liquid, float height) {
        var atlas = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
        var sprite = atlas.apply(liquid);
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        var transform = pose.last();
        for (var corner : LIQUID_SURFACE) {
            float x = corner[0], z = corner[1];
            out.addVertex(transform.pose(), x * 5.78f, height, z * 5.78f)
                    .setColor(-1).setUv(sprite.getU(.5f + .49f * x), sprite.getV(.5f + .49f * z))
                    .setOverlay(overlay).setLight(light).setNormal(transform, 0, 1, 0);
        }
    }

    static void stir(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float time) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(time * 1080));
        var stirrer = parts(pose, buffers, light, overlay);
        stirrer.box(BRASS, -.35f, 7.25f, -.35f, .35f, 14.77f, .35f);
        stirrer.box(IRON, -.58f, 12.62f, -.58f, .58f, 13.41f, .58f);
        stirrer.box(CORK, -3.12f, 8.25f, -.34f, 3.12f, 9.18f, .34f);
        for (int side = -1; side <= 1; side += 2) {
            float tip = side * 2.72f;
            stirrer.box(BRASS, tip - .38f, 9.18f, -.36f, tip + .38f, 11.94f, .36f);
        }
        pose.popPose();
    }

    static void drive(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float time) {
        pose.pushPose();
        pose.translate(8, 19.7, 16);
        pose.mulPose(Axis.ZP.rotationDegrees(-time * 720));
        var wheel = parts(pose, buffers, light, overlay);
        wheel.box(IRON, -1.21f, -1.21f, -1.1f, 1.21f, 1.21f, 1.3f);
        wheel.box(BRASS, -.79f, -.79f, -1.42f, .79f, .79f, -1.1f);
        for (int spoke = 0; spoke < 3; spoke++) {
            wheel.box(CORK, -.52f, .82f, -.5f, .52f, 3.69f, .5f);
            pose.mulPose(Axis.ZP.rotationDegrees(120));
        }
        pose.popPose();
    }

    private static void renderItem(Apothecary.Contents pot, ItemStack stack, PoseStack pose, MultiBufferSource buffers,
                                   int light, int overlay, double x, double y, double z, float size) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light, overlay,
                pose, buffers, pot.getLevel(), 0);
        pose.popPose();
    }

    private static void hints(FxCanvas fx, ItemStack sample, float clock, float surface) {
        var recipes = Alchemy.recipes();
        var reflection = recipes.extract(sample, Alchemy.Tool.PRISM);
        if (reflection != null) {
            double x = 1.8 * Math.sin(clock * 2);
            fx.light(PyrionEffects.GLOW, x, surface + .25, 2.4, 3, reflection.tint, .72f);
            fx.ribbon(PyrionEffects.INK, u -> new Vec3(x + 3 * u - 1.5, surface + .25, 2.4), 0, 1, .16f, reflection.tint, .78f);
        }
        var root = recipes.extract(sample, Alchemy.Tool.ROOT);
        if (root != null) {
            for (int side = -1; side <= 1; side += 2) {
                int direction = side;
                fx.ribbon(PyrionEffects.INK, u -> new Vec3(direction * (3.5 - 2 * u),
                        surface + .56 + .48 * Math.sin(4 * u + clock), 1.8 - 4 * u), 0, 1, .23f, root.tint, .8f);
            }
        }
        var steam = recipes.extract(sample, Alchemy.Tool.STILL);
        if (steam != null) {
            fx.ribbon(PyrionEffects.INK, u -> new Vec3(2.1 + .65 * Math.cos(clock + 7 * u),
                    surface + .14 + 3.8 * u, 1.3 + .65 * Math.sin(clock + 7 * u)), 0, 1, .25f, steam.tint, .62f);
        }
    }

    private static void pour(FxCanvas fx, float time, int tint, boolean mounted, float surface) {
        fx.light(PyrionEffects.GLOW, 0, surface + .45, 0, 7, tint, .52f);
        double angle = 6 * Math.PI * time;
        float pour = Mth.clamp((time - .70f) / .3f, 0, 1);
        if (pour < 1) fx.ribbon(PyrionEffects.INK, u -> new Vec3(3.3 * Math.cos(angle + 5 * u),
                surface + .2 + u * 2, 3.3 * Math.sin(angle + 5 * u)), 0, 1, .42f, tint, .9f * (1 - pour));
        if (pour > 0 && pour < 1) {
            double start = mounted ? -SOCKET : -2.4;
            double height = mounted ? RIM + 2.85 : surface + .55;
            fx.ribbon(PyrionEffects.INK, u -> new Vec3(Mth.lerp(u, start, SOCKET),
                    Mth.lerp(u, height, RIM + 3.38) + 7 * u * (1 - u), -1.6 * Math.sin(u * Math.PI)),
                    Math.max(0, pour * 2 - 1), Math.min(1, pour * 2), .42f, tint, .88f);
        }
    }
}
