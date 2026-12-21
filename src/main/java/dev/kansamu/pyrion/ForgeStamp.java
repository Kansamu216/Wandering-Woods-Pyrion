package dev.kansamu.pyrion;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kansamu.boss.AttackWindow;
import dev.kansamu.fx.FxImpact;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Forge die for shader packs. Iris owns the shader. Only the four jaws translate during windup. */
final class ForgeStamp {
    private static final ResourceLocation ATLAS = Pyrion.id("dynamic/forge_die");
    private static final RenderType LAYER = RenderType.entityTranslucentEmissive(ATLAS, false);
    private static final int SIZE = 96;
    private static boolean ready;

    private ForgeStamp() {}

    // Similar density to the field shader's 12 pixels per block at the 3.75 block landing radius.
    static void reload() {
        ready = false;
        var pixels = new NativeImage(SIZE * 2, SIZE * 2, true);
        for (int v = 0; v < SIZE; v++) for (int u = 0; u < SIZE; u++) {
            double x = Math.abs(u - 47.5), z = Math.abs(v - 47.5);
            double edge = SIZE * .5 - Math.hypot(x, z);
            if (edge >= 0) {
                double a = Math.atan2(x, z);
                boolean tooth = edge < 4 && Math.cos(24*a) > 0;
                boolean rivet = Math.abs(Math.min(x,z)-6) + Math.abs(Math.max(x,z)-38) < 2;
                int warning = edge < 1.5 || rivet ? 0xffffd789 : tooth ? 0xffff8c30 : 0x45b63a11;
                int impact = edge < 2 ? 0xfffff8c7 : tooth || rivet ? 0xffffb734 : 0x55f3701d;
                put(pixels, u, v, warning);
                put(pixels, u + SIZE, v, impact);
                if (edge < 1.5) put(pixels, u + SIZE, v + SIZE, 0xffffffff);
            }
            // A bevel, two prongs and a central tooth. Transparent padding surrounds every jaw.
            double y = v - 47.5;
            if ((x < 12 && Math.abs(y) < 1) || (x < 3 && y > -4 && y < 0))
                put(pixels, u, v + SIZE, 0xffffdfa1);
            else if ((x < 12 && x > 10 && y > 0 && y < 6) || (x < 10 && y >= 1 && y < 3))
                put(pixels, u, v + SIZE, 0xffff781e);
        }
        var texture = new DynamicTexture(pixels);
        texture.setFilter(false, false);
        Minecraft.getInstance().getTextureManager().register(ATLAS, texture);
        ready = true;
    }

    private static void put(NativeImage image, int x, int y, int argb) {
        image.setPixelRGBA(x, y, (argb & 0xff00ff00) | (argb & 255) << 16 | (argb >> 16 & 255));
    }

    static boolean available() {
        return ready && RenderPolicy.current().shaderPack();
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, AttackWindow window, float age, float radius) {
        if (age < window.warning() || age >= window.end()) return;
        var fx = FxImpact.sample(window.charge(age), window.offset(age), window.span());
        var out = buffers.getBuffer(LAYER);
        boolean warning = window.warningAt(age);
        quad(pose, out, radius, .052f, warning ? 0 : 1, warning ? .48f+.38f*fx.warning() : fx.edge());
        if (warning) {
            float front = radius*(1-fx.warning());
            if (front > .14f) quad(pose, out, front, .058f, 3, .48f);
        }
        float travel = warning ? 1-fx.warning() : 0;
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i*90));
            pose.translate(0, 0, radius*(.40f+.44f*travel));
            quad(pose, out, radius, .065f, 2, warning ? .86f : 1);
            pose.popPose();
        }
        if (fx.flash() > 0) quad(pose, out, radius, .072f, 3, fx.flash());
    }

    private static void quad(PoseStack pose, VertexConsumer out, float r, float y, int tile, float opacity) {
        // Crop the jaws to avoid shading four transparent discs outside the impact area.
        float x = tile == 2 ? r/4 : r, z = tile == 2 ? r/8 : r;
        float u = (tile & 1)*.5f+.25f, v = (tile >> 1)*.5f+.25f;
        float du = tile == 2 ? .0625f : .25f, dv = tile == 2 ? .03125f : .25f;
        int color = Math.round(255*opacity) << 24 | 0xffffff;
        point(pose.last(), out, -x, y, -z, u-du, v-dv, color);
        point(pose.last(), out, -x, y,  z, u-du, v+dv, color);
        point(pose.last(), out,  x, y,  z, u+du, v+dv, color);
        point(pose.last(), out,  x, y, -z, u+du, v-dv, color);
    }

    private static void point(PoseStack.Pose p, VertexConsumer out, float x, float y, float z, float u, float v, int color) {
        out.addVertex(p.pose(), x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(p,0,1,0);
    }
}
