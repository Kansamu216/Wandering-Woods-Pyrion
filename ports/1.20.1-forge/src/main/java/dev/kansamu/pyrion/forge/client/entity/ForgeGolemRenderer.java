package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.entity.ForgeGolemEntity;
import dev.kansamu.pyrion.forge.combat.BossCombatController.Move;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

import static dev.kansamu.pyrion.forge.client.entity.MainlineSkins.finish;

/** Mainline ForgeRig geometry, in sixteenths of a block, facing positive Z. */
final class ForgeGolemRenderer extends EntityRenderer<ForgeGolemEntity> {
    ForgeGolemRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 1.5f;
    }

    @Override public ResourceLocation getTextureLocation(ForgeGolemEntity mob) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override public void render(ForgeGolemEntity mob, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        if (mob.isInvisible()) return;
        var parts = new Parts(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)),
                LightTexture.pack(Math.max(9, LightTexture.block(light)), LightTexture.sky(light)));
        var move = mob.clientMove();
        float progress = Mth.clamp((mob.clientMoveAge() + partial) / Math.max(1, move.duration()), 0, 1);
        float action = Mth.sin(progress * Mth.PI);
        float press = move == Move.GOLEM_PRESS ? action : 0;
        float open = mob.clientEnraged() ? 1 : move == Move.GOLEM_UNSEAL ? progress : 0;
        float spin = (mob.tickCount + partial) * (.04f + .1f * open);
        float stride = Mth.sin(mob.walkAnimation.position(partial) * .5f) * mob.walkAnimation.speed(partial);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.scale(.0625f, .0625f, .0625f);
        pose.translate(0, 30, 0);
        parts.draw(HIPS, 0, 0, 0);
        parts.draw(APRON, 0, -2, 6.6f);
        parts.draw(SKIRT, 0, -2, 6.6f);
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            pose.translate(side * 6, -5, 0);
            pose.mulPose(Axis.XP.rotation(side * stride * .46f));
            parts.draw(THIGH, 0, 0, 0);
            parts.draw(SHIN, 0, -11, 0);
            parts.draw(ANKLE, 0, -21, 0);
            parts.draw(BOOT, 0, -21, 0);
            pose.popPose();
        }
        pose.mulPose(Axis.XP.rotation(.13f * press));
        parts.draw(FRAME, 0, 0, 0);
        parts.draw(MANIFOLD, 1.8f, 14.7f, 7.5f);
        parts.draw(MANTLE, 0, 16.6f, 0);
        pose.pushPose();
        pose.translate(0, 25, 2);
        pose.mulPose(Axis.XP.rotationDegrees(mob.getViewXRot(partial)));
        parts.draw(MASK, 0, 0, 0);
        parts.draw(EYES, 0, 0, 0);
        if (open > 0) parts.draw(VISOR, 0, 5.4f - 4.24f * open, 5.5f + 2.38f * open);
        pose.popPose();
        parts.draw(CORE, 0, 10, 9);
        for (int side : new int[]{-1, 1}) {
            parts.draw(SHUTTER, side * (5.26f + open * 3.56f), 9.3f, 9.95f);
            parts.draw(RAM, side * 9, 16 + 5 * open + Mth.sin(spin * 2 + side), -8.6f);
            if (open > 0) parts.draw(FIN, side * 9, 16, -6.8f);
            pose.pushPose();
            pose.translate(side * 16, side < 0 ? 15.5 : 13, 0);
            pose.mulPose(Axis.XP.rotation(.21f * side * stride - (side < 0 ? .9f * press : .2f)));
            parts.draw(SHOULDER, 0, 0, 0);
            if (side < 0) parts.draw(SLEEVE, 0, 1.8f, 0);
            else parts.draw(PAULDRON, 1, 3.2f, 0);
            pose.translate(0, -12, 0);
            pose.mulPose(Axis.XP.rotation(-.22f));
            if (side < 0) {
                parts.draw(PRESS_HEAD, 0, -1.2f - 5 * press, 0);
                parts.draw(WRIST_JAW, 0, -5 * press, 0);
            } else {
                parts.draw(BRACER, 0, 0, 0);
                pose.translate(0, -14, 0);
                pose.mulPose(Axis.YP.rotation(-.41f + (move == Move.GOLEM_CROSS ? 1.6f * action : 0)));
                parts.draw(GRIP, 0, 0, 0);
                parts.draw(BLADE, 0, 0, 0);
                if (open > 0) parts.draw(CHANNEL, 0, 0, 0);
            }
            pose.popPose();
        }
        pose.translate(0, 12, -12);
        pose.mulPose(Axis.ZP.rotation(spin));
        parts.draw(HUB, 0, 0, 0);
        for (int i = 0; i < 12; i++) {
            pose.mulPose(Axis.ZP.rotationDegrees(30));
            parts.draw(SPOKE, 0, 0, 0);
        }
        pose.popPose();
        super.render(mob, yaw, partial, pose, buffers, light);
    }

    @FunctionalInterface
    private interface Part {
        void emit(Parts parts);
    }

    private record Parts(PoseStack stack, VertexConsumer out, int light) {
        void draw(Part part, float x, float y, float z) {
            stack.pushPose();
            stack.translate(x, y, z);
            part.emit(this);
            stack.popPose();
        }

        Parts warm(int minimum) {
            return new Parts(stack, out, LightTexture.pack(Math.max(minimum, LightTexture.block(light)), LightTexture.sky(light)));
        }

        void box(ResourceLocation texture, float x, float y, float z, float X, float Y, float Z) {
            var sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(texture);
            int brightness = light;
            face(sprite, brightness, Direction.NORTH, X,Y,z, x,Y,z, x,y,z, X,y,z);
            face(sprite, brightness, Direction.SOUTH, x,Y,Z, X,Y,Z, X,y,Z, x,y,Z);
            face(sprite, brightness, Direction.WEST, x,Y,z, x,Y,Z, x,y,Z, x,y,z);
            face(sprite, brightness, Direction.EAST, X,Y,Z, X,Y,z, X,y,z, X,y,Z);
            face(sprite, brightness, Direction.UP, x,Y,z, X,Y,z, X,Y,Z, x,Y,Z);
            face(sprite, brightness, Direction.DOWN, x,y,Z, X,y,Z, X,y,z, x,y,z);
        }

        private void face(TextureAtlasSprite sprite, int brightness, Direction normal,
                          float x, float y, float z, float X, float Y, float Z,
                          float a, float b, float c, float A, float B, float C) {
            float u = (Math.abs(X-x) + Math.abs(Z-z)) / 16;
            float v = (Math.abs(b-Y) + Math.abs(c-Z)) / 16;
            vertex(sprite, brightness, normal, x,y,z, 0,0);
            vertex(sprite, brightness, normal, A,B,C, 0,v);
            vertex(sprite, brightness, normal, a,b,c, u,v);
            vertex(sprite, brightness, normal, X,Y,Z, u,0);
        }

        private void vertex(TextureAtlasSprite sprite, int brightness, Direction normal,
                            float x, float y, float z, float u, float v) {
            var transform = stack.last();
            out.vertex(transform.pose(), x, y, z).color(255, 255, 255, 255)
                    .uv(sprite.getU(16 * Math.min(1, u)), sprite.getV(16 * Math.min(1, v)))
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(brightness)
                    .normal(transform.normal(), normal.getStepX(), normal.getStepY(), normal.getStepZ()).endVertex();
        }
    }

    private static final ResourceLocation IRON = finish("basalt"), DARK = finish("soot"), STEEL = finish("pewter");
    private static final ResourceLocation COPPER = finish("copper"), BONE = finish("ivory_slip"), EDGE = finish("steel_edge");
    private static final ResourceLocation BIND = finish("braid"), CLOTH = finish("sage_wrap"), WOOD = finish("ironwood");
    private static final ResourceLocation HOT = finish("pyrion"), FIRE = finish("ember"), PALE = finish("porcelain");
    private static final ResourceLocation HEM = finish("mill_stitch"), MOSS = finish("moss");
    private static final Part HIPS = p -> {
        p.box(DARK,-8,-6,-5,8,4,5);
        p.box(COPPER,-9,-5,-5.5f,9,-3,5.5f);
        p.box(BIND,-10,0,-6,10,2,6);
    };
    private static final Part FRAME = p -> {
        p.box(IRON,-11,2,-6,11,17,6);
        p.box(WOOD,-14,13,-5,14,18,5);
        p.box(STEEL,-6,17,-4,6,20,4);
        p.box(DARK,-7,4,5,7,16,7);
        p.box(COPPER,-6,4.2f,6,6,16.2f,7.5f);
        p.box(IRON,-5,5,7,5,15.5f,8);
        for (int side : new int[]{-1,1}) {
            float x = side*8;
            p.box(COPPER,x-1.4f,-2,-7,x+1.4f,16,-5);
            p.box(DARK,x-2,5,-7.3f,x+2,7,-4);
            p.box(BONE,x-2,11,-7.2f,x+2,12,-4);
            p.box(CLOTH,x-1.8f,-4,4,x+1.8f,2,6.4f);
        }
    };
    private static final Part MASK = p -> {
        p.box(DARK,-5.5f,-6,-5,5.5f,6,5.5f);
        p.box(IRON,-6.6f,1,-5.6f,6.6f,6.4f,6.3f);
        p.box(BONE,-5.6f,4,-4,5.6f,7.6f,6.7f);
        p.box(PALE,-4,7.6f,-3.6f,4,8.5f,5);
        p.box(COPPER,-6.9f,1.6f,-5.9f,6.9f,2.6f,7.7f);
        p.box(BONE,-6.25f,2.6f,5.7f,6.25f,5.8f,7.3f);
        p.box(IRON,-1.23f,2.54f,7.3f,1.23f,6.9f,7.7f);
        p.box(DARK,-5.1f,-4.8f,5,5.1f,1.6f,6.9f);
        p.box(BONE,-3.35f,-5.7f,5,3.35f,-.88f,7.36f);
        p.box(PALE,-1.69f,-6.6f,5.4f,1.69f,-2,7.57f);
        for (int s : new int[]{-1,1}) {
            p.box(COPPER,s*5.7f-1,-4,-2,s*5.7f+1,2,3);
            p.box(IRON,s*4.65f-1.3f,-6,3,s*4.65f+1.3f,-.35f,7.5f);
            p.box(BONE,s*4.8f-.8f,-4.5f,7.5f,s*4.8f+.8f,-.35f,7.9f);
        }
    };
    private static final Part EYES = p -> p.warm(15).box(FIRE,-4.55f,.14f,6.9f,4.55f,1,7.04f);
    private static final Part MANTLE = p -> {
        p.box(MOSS,-15,0,-7,13,3,7);
        p.box(CLOTH,-13,2,-7.5f,10,5,7.5f);
        p.box(CLOTH,-15,-2,6,4,1.6f,8.7f);
        p.box(HEM,-14,-2.6f,7,3,-1.8f,8.8f);
        p.box(COPPER,-11,-3.6f,8.8f,-7,1,9.5f);
        p.box(BONE,-10,-2.6f,9.5f,-8,.1f,9.75f);
    };
    private static final Part SLEEVE = p -> {
        p.box(CLOTH,-8,-6,-8,7,5,8);
        p.box(MOSS,-9,-4,-8.3f,6,3,8.3f);
        p.box(CLOTH,-10,-2,-8.65f,5,2,8.65f);
        p.box(HEM,-9,-5,-8.6f,6,-4,8.6f);
        p.box(BONE,-9,3,-7.5f,6,5.5f,7.5f);
        p.box(IRON,-7,5.5f,-6,5,6.8f,6);
    };
    private static final Part PRESS_HEAD = p -> {
        p.box(DARK,-5.6f,-16,-5.6f,5.6f,-1,5.6f);
        p.box(BONE,-6,-12,-6,6,-3,6);
        p.box(COPPER,-6.5f,-14,-6.5f,6.5f,-12,6.5f);
        for (int i=-1;i<=1;i++) {
            p.box(IRON,i*3-1,-11,6,i*3+1,-4,6.28f);
            p.warm(13).box(HOT,i*3-.54f,-10,6.28f,i*3+.54f,-5,6.49f);
        }
    };
    private static final Part WRIST_JAW = p -> {
        p.box(IRON,-7,-18,0,7,-14,7);
        p.box(EDGE,-6.5f,-18.08f,.55f,6.5f,-17.84f,1.46f);
        p.box(COPPER,-5,-17.6f,7,5,-15.3f,7.45f);
        p.box(BONE,-2.3f,-17.8f,7.45f,2.3f,-15.15f,7.8f);
    };

    private static final Part PAULDRON = p -> {
        p.box(IRON,0,-1,-6.8f,10,1,6.8f);
        p.box(COPPER,2,1,-7,11,2,7);
        p.box(BONE,3,2,-6.78f,11.5f,3.75f,6.78f);
        p.box(EDGE,11,-.3f,-5.6f,12,3.2f,5.6f);
        p.box(CLOTH,3,-1.7f,-7.24f,9,.93f,7.24f);
        for (int s:new int[]{-1,1})
            p.warm(14).box(HOT,2,.22f,s*7.34f-.12f,8,.82f,s*7.34f+.12f);
    };
    private static final Part VISOR = p -> {
        p.box(IRON,-6.8f,0,0,6.8f,2.8f,1.1f);
        p.box(COPPER,-5.8f,.48f,1.1f,5.8f,1.42f,1.47f);
        p.box(BONE,-1.38f,-.85f,1.47f,1.38f,3.2f,2.13f);
        p.warm(15).box(FIRE,-.6f,-.22f,2.13f,.6f,2.42f,2.26f);
        for (int side:new int[]{-1,1}) {
            p.box(IRON,side*5.7f-.93f,-4.5f,.28f,side*5.7f+.93f,.27f,1.43f);
            p.warm(15).box(HOT,side*5.7f-.4f,-3.9f,1.43f,side*5.7f+.4f,-.35f,1.63f);
        }
    };

    private static final Part SHUTTER = p -> {
        p.box(IRON,-3.7f,-6,-1,3.7f,6,1);
        p.box(COPPER,-4,-5,.8f,4,5,2);
        p.box(BONE,-3.4f,1,1.9f,3.4f,4.4f,2.6f);
        p.box(STEEL,-3.3f,-3.5f,2,3.3f,.48f,2.5f);
        p.box(IRON,-3,-4.4f,2.5f,3,-3.4f,2.8f);
    };
    private static final Part THIGH = p -> {
        p.box(WOOD,-4,-11,-3.4f,4,1,3.4f);
        p.box(DARK,-5,-4,-4,5,-1,4);
        p.box(COPPER,-4.5f,-10,-4,4.5f,-7,4);
        p.box(CLOTH,-4,-10,4,4,0,5);
        p.box(BIND,-4,-9,5,4,-7.6f,5.45f);
    };
    private static final Part SHIN = p -> {
        p.box(IRON,-4,-7.8f,-4,4,1,4);
        p.box(COPPER,-5,-2,-5,5,2,5);
        p.box(BONE,-3,-3,4.8f,3,2.6f,6);
        p.box(WOOD,-3.5f,-7.9f,4,3.5f,-3.5f,5);
        p.box(COPPER,-4.23f,-8.3f,-4.22f,4.23f,-7.23f,4.22f);
    };
    private static final Part ANKLE = p -> {
        p.box(STEEL,-2.91f,-.26f,-2.81f,2.91f,5.42f,2.81f);
        p.box(DARK,-1.03f,.9f,2.81f,1.03f,5,3);
        p.box(IRON,-4.2f,-1.2f,-3.45f,4.2f,1.35f,3.58f);
        p.box(BONE,-2.1f,-.83f,3.58f,2.1f,.81f,3.88f);
    };

    private static final Part BOOT = p -> {
        p.box(DARK,-5,-4,-5,5,0,7);
        p.box(STEEL,-5,-4,6,5,-1,9);
        p.box(COPPER,-5.1f,-1,-5,5.1f,1,6);
        p.box(IRON,-5.2f,-4.1f,-5.2f,5.2f,-3,9.1f);
    };
    private static final Part MANIFOLD = p -> {
        p.box(DARK,0,-1.6f,-1.2f,13,1.6f,1.2f);
        p.box(COPPER,.2f,-1.4f,1.1f,12.8f,1.4f,1.55f);
        p.warm(11).box(HOT,.35f,-.72f,1.45f,12.65f,.72f,1.8f);
        for (int x : new int[]{1,6,11}) p.box(BIND,x-.3f,-1.75f,-1.3f,x+.45f,1.75f,2);
    };

    private static final Part SHOULDER = p -> {
        p.box(DARK,-5,-6,-6,5,5,6);
        p.box(COPPER,-6,-3,-7,6,6,7);
        p.box(IRON,-6.4f,-2.5f,-7.3f,6.4f,4.5f,7.3f);
        p.box(STEEL,-5,5.7f,-6,5,7.5f,6);
        p.box(BIND,-1.5f,5,-6.2f,1.5f,7.9f,6.2f);
        p.box(IRON,-6.6f,4.2f,-7.4f,6.6f,5.35f,7.4f);
        p.box(CLOTH,-4,5.45f,-7.15f,4,6.75f,-6.12f);
        p.box(COPPER,-3.4f,6.75f,-7,3.4f,7.6f,-6.15f);
        p.warm(12).box(HOT,-.75f,-9,3.9f,.75f,-4.3f,4.24f);
        p.box(WOOD,-3.5f,-13,-3,3.5f,-4,3);
        p.box(COPPER,-4.5f,-11,-4,4.5f,-9,4);
        p.box(STEEL,-1,-13,3,1,-4,4.5f);
    };
    private static final Part BRACER = p -> {
        p.box(IRON,-4.5f,-12,-4,4.5f,1,4);
        p.box(COPPER,-5,-4,-4.5f,5,-1,4.5f);
        p.box(CLOTH,-4.9f,-10,-4.3f,4.9f,-4,4.3f);
        p.box(BIND,-5,-11.4f,-4.5f,5,-9,4.5f);
        p.box(DARK,-2.95f,-15.1f,-2.95f,2.95f,-10.9f,2.95f);
        p.box(STEEL,-3.24f,-13.05f,-3.24f,3.24f,-11.8f,3.24f);
        p.box(COPPER,-2,-9,4,2,-2,5);
        p.warm(12).box(HOT,-.8f,-8,5,.8f,-3,5.3f);
    };
    private static final Part GRIP = p -> {
        p.box(DARK,-4.16f,-3.1f,-3.4f,3.97f,3.1f,2.4f);
        for (int i=-1;i<=1;i++) {
            float x=i*2.56f;
            p.box(IRON,x-1.16f,-2.81f,1.81f,x+1.16f,2.1f,3.7f);
            p.box(STEEL,x-1.08f,-3.35f,.5f,x+1.08f,-1.38f,3.39f);
            p.box(COPPER,x-.89f,.49f,3.7f,x+.89f,1.28f,3.94f);
        }
        p.box(IRON,-4.33f,.95f,-2.54f,-1.11f,3.61f,2.8f);
    };
    private static final Part BLADE = p -> {
        p.box(WOOD,-11,-1.5f,-1.5f,10,1.5f,1.5f);
        p.box(COPPER,-12,-2.4f,-2.4f,-9,2.4f,2.4f);
        p.box(IRON,6,-7,-2.8f,9,7,2.8f);
        p.box(BIND,6.5f,-5,-3,9.5f,5,3);
        for (int i=0;i<7;i++) {
            float x=9+i*6, y=i<4 ? 0 : (i-3)*(i-3)*.55f;
            float h=i<5 ? 4 : 4-(i-4)*1.2f;
            p.box(IRON,x,y-h,-1.5f,x+6,y+h,1.5f);
            p.box(EDGE,x,y-h-1,-1.55f,x+6,y-h+1.1f,1.55f);
            p.box(STEEL,x,y-h-1.65f,-.8f,x+6,y-h-.9f,.8f);
            p.box(COPPER,x,y+h-.9f,-1.65f,x+6,y+h+.3f,1.65f);
        }
        p.box(EDGE,51,4,-1,54,7,1);
    };
    private static final Part CHANNEL = p -> {
        for (int i=0;i<7;i++) {
            float x=9+i*6, y=i<4 ? 0 : (i-3)*(i-3)*.55f;
            p.warm(13).box(HOT,x,y-.66f,-1.6f,x+6,y+.66f,1.6f);
        }
    };
    private static final Part SPOKE = p -> {
        p.box(IRON,-1,2,-.8f,1,10,.8f);
        p.box(COPPER,-2.62f,8.6f,-1.4f,2.62f,10.2f,1.4f);
        p.box(STEEL,-1.4f,10,-1.1f,1.4f,11.5f,1.1f);
    };
    private static final Part HUB = p -> {
        p.box(IRON,-3,-3,-2,3,3,2);
        p.box(COPPER,-2,-2,-2.5f,2,2,2.5f);
        p.box(BONE,-1,-1,-2.7f,1,1,2.7f);
    };
    private static final Part CORE = p -> {
        p.box(DARK,-4,-5,-1,4,5,1);
        for (int i=-1;i<=1;i++) {
            float height = i==0 ? 4.4f : 2.8f;
            p.warm(14).box(HOT,i*2.35f-.84f,-height,1,i*2.35f+.84f,height,1.48f);
            p.warm(15).box(FIRE,i*2.35f-.47f,-height+.35f,1.48f,i*2.35f+.47f,height-.45f,1.65f);
        }
    };
    private static final Part RAM = p -> {
        p.box(STEEL,-1.1f,-5,-1.1f,1.1f,5,1.1f);
        p.box(COPPER,-1.7f,2,-1.7f,1.7f,6,1.7f);
        p.box(DARK,-2,5,-2,2,7,2);
    };
    private static final Part FIN = p -> {
        p.box(DARK,-1.9f,0,-1,1.9f,9,1);
        p.box(COPPER,-2.1f,6,-1.16f,2.1f,8,1.16f);
        p.box(STEEL,-1.45f,8,-.88f,1.45f,11,.88f);
        p.warm(14).box(FIRE,-.7f,1,1,.7f,6,1.18f);
    };
    private static final Part APRON = p -> {
        p.box(MOSS,-7,-9,-.6f,6,1,.6f);
        p.box(CLOTH,-7.1f,-9,.6f,3,1,1);
        p.box(BIND,-5.6f,-9,1,-4.7f,0,1.18f);
    };
    private static final Part SKIRT = p -> {
        p.box(MOSS,-7,-17,-.6f,6,-9,.6f);
        p.box(CLOTH,-7.1f,-13,.6f,3,-9,1);
        p.box(HEM,-7,-16,.6f,6,-14,1.1f);
        p.box(CLOTH,-5,-20,-.52f,2,-17,.5f);
        p.box(CLOTH,3,-18,-.51f,5,-17,.5f);
        p.box(BIND,-5.6f,-12,1,-4.7f,-9,1.18f);
    };
}
