package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import dev.kansamu.fx.minecraft.FxCanvas;
import dev.kansamu.pyrion.LossaGuardian.Move;
import dev.kansamu.pyrion.WorkshopRenderer.Parts;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Dress the existing sea wall in the attack's frame. Only the footing travels with the sentinel. */
final class LossaSluiceRenderer {
    private static final ResourceLocation ASHLAR = Pyrion.id("block/shell_bricks");
    private static final ResourceLocation SHELL = Pyrion.id("block/shellstone");
    private static final ResourceLocation REEF = Pyrion.id("block/tide_stone");
    private static final ResourceLocation TILE = Pyrion.id("block/lossa_tile");
    private static final ResourceLocation LAMP = Pyrion.id("block/pearl_lamp");
    private static final ResourceLocation BUBBLE = Pyrion.id("block/fx/ripple");
    private static final float PIXEL = 1f / 16;
    private static final int FRACTURE = LossaTide.FRACTURE;

    static void render(LossaGuardian boss, LossaTide tide, float partial, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        Move move = boss.move();
        float age = boss.elapsed(partial);
        boolean casting = move == Move.TIDECALL;
        boolean splitting = move == Move.RUPTURE;
        boolean closing = move == Move.BROKEN || move == Move.FLOOD;
        if (!casting && !splitting && !closing && !boss.breached()) return;
        Vec3 flow = tide.flow();
        float yaw = (float) Math.atan2(flow.x, flow.z);
        float pitch = (float) -Math.atan2(flow.y, flow.horizontalDistance());
        int stoneLight = LightTexture.pack(Math.max(9, LightTexture.block(light)), LightTexture.sky(light));
        var vertices = buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        if (casting || closing && age < 24) {
            float body = 180 - Mth.rotLerp(partial, boss.yRotO, boss.getYRot());
            footing(pose, vertices, stoneLight, body, age, casting);
        }

        // The vault stays open after the transition, including between surges.
        boolean vault = boss.breached();
        float reveal = 1;
        if (splitting || casting && !vault) reveal = Curve.ease(age, 0, 18);
        if (closing && !vault) reveal = 1 - Curve.ease(age, 10, 23);
        if (reveal <= 0) return;
        float opening = casting ? Curve.ease(age, 20, LossaTide.BRACE + 12) : 0;
        if (closing) opening = 1 - Curve.ease(age, 0, 14);
        if (splitting) opening = Curve.hold(age, FRACTURE - 4, FRACTURE + 15, 67, Move.RUPTURE.ticks);

        Vec3 gate = tide.gate();
        Vec3 offset = gate.subtract(boss.getPosition(partial));
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(yaw));
        pose.mulPose(Axis.XP.rotation(pitch));
        // Positive local Z always points downstream. The arch slides out of its recess.
        pose.translate(0, 0, -5 * (1 - reveal));
        pose.scale(PIXEL * reveal, PIXEL * reveal, PIXEL);
        frame(pose, vertices, stoneLight, vault, opening);
        if (splitting) collapse(pose, vertices, stoneLight, age, pitch);
        else if (!vault) portcullis(pose, vertices, stoneLight, opening);
        pose.popPose();
        if (opening > .01f) {
            var fx = new FxCanvas(pose, buffers, PyrionEffects.COMBAT, 0, PyrionEffects.distance(gate));
            lightWell(fx, flow, opening, boss.tickCount + partial, splitting);
        }
        pose.popPose();
    }

    /** Stepped stone voussoirs around a five-block throat, with chipped returns on the uphill side. */
    private static void frame(PoseStack pose, VertexConsumer out, int light, boolean vault, float opening) {
        for (int side = 0; side < 4; side++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotation(side * Mth.HALF_PI));
            var stone = new Parts(pose.last(), out, light, OverlayTexture.NO_OVERLAY);
            boolean worn = vault && (side == 0 || side == 3);
            for (int i = -2; i <= 3; i++) {
                int x = i * 16;
                stone.box(REEF, x - 8, 40, -27, x + 8, 56, -7);
                if (worn && i == 3) continue;
                int lip = worn && i == 1 ? -2 : 6;
                stone.box(i == 0 ? TILE : ASHLAR, x - 8, 40, -7, x + 8, 56, lip);
            }
            stone.box(SHELL, -24, 56, -14, worn ? 7 : 24, 62, 3);
            stone.box(ASHLAR, 24, 32, -9, 40, 40, 5);
            stone.box(ASHLAR, 32, 24, -9, 40, 32, 4);
            stone.box(REEF, -9, 38, 6, 9, 58, 9);
            stone.warm(9 + 6 * opening).box(LAMP, -6, 42, 9, 6, 54, 11);
            if (vault) {
                // The foot of the vault slopes back to the broken southeast arch.
                int tiers = side == 2 ? 8 : worn ? 2 : 4;
                for (int tier = 0; tier < tiers; tier++) {
                    int y = 62 + 13 * tier;
                    int z = -5 - 12 * tier;
                    stone.box(tier == 1 ? TILE : ASHLAR, -8, y, z - 16, 7, y + 13, z);
                }
            }
            pose.popPose();
        }
    }

    private static void portcullis(PoseStack pose, VertexConsumer out, int light, float opening) {
        // The five staggered leaves slide into the lintel. Clip their hidden ends inside the arch.
        var stone = new Parts(pose.last(), out, light, OverlayTexture.NO_OVERLAY);
        for (int i = -2; i <= 2; i++) {
            int x = i * 16;
            float rise = Curve.ease(opening, .03f * Math.abs(i), 1);
            float bottom = -40 + rise * 82;
            if (bottom >= 40) continue;
            stone.box(REEF, x - 8, bottom, -18, x + 8, 40, -11);
            stone.box(SHELL, x - 2, bottom, -11, x + 2, 40, -8);
            stone.box(TILE, x - 8, bottom, -8, x + 8, Math.min(bottom + 16, 40), -6);
        }
    }

    private static void collapse(PoseStack pose, VertexConsumer out, int light, float age, float pitch) {
        // The centre plug lets go on the shield crack. Adjacent courses shear loose afterwards.
        for (int row = -2; row <= 2; row++) {
            for (int column = -2; column <= 2; column++) {
                int distance = Math.abs(row) + Math.abs(column);
                if (distance == 4) continue;
                int seed = (row + 2) * 5 + column + 2;
                float delay = distance * 2 + seed % 3;
                float time = Math.max(0, age - FRACTURE - delay);
                float size = 1 - Curve.ease(time, 18, 36);
                if (size <= 0) continue;
                float fall = .19f * time * time;
                float outward = 3.4f * time / (1 + time * .026f);
                float shake = Curve.hold(age, 20, 37, 40, 47) * Mth.sin(age * 1.6f + seed);
                pose.pushPose();
                pose.translate(column * (16 + time * .5f), row * 16 - fall * Mth.cos(pitch),
                        -6 + shake + fall * Mth.sin(pitch) + outward);
                pose.mulPose(Axis.XP.rotation(time * (.04f + seed % 4 * .018f)));
                pose.mulPose(Axis.ZP.rotation(time * Mth.cos(seed) * .09f));
                pose.scale(size, size, size);
                var piece = new Parts(pose.last(), out, light, OverlayTexture.NO_OVERLAY);
                piece.box(distance == 1 ? TILE : ASHLAR, -8, -8, -8, 8, 8, 8);
                if (distance == 0) piece.warm(15).box(LAMP, -6, -6, 8, 6, 6, 10);
                pose.popPose();
            }
        }
    }

    private static void lightWell(FxCanvas fx, Vec3 flow, float opening, float clock, boolean splitting) {
        Vec3 right = new Vec3(flow.z, 0, -flow.x).normalize();
        Vec3 up = flow.cross(right);
        fx.light(PyrionEffects.GLOW, 0, 0, 0, 8, 0x91e6ff, opening * .56f);
        if (flow.y < -.1) {
            for (int side = -1; side <= 1; side += 2) {
                Vec3 start = right.scale(side * 1.3).add(up.scale(side * .65));
                Vec3 ray = flow.scale((side < 0 ? 9 : 13) * opening);
                fx.ribbon(PyrionEffects.INK, t -> start.add(ray.scale(1 - t)), 0, 1, side < 0 ? 1.8f : 3,
                        0xc9f6ff, opening * .21f);
            }
        }
        int count = splitting ? 30 : 15;
        for (int i = 0; i < count; i += fx.stride()) {
            float t = (clock * .038f + i * .618f) % 1;
            float angle = i * 2.4f + t * .48f;
            double radius = 1.9 + .53 * Mth.sin(i * 4f);
            Vec3 at = right.scale(radius * Mth.sin(angle)).add(up.scale(radius * Mth.cos(angle)))
                    .add(flow.scale(8 * t * opening)).add(0, 1.8 * t * t, 0);
            fx.light(BUBBLE, at.x, at.y, at.z, .19f + .13f * (i % 3), 0xcafaff,
                    .85f * opening * Mth.sin(t * Mth.PI));
        }
    }

    /** The planted trident pins the broken paving together until pressure is released. */
    private static void footing(PoseStack pose, VertexConsumer out, int light, float yaw, float age, boolean casting) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(PIXEL, PIXEL, PIXEL);
        for (int i = 0; i < 9; i++) {
            int x = i % 3 - 1;
            int z = i / 3 - 1;
            boolean corner = x * z != 0;
            float delay = (i * 5) % 7;
            // The hand puts the tip down at t=21, at (19, -11) in this unmirrored frame.
            boolean socket = x == 1 && z == -1;
            float together = casting ? Curve.ease(age, 1 + delay, 15 + delay)
                    : 1 - Curve.ease(age, 5 + delay, 17 + delay);
            if (together <= 0) continue;
            float gap = 1 - together;
            float width = corner ? 4 : 6;
            float spread = 12 + 9 * gap;
            pose.pushPose();
            float top = socket ? 1.2f : corner ? -2.4f : -.8f;
            pose.translate(x * spread, top - gap * (40 + 4 * i), z * spread);
            pose.mulPose(Axis.ZP.rotation((x * .62f - z * .34f) * gap));
            pose.scale(together, together, together);
            var stone = new Parts(pose.last(), out, light, OverlayTexture.NO_OVERLAY);
            if (socket) {
                stone.box(ASHLAR, -5, -8, -6, 12, -1, 5);
                stone.box(TILE, 2, -1, -4, 12, 0, 5);
            } else {
                stone.box(i == 4 ? TILE : ASHLAR, -width, -5, -width, width, 0, width);
                if (!corner) stone.box(REEF, -5, -8 - i % 3, -5, 5, -5, 5);
            }
            pose.popPose();
        }
        pose.popPose();
    }
}
