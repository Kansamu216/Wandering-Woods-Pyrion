package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.boss.BodyMotion;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.RigMotion;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import static dev.kansamu.pyrion.WardenMove.*;
import static dev.kansamu.pyrion.MachineAnimation.Part;

/** Forge units are sixteenths of a block. The origin is between the feet, facing positive Z. */
final class ForgeRig {
    private static ResourceLocation finish(String key) { return ResourceLocation.fromNamespaceAndPath(Pyrion.ID,"block/forge/" + key); }
    private static final ResourceLocation IRON = finish("basalt"), DARK = finish("soot"), STEEL = finish("pewter");
    private static final ResourceLocation COPPER = finish("copper"), BONE = finish("ivory_slip"), EDGE = finish("steel_edge");
    private static final ResourceLocation BIND = finish("braid"), CLOTH = finish("sage_wrap"), WOOD = finish("ironwood");
    private static final ResourceLocation HOT = finish("pyrion"), FIRE = finish("ember"), PALE = finish("porcelain");
    private static final ResourceLocation HEM = finish("mill_stitch"), MOSS = finish("moss");
    private static final Part HIPS = Part.boxes(p -> {
        p.box(DARK,-8,-6,-5,8,4,5);
        p.box(COPPER,-9,-5,-5.5f,9,-3,5.5f);
        p.box(BIND,-10,0,-6,10,2,6);
    });
    private static final Part FRAME = Part.boxes(p -> {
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
    });
    private static final Part MASK = Part.boxes(p -> {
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
    });
    private static final Part EYES = Part.boxes(p -> p.warm(15).box(FIRE,-4.55f,.14f,6.9f,4.55f,1,7.04f));
    private static final Part MANTLE = Part.boxes(p -> {
        p.box(MOSS,-15,0,-7,13,3,7);
        p.box(CLOTH,-13,2,-7.5f,10,5,7.5f);
        p.box(CLOTH,-15,-2,6,4,1.6f,8.7f);
        p.box(HEM,-14,-2.6f,7,3,-1.8f,8.8f);
        p.box(COPPER,-11,-3.6f,8.8f,-7,1,9.5f);
        p.box(BONE,-10,-2.6f,9.5f,-8,.1f,9.75f);
    });
    private static final Part SLEEVE = Part.boxes(p -> {
        p.box(CLOTH,-8,-6,-8,7,5,8);
        p.box(MOSS,-9,-4,-8.3f,6,3,8.3f);
        p.box(CLOTH,-10,-2,-8.65f,5,2,8.65f);
        p.box(HEM,-9,-5,-8.6f,6,-4,8.6f);
        p.box(BONE,-9,3,-7.5f,6,5.5f,7.5f);
        p.box(IRON,-7,5.5f,-6,5,6.8f,6);
    });
    private static final Part PRESS_HEAD = Part.boxes(p -> {
        p.box(DARK,-5.6f,-16,-5.6f,5.6f,-1,5.6f);
        p.box(BONE,-6,-12,-6,6,-3,6);
        p.box(COPPER,-6.5f,-14,-6.5f,6.5f,-12,6.5f);
        for (int i=-1;i<=1;i++) {
            p.box(IRON,i*3-1,-11,6,i*3+1,-4,6.28f);
            p.warm(13).box(HOT,i*3-.54f,-10,6.28f,i*3+.54f,-5,6.49f);
        }
    });
    private static final Part WRIST_JAW = Part.boxes(p -> {
        p.box(IRON,-7,-18,0,7,-14,7);
        p.box(EDGE,-6.5f,-18.08f,.55f,6.5f,-17.84f,1.46f);
        p.box(COPPER,-5,-17.6f,7,5,-15.3f,7.45f);
        p.box(BONE,-2.3f,-17.8f,7.45f,2.3f,-15.15f,7.8f);
    });
    private static final Part GUIDE = Part.boxes(p -> {
        p.box(DARK,-6.4f,-19.6f,3.86f,6.4f,-12,5.25f);
        p.box(COPPER,-6.65f,-20.1f,3.75f,6.65f,-18.2f,5.55f);
        p.warm(15).box(FIRE,-5.55f,-20.3f,4.2f,5.55f,-20.1f,4.96f);
    });
    private static final Part PAULDRON = Part.boxes(p -> {
        p.box(IRON,0,-1,-6.8f,10,1,6.8f);
        p.box(COPPER,2,1,-7,11,2,7);
        p.box(BONE,3,2,-6.78f,11.5f,3.75f,6.78f);
        p.box(EDGE,11,-.3f,-5.6f,12,3.2f,5.6f);
        p.box(CLOTH,3,-1.7f,-7.24f,9,.93f,7.24f);
        for (int s:new int[]{-1,1})
            p.warm(14).box(HOT,2,.22f,s*7.34f-.12f,8,.82f,s*7.34f+.12f);
    });
    private static final Part VISOR = Part.boxes(p -> {
        p.box(IRON,-6.8f,0,0,6.8f,2.8f,1.1f);
        p.box(COPPER,-5.8f,.48f,1.1f,5.8f,1.42f,1.47f);
        p.box(BONE,-1.38f,-.85f,1.47f,1.38f,3.2f,2.13f);
        p.warm(15).box(FIRE,-.6f,-.22f,2.13f,.6f,2.42f,2.26f);
        for (int side:new int[]{-1,1}) {
            p.box(IRON,side*5.7f-.93f,-4.5f,.28f,side*5.7f+.93f,.27f,1.43f);
            p.warm(15).box(HOT,side*5.7f-.4f,-3.9f,1.43f,side*5.7f+.4f,-.35f,1.63f);
        }
    });
    private static final Part PRESS_ROD = Part.boxes(p -> {
        p.box(STEEL,-2.96f,-1,-2.96f,2.96f,0,2.96f);
        p.box(COPPER,-3.12f,-.38f,-3.12f,3.12f,-.26f,3.12f);
    });
    private static final Part SHUTTER = Part.boxes(p -> {
        p.box(IRON,-3.7f,-6,-1,3.7f,6,1);
        p.box(COPPER,-4,-5,.8f,4,5,2);
        p.box(BONE,-3.4f,1,1.9f,3.4f,4.4f,2.6f);
        p.box(STEEL,-3.3f,-3.5f,2,3.3f,.48f,2.5f);
        p.box(IRON,-3,-4.4f,2.5f,3,-3.4f,2.8f);
    });
    static final Part THIGH = Part.boxes(p -> {
        p.box(WOOD,-4,-11,-3.4f,4,1,3.4f);
        p.box(DARK,-5,-4,-4,5,-1,4);
        p.box(COPPER,-4.5f,-10,-4,4.5f,-7,4);
        p.box(CLOTH,-4,-10,4,4,0,5);
        p.box(BIND,-4,-9,5,4,-7.6f,5.45f);
    });
    static final Part SHIN = Part.boxes(p -> {
        p.box(IRON,-4,-7.8f,-4,4,1,4);
        p.box(COPPER,-5,-2,-5,5,2,5);
        p.box(BONE,-3,-3,4.8f,3,2.6f,6);
        p.box(WOOD,-3.5f,-7.9f,4,3.5f,-3.5f,5);
        p.box(COPPER,-4.23f,-8.3f,-4.22f,4.23f,-7.23f,4.22f);
    });
    static final Part ANKLE = Part.boxes(p -> {
        p.box(STEEL,-2.91f,-.26f,-2.81f,2.91f,5.42f,2.81f);
        p.box(DARK,-1.03f,.9f,2.81f,1.03f,5,3);
        p.box(IRON,-4.2f,-1.2f,-3.45f,4.2f,1.35f,3.58f);
        p.box(BONE,-2.1f,-.83f,3.58f,2.1f,.81f,3.88f);
    });
    // Facing out from a hinge on the +X side. The inset square follows the outer link.
    static final Part PIN = Part.boxes(p -> {
        p.box(DARK,-1.35f,-2.57f,-2.57f,.48f,2.57f,2.57f);
        p.box(COPPER,.48f,-1.96f,-1.96f,1.16f,1.96f,1.96f);
        p.box(STEEL,1.16f,-1.12f,-1.12f,1.47f,1.12f,1.12f);
        p.box(IRON,1.47f,-.29f,-.78f,1.57f,.29f,.78f);
    });
    private static final Part PISTON = Part.boxes(p -> {
        p.box(STEEL,-.65f,-1,-.65f,.65f,.06f,.65f);
    });
    private static final Part SOCKET = Part.boxes(p -> {
        p.box(IRON,-1.25f,-3.35f,-1.25f,1.25f,.85f,1.25f);
        p.box(COPPER,-1.42f,-3.68f,-1.42f,1.42f,-2.58f,1.42f);
        p.box(STEEL,-1.64f,-.67f,-.68f,1.64f,.65f,.68f);
    });
    static final Part BOOT = Part.boxes(p -> {
        p.box(DARK,-5,-4,-5,5,0,7);
        p.box(STEEL,-5,-4,6,5,-1,9);
        p.box(COPPER,-5.1f,-1,-5,5.1f,1,6);
        p.box(IRON,-5.2f,-4.1f,-5.2f,5.2f,-3,9.1f);
    });
    private static final Part MANIFOLD = Part.boxes(p -> {
        p.box(DARK,0,-1.6f,-1.2f,13,1.6f,1.2f);
        p.box(COPPER,.2f,-1.4f,1.1f,12.8f,1.4f,1.55f);
        p.warm(11).box(HOT,.35f,-.72f,1.45f,12.65f,.72f,1.8f);
        for (int x : new int[]{1,6,11}) p.box(BIND,x-.3f,-1.75f,-1.3f,x+.45f,1.75f,2);
    });
    private static final Part PULSE = Part.boxes(p -> {
        p.warm(15).box(FIRE,-.88f,-.5f,-.4f,.88f,.5f,.4f);
        p.warm(15).box(BONE,-.44f,-.35f,.38f,.44f,.35f,.48f);
    });
    private static final Part SHOULDER = Part.boxes(p -> {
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
    });
    private static final Part BRACER = Part.boxes(p -> {
        p.box(IRON,-4.5f,-12,-4,4.5f,1,4);
        p.box(COPPER,-5,-4,-4.5f,5,-1,4.5f);
        p.box(CLOTH,-4.9f,-10,-4.3f,4.9f,-4,4.3f);
        p.box(BIND,-5,-11.4f,-4.5f,5,-9,4.5f);
        p.box(DARK,-2.95f,-15.1f,-2.95f,2.95f,-10.9f,2.95f);
        p.box(STEEL,-3.24f,-13.05f,-3.24f,3.24f,-11.8f,3.24f);
        p.box(COPPER,-2,-9,4,2,-2,5);
        p.warm(12).box(HOT,-.8f,-8,5,.8f,-3,5.3f);
    });
    private static final Part GRIP = Part.boxes(p -> {
        p.box(DARK,-4.16f,-3.1f,-3.4f,3.97f,3.1f,2.4f);
        for (int i=-1;i<=1;i++) {
            float x=i*2.56f;
            p.box(IRON,x-1.16f,-2.81f,1.81f,x+1.16f,2.1f,3.7f);
            p.box(STEEL,x-1.08f,-3.35f,.5f,x+1.08f,-1.38f,3.39f);
            p.box(COPPER,x-.89f,.49f,3.7f,x+.89f,1.28f,3.94f);
        }
        p.box(IRON,-4.33f,.95f,-2.54f,-1.11f,3.61f,2.8f);
    });
    private static final Part BLADE = Part.boxes(p -> {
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
    });
    private static final Part CHANNEL = Part.boxes(p -> {
        for (int i=0;i<7;i++) {
            float x=9+i*6, y=i<4 ? 0 : (i-3)*(i-3)*.55f;
            p.warm(13).box(HOT,x,y-.66f,-1.6f,x+6,y+.66f,1.6f);
        }
    });
    static void flashBlade(PoseStack p, MultiBufferSource buffers, float time, float broken) {
        var beat=FLASH.combo.beats().getFirst();
        var cue=beat.cue();
        var vertices=buffers.getBuffer(RenderType.debugQuads());
        float speed=sweep(cue,time)-sweep(cue,time-.8f);
        for (int echo=0;echo<=2;echo++) {
            if (echo>0 && (speed<.01f || broken>0)) break;
            float sample=time-echo*.38f;
            p.pushPose();
            p.mulPose(Axis.YP.rotation(bladeAngle(beat,sample)-Mth.HALF_PI));
            p.mulPose(Axis.ZP.rotation(.36f-.62f*sweep(cue,sample)));
            p.mulPose(Axis.XP.rotation(-.53f+.89f*sweep(cue,sample)));
            for (int i=0;i<5;i++) {
                float size=shardSize(i,time,broken);
                if (size<=0) continue;
                float side=i%2==0 ? 1 : -1;
                float split=Math.max(broken,time-cue.end()-(4-i)*.45f);
                float drift=Curve.ease(split,0,4);
                p.pushPose();
                p.translate(2+7*i+drift*(2+i),drift*4,side*drift*(4+i));
                p.mulPose(Axis.ZP.rotation(side*drift*1.5f));
                p.scale(size,size,size);
                float opacity=echo==0 ? size : size*speed/echo;
                new BossInk(p,vertices).glassEdge(i,opacity,echo>0);
                p.popPose();
            }
            p.popPose();
        }
    }
    private static final Part SPOKE = Part.boxes(p -> {
        p.box(IRON,-1,2,-.8f,1,10,.8f);
        p.box(COPPER,-2.62f,8.6f,-1.4f,2.62f,10.2f,1.4f);
        p.box(STEEL,-1.4f,10,-1.1f,1.4f,11.5f,1.1f);
    });
    private static final Part HUB = Part.boxes(p -> {
        p.box(IRON,-3,-3,-2,3,3,2);
        p.box(COPPER,-2,-2,-2.5f,2,2,2.5f);
        p.box(BONE,-1,-1,-2.7f,1,1,2.7f);
    });
    private static final Part EXHAUST = Part.boxes(p -> {
        p.box(IRON,-4,-1,0,4,8,6.8f);
        p.box(DARK,-7,-2,-3,7,2,1);
        p.box(STEEL,-7.4f,1.5f,-3.7f,7.4f,2.3f,.7f);
        p.box(IRON,-6.7f,-2.3f,-3.6f,6.7f,-1.5f,.7f);
        for (int side : new int[]{-1,1}) {
            float x=side*3.4f;
            p.box(COPPER,x-3.1f,-1.48f,-3.8f,x+3.1f,1.48f,-3);
            p.box(DARK,x-2.8f,-1.15f,-4,x+2.8f,1.15f,-3.8f);
            p.box(BONE,side*7-.5f,-1.45f,-2.6f,side*7+.5f,1.45f,.45f);
        }
    });
    private static final Part IGNITER = Part.boxes(p -> {
        for (int side : new int[]{-1,1}) {
            float x=side*3.4f;
            p.warm(15).box(FIRE,x-2.55f,-.9f,-4.04f,x+2.55f,.9f,-4);
        }
    });

    private static void thruster(PoseStack p, MachineAnimation.Output out, MultiBufferSource buffers,
                                 float age, float boost, float drive, boolean vault) {
        // Anchor the ports to the waist so a swinging shoulder cannot whip the exhaust sideways.
        p.pushPose();
        p.translate(0,-7.25-2*drive,-11);
        p.mulPose(Axis.XP.rotation(-.14f-(vault ? .58f : .08f)*boost));
        out.part(EXHAUST,p);
        if (boost>0) {
            p.pushPose();
            p.scale(1,boost,1);
            out.part(IGNITER,p);
            p.popPose();
            if (buffers!=null || out instanceof ForgePose) {
                p.translate(0,0,-4.08);
                p.mulPose(Axis.XP.rotation(-Mth.HALF_PI-.18f));
                p.scale(1.7f,1.7f,1.7f);
                if (out instanceof ForgePose stream) stream.plume(p,age,boost);
                else plume(p.last(),buffers,age,boost);
            }
        }
        p.popPose();
    }
    static void plume(PoseStack.Pose pose, MultiBufferSource buffers, float age, float boost) {
        var vertices=buffers.getBuffer(RenderType.debugQuads());
        for (int side=-1;side<=1;side+=2) {
            float span=boost*(10+.86f*Mth.sin(age*1.8f+side));
            DrivenExhaust.plume(vertices,pose.pose(),side*2,span,boost);
        }
    }
    private static final Part CORE = Part.boxes(p -> {
        p.box(DARK,-4,-5,-1,4,5,1);
        for (int i=-1;i<=1;i++) {
            float height = i==0 ? 4.4f : 2.8f;
            p.warm(14).box(HOT,i*2.35f-.84f,-height,1,i*2.35f+.84f,height,1.48f);
            p.warm(15).box(FIRE,i*2.35f-.47f,-height+.35f,1.48f,i*2.35f+.47f,height-.45f,1.65f);
        }
    });
    private static final Part RAM = Part.boxes(p -> {
        p.box(STEEL,-1.1f,-5,-1.1f,1.1f,5,1.1f);
        p.box(COPPER,-1.7f,2,-1.7f,1.7f,6,1.7f);
        p.box(DARK,-2,5,-2,2,7,2);
    });
    private static final Part FIN = Part.boxes(p -> {
        p.box(DARK,-1.9f,0,-1,1.9f,9,1);
        p.box(COPPER,-2.1f,6,-1.16f,2.1f,8,1.16f);
        p.box(STEEL,-1.45f,8,-.88f,1.45f,11,.88f);
        p.warm(14).box(FIRE,-.7f,1,1,.7f,6,1.18f);
    });
    private static final Part APRON = Part.boxes(p -> {
        p.box(MOSS,-7,-9,-.6f,6,1,.6f);
        p.box(CLOTH,-7.1f,-9,.6f,3,1,1);
        p.box(BIND,-5.6f,-9,1,-4.7f,0,1.18f);
    });
    private static final Part SKIRT = Part.boxes(p -> {
        p.box(MOSS,-7,-17,-.6f,6,-9,.6f);
        p.box(CLOTH,-7.1f,-13,.6f,3,-9,1);
        p.box(HEM,-7,-16,.6f,6,-14,1.1f);
        p.box(CLOTH,-5,-20,-.52f,2,-17,.5f);
        p.box(CLOTH,3,-18,-.51f,5,-17,.5f);
        p.box(BIND,-5.6f,-12,1,-4.7f,-9,1.18f);
    });
    private static void pulse(PoseStack p, MachineAnimation.Output out, float flow, float start, float end,
                              float x,float y,float z,float dx,float dy,float dz) {
        if (flow < start || flow >= end) return;
        float u = (flow-start)/(end-start);
        p.pushPose();
        p.translate(x+u*dx,y+u*dy,z+u*dz);
        if (dy != 0) p.mulPose(Axis.ZP.rotationDegrees(90));
        out.part(PULSE,p);
        p.popPose();
    }
    // Both gear assemblies rotate as rigid bodies. Bake the twelve spokes once per reload.
    private static final Part WHEEL = (p, vertices, light, overlay) -> {
        HUB.draw(p, vertices, light, overlay);
        p.pushPose();
        for (int i=0;i<12;i++) {
            p.mulPose(Axis.ZP.rotationDegrees(30));
            SPOKE.draw(p, vertices, light, overlay);
        }
        p.popPose();
    };

    private static void wheel(PoseStack p, MachineAnimation.Output out, float spin, float scale) {
        p.pushPose();
        p.mulPose(Axis.ZP.rotation(spin));
        p.scale(scale,scale,scale);
        out.part(WHEEL,p);
        p.popPose();
    }

    private static void pin(PoseStack p, MachineAnimation.Output out, int side, float offset, float scale) {
        p.pushPose();
        p.translate(side*offset,0,0);
        if (side<0) p.mulPose(Axis.YP.rotation(Mth.PI));
        p.scale(scale,scale,scale);
        out.part(PIN,p);
        p.popPose();
    }

    // The rod joins a fixed lug on the upper arm to a moving lug on the forearm.
    private static void elbowLink(PoseStack p, MachineAnimation.Output out, int side, float elbow) {
        float down=3+6*Mth.cos(elbow)-3.5f*Mth.sin(elbow);
        float back=3.5f-6*Mth.sin(elbow)-3.5f*Mth.cos(elbow);
        p.pushPose();
        p.translate(side*3.86,3,-3.5);
        p.mulPose(Axis.XP.rotation((float)-Math.atan2(back,down)));
        out.part(SOCKET,p);
        p.scale(1,(float)Math.hypot(down,back),1);
        out.part(PISTON,p);
        p.popPose();
    }

    interface LegOutput extends MachineAnimation.Output {
        void leg(PoseStack root, int side, ForgeJoints.Leg joint, float yaw, float pitch);
    }

    static void leg(PoseStack p, MachineAnimation.Output out, int side,
                            ForgeJoints.Leg joint, float yaw, float pitch) {
        p.pushPose();
        p.translate(joint.x(),joint.y(),joint.z());
        p.mulPose(Axis.ZP.rotation(joint.spread()));
        p.mulPose(Axis.XP.rotation(joint.hip()));
        out.part(THIGH,p);
        p.translate(0,-ForgeJoints.THIGH,0);
        p.mulPose(Axis.XP.rotation(joint.knee()));
        pin(p,out,side,5,.94f);
        out.part(SHIN,p);
        p.translate(0,-ForgeJoints.SHIN-joint.extension(),0);
        out.part(ANKLE,p);
        p.mulPose(Axis.XP.rotation(-joint.hip()-joint.knee()));
        p.mulPose(Axis.ZP.rotation(-joint.spread()));
        p.mulPose(Axis.YP.rotation(yaw));
        p.mulPose(Axis.XP.rotation(pitch));
        pin(p,out,side,4.3f,.62f);
        out.part(BOOT,p);
        p.popPose();
    }

    // Relative to contact. The heel and pelvis start the motion, the shoulder
    // accelerates through the plant and the blade is the last thing to arrive.
    private static final Curve.Track PLANT = new Curve.Track(-9,0, -6,.36f, -4,1, -1,.19f, 2,0);
    private static final Curve.Track DRIVE = new Curve.Track(-6,0, -4,.11f, -2,.62f, 0,1, 3,.87f, 10,0);
    private static final Curve.Track FOLLOW = new Curve.Track(-2,0, 0,.39f, 3,1, 6,.74f, 13,0);
    private static final Curve.Track HIP_TURN = new Curve.Track(-9,0, -6,.21f, -4,.08f, -1,-.43f, 3,-.28f, 10,0);
    private static final Curve.Track HEEL = new Curve.Track(-9,0, -6.4f,1, -4,0);
    private static final Curve.Track LAG = new Curve.Track(-6,0, -2,.43f, 1,.18f, 5,-1, 10,.19f, 15,0);
    private static final Curve.Track BRACE = new Curve.Track(-13,0, -7,.69f, -4,1, 1,.88f, 6,.4f, 14,0);
    private static final Curve.Track LIFT = new Curve.Track(0,0, 5,.15f, 12,.91f, 16,1);
    private static final Curve.Track DIP = new Curve.Track(0,0, 4,.16f, 8,1, 11,.83f, 16,.29f, 20,0);
    private static final Curve.Track VENTS = new Curve.Track(0,0, 8,.52f, 14,.37f, 19,1, 24,.86f, 34,0);
    private static final Curve.Track SPREAD = new Curve.Track(0,0, 17,.51f, 24,.83f, 28,1, 32,.38f, 38,0);
    private static final Curve.Track CRUSH = new Curve.Track(34,0, 42,.39f, 51,1, 56,.08f, 60,0);
    private static final Curve.Track JUMP = new Curve.Track(0,0, 9,.8f, 16,.08f, 23,.15f, 31,.94f, 39,.41f, 52,0);
    private static final Curve.Track HAMMER = new Curve.Track(-30,0, -21,.28f, -16,.83f, -9,1, -5,.98f, -2,.63f, 0,0);
    private static final Curve.Track RETREAT = new Curve.Track(12,0, 16,.87f, 19,-.36f, 23,-.11f, 26,1, 30,.45f, 37,0);
    private static final Curve.Track PLUNGE = new Curve.Track(-5,0, -2,.24f, 0,1, 2,.98f, 7,.90f, 12,.52f, 22,0);
    private static final Curve.Track LOCK = new Curve.Track(0,0, 6,.27f, 10,1, 14,.75f, 18,.45f, 25,.6f);
    private static final Curve.Track UNFOLD = new Curve.Track(0,0, 7,.04f, 10,.24f, 16,1.09f, 20,.96f, 24,1);
    private static final Curve.Track KICK = new Curve.Track(-5,0, -1,-.16f, 2,1, 5,.44f, 9,-.12f, 12,0);
    private static final Curve.Track SETTLE = new Curve.Track(-3,0, 1,.18f, 4,1, 8,-.38f, 12,.12f, 16,0);
    private static final Curve.Track LAND = new Curve.Track(-4,0, -2,.13f, 1.4f,.94f, 4,.72f, 10,-.08f, 17,0);

    private static void seatBlade(PoseStack p, Matrix4f floor, float contact, float bounce) {
        var grip=new Matrix4f(floor).mul(p.last().pose());
        float across=(float)Math.hypot(grip.m11(),grip.m21());
        if (across<.0001f) return;
        float y=grip.m11()/across, z=grip.m21()/across;
        float pitch=(float)Math.atan2(grip.m01(),across);
        float height=grip.m31()-.14f;
        float min=ForgeJoints.bladeFloor(height,y,z);
        float max=-ForgeJoints.limit(height,12,-2.4f*(Math.abs(y)+Math.abs(z)));
        float target=Mth.lerp(contact,Math.clamp(pitch,min,max),min)+.145f*bounce;
        p.mulPose(new Quaternionf().rotationAxis(Math.min(max,target)-pitch,0,-z,y));
    }

    private static void pressHead(PoseStack p, MachineAnimation.Output out, Matrix4f floor,
                                  float travel, float contact, float bounce) {
        var head=new Matrix4f(floor).mul(p.last().pose());
        if (contact>0) {
            var align=new Quaternionf().rotationTo(0,1,0,head.m01(),head.m11(),head.m21());
            var rotation=new Quaternionf().slerp(align,contact);
            p.mulPose(rotation);
            head.rotate(rotation);
        }
        float base=head.m31()-Math.max(18*head.m11(),-head.m11())
                -7*(Math.abs(head.m01())+Math.abs(head.m21()))-.14f;
        if (head.m11()>.1f) {
            float stop=base/head.m11();
            // Do not extend towards a distant intersection while the striking
            // face is still swinging through horizontal during a leap.
            float seat=contact*Curve.ease(head.m11(),.48f,.98f);
            travel=Math.min(stop,Mth.lerp(seat,travel,Math.min(13,stop))-3.15f*bounce);
        }
        if (travel>0) {
            p.pushPose();
            p.scale(1,travel+1,1);
            out.part(PRESS_ROD,p);
            p.popPose();
        }
        p.translate(0,-travel,0);
        out.part(PRESS_HEAD,p);
    }

    private static void launcher(PoseStack p, MachineAnimation.Output out, float open) {
        for (int i=0;i<2;i++) {
            p.pushPose();
            if (i==1) p.mulPose(Axis.YP.rotation(Mth.PI));
            if (open>0) {
                p.pushPose();
                p.translate(0,5*(1-open),0);
                out.part(GUIDE,p);
                p.popPose();
            }
            p.translate(0,2.8*open,5.75*open);
            p.mulPose(Axis.XP.rotation(-.18f*open));
            out.part(WRIST_JAW,p);
            p.popPose();
        }
    }

    static void pose(ForgeGolem mob, float partial, PoseStack p, MachineAnimation.Output out) {
        pose(mob,partial,p,out,null);
    }

    static void pose(ForgeGolem mob, float partial, PoseStack p, MachineAnimation.Output out, MultiBufferSource buffers) {
        if (mob.isAlive() && drawsParts(out, buffers)) ForgeMissile.render(mob,partial,p,out);
        var pos=mob.getPosition(partial);
        var input=new Frame(mob.move(),mob.outgoing(),mob.cutAt(),mob.elapsed(partial),mob.tickCount+partial,
                mob.isAlive() ? 0 : mob.deathTime+partial,mob.wakeAge(partial),mob.driveAge(partial),mob.phase(),
                mob.walkAnimation.position(partial),mob.walkAnimation.speed(partial),mob.recoil(partial),
                mob.hurtTime-partial,mob.facing(partial),mob.stride(),mob.interrupts(),mob.seekerAge(partial),
                pos.x,pos.z,(float)(pos.y-CrownStone.FLOOR_CENTER.getY()));
        var body=BossPlayback.of(mob,JOINTS,2);
        synchronized (body) {
            pose(input,body,p,out,buffers);
        }
    }

    private static boolean drawsParts(MachineAnimation.Output out, MultiBufferSource buffers) {
        return buffers == null || out instanceof MachineAnimation.Direct || out instanceof ForgeBatch;
    }

    static final int JOINTS=9;
    record Frame(WardenMove move,WardenMove outgoing,int cutAt,float elapsed,float clock,
                 float death,float wake,float driveAge,int phase,float walk,float speed,float recoil,
                 float hurt,float facing,float stride,int interrupts,float seekerAge,double x,double z,float altitude) {}

    static void pose(Frame input,BodyMotion body,PoseStack p,MachineAnimation.Output out,MultiBufferSource buffers) {
        var move=input.move;
        boolean dying=input.death>0;
        float death=input.death,wake=input.wake;
        float stand=Curve.ease(wake,13,39);
        float kneel=Math.max(1-stand,Curve.ease(death,2,12));
        float power=1-Curve.ease(death,0,7);
        float t=input.elapsed,clock=input.clock;
        // Preserve the interrupted pose. Brake it over three ticks so the
        // outgoing action cannot start another swing during a phase change.
        boolean carry=input.outgoing!=IDLE && t<10;
        var attack=carry ? input.outgoing : move;
        float mix=(carry ? 1-RigMotion.weight(t,0,10) : 1)*power;
        float coast=Math.min(t,3);
        if (move.exposed() || move.transforming() || move==FLASH && attack==RUSH)
            coast=coast*(1-coast/6);
        else coast=t;
        float at=carry ? input.cutAt+coast : t;
        float airborne=attack.airborne(at)*mix;
        float jump=attack==VAULT ? JUMP.at(at)*mix : 0;
        float contact=VAULT.combo.beats().getFirst().cue().window().offset(at);
        float hammer=attack==VAULT ? HAMMER.at(contact)*mix : 0;
        float plunge=attack==VAULT ? PLUNGE.at(contact)*mix : 0;
        float settle=attack==VAULT ? LAND.at(contact)*mix : 0;
        float apron=attack==VAULT ? RigMotion.follow(LAND,contact,1.35f,.19f)*mix : 0;
        float hem=attack==VAULT ? RigMotion.follow(LAND,contact,2.55f,.27f)*mix : 0;
        float hop=attack.disengages() ? RETREAT.at(at)*mix : 0;
        float rise=attack.rising() ? Curve.hold(at,0,9,11,16)*mix : 0;
        float rip=attack.rising() ? Curve.hold(at,10,15,17,24)*mix : 0;
        float unlock=move.transforming() ? 1-Curve.ease(t,move.duration()-17,move.duration()-1) : 0;
        float planted=LOCK.at(t)*unlock;
        float deploy=Curve.ease(t,5,16)*unlock;
        float kick=0;
        if (move.transforming()) {
            for (var beat:move.combo.beats()) kick+=KICK.at(t-beat.cue().impact()+ForgeSalvo.FUSE+ForgeSalvo.FLIGHT);
        }
        float walk = input.speed*(move==IDLE ? 1 : 1-Curve.ease(at,0,5));
        float cycle = input.walk*.74f;
        float stridePhase = Mth.sin(cycle);
        // Lead with the hips just before the swinging boot leaves the floor.
        float support = -walk*Mth.sin(cycle+.31f);
        float footfall = walk*stridePhase*stridePhase;
        float clothPhase = Mth.sin(cycle-.43f);
        float clothSwing = walk*clothPhase;
        float breath = Mth.sin(clock*.125f)*stand;
        float shift = attack.sidestep()*Curve.hold(at,0,4,7,12)*mix;
        float vent = move.exposed() ? move.ventPose(t) : attack.ventPose(at)*mix;
        float seal = move==UNSEAL ? UNFOLD.at(t) : input.phase>0 ? 1 : 0;
        float drive = move==OVERDRIVE ? UNFOLD.at(t) : input.phase>1 ? 1 : 0;
        float fill = attack==INFUSE ? Curve.hold(at,0,IGNITION-8,IGNITION,INFUSE.duration()-1)*mix : 0;
        float draw = mix*switch (attack) {
            case DRAW -> LIFT.at(at);
            case DELAY -> 1-Curve.ease(at,0,15);
            case CHASE -> 1-Curve.ease(at,0,8);
            default -> 0;
        };
        float dip = attack==DELAY ? DIP.at(at)*mix : 0;
        float back = move==BACKDRAFT ? VENTS.at(t) : attack==BACKDRAFT ? VENTS.at(at)*mix : 0;
        float spread = attack==ECLIPSE ? SPREAD.at(at)*mix : 0;
        float crush = attack==ECLIPSE ? CRUSH.at(at)*mix : 0;
        float clap = attack==ECLIPSE ? Curve.hold(at,50,56,58,72)*mix : 0;
        float open = Math.max(deploy,Math.max(vent,Math.max(fill,seal*.63f)));
        float boost=attack.boost(at)*mix;
        float rush = attack.rushing() ? Curve.hold(at,0,4,10,18)*mix : 0;
        float glide = attack.rushing() ? Curve.hold(at,2,7,10,16)*mix : 0;
        float brake = attack.rushing() ? Curve.hold(at,10,14,15,20)*mix : 0;
        float age = input.driveAge;
        float accelerate = Math.min(age,40);
        // Integrate the gear's first revolution so it joins the running clock at full speed.
        float ramp=Math.clamp(wake-9,0,24);
        float spin = .055f*(ramp*ramp/48+Math.max(0,wake-33)) + .15f*(accelerate*accelerate/80 + Math.max(0,age-40));
        float flow = move==INFUSE ? (t%20)/20 : input.phase>0 ? (clock%42)/42 : -1;
        if (dying) flow=-1;
        float guard = attack==GUARD ? Curve.hold(at,0,9,35,42)*mix : 0;
        float recoil = move.exposed() ? Curve.hold(t,0,3,4,13) : attack.exposed() ? Curve.hold(at,0,3,4,13)*mix : 0;
        float deflect = input.recoil*power;
        recoil += .85f*deflect;
        var beatInHand = attack.combo.active(at);
        float gather = beatInHand == null ? 0 : attack.gather(beatInHand, at)*mix;
        float hit = Curve.hold(input.hurt,0,5,7,10);
        float press=0, drop=0, shoot=0, recoilShot=0;
        float headContact=0, headBounce=0, bladeContact=0, bladeBounce=0;
        boolean incomingPress=!dying && (move==PRESS || move==REHEAT);
        var offhand=incomingPress ? move : attack;
        float handTime=incomingPress ? t : at;
        float handWeight=incomingPress ? 1 : mix;
        for (var beat : offhand.combo.beats()) {
            var cue=beat.cue();
            float offset=handTime-cue.impact();
            if (offhand.slam(beat) && beat.kind()!=Edge.LINE) {
                headContact+=(offhand==VAULT ? Curve.hold(offset,-2,0,7,13)
                        : Curve.hold(offset,-4,0,4,10))*handWeight;
                headBounce+=ForgeJoints.rebound(offset)*handWeight;
            }
            if (offhand==PRESS || offhand==REHEAT) {
                press=Math.max(press,piston(cue,handTime)*handWeight);
                drop=Math.max(drop,Curve.hold(offset,-4,0,5,14)*handWeight);
                settle+=SETTLE.at(offset)*handWeight;
            } else if (beat.kind()==Edge.BOLT) {
                shoot=wind(cue,handTime)*(1-Curve.ease(offset,0,10))*handWeight;
                recoilShot=Curve.hold(offset,0,2,2,10)*handWeight;
                settle-=.7f*SETTLE.at(offset)*handWeight;
            }
        }

        float low=0, lift=0, turn=0, slam=0, follow=0, plant=0;
        float coil=0, extend=0, transfer=0, reach=0, shoulderLead=0, handLag=0;
        float hipTurn=0, heel=0, lag=0, brace=0, thrust=0;
        float bladeYaw=0, bladePitch=0, control=0;
        if (attack.usesBlade()) {
            var swing=attack.sequence(at);
            control=swing.weight()*mix;
            bladeYaw=swing.yaw();
            bladePitch=swing.pitch();
            turn=swing.torso()*control;
            lift=Math.max(0,bladePitch)*control*.84f;
            for (var beat : attack.combo.beats()) {
                var cue=beat.cue();
                float offset=at-cue.impact();
                if (at<cue.warning() || offset>=16) continue;
                settle+=SETTLE.at(offset)*mix;
                float sign=attack.swings(beat) ? direction(cue) : 1;
                float load=wind(cue,at)*(1-Curve.ease(offset,-5,0))*mix;
                float push=DRIVE.at(offset)*mix;
                float release=FOLLOW.at(offset)*mix;
                shoulderLead+=sign*(DRIVE.at(offset+1.25f)-FOLLOW.at(offset+.6f)) * mix;
                handLag+=sign*(DRIVE.at(offset-.65f)-FOLLOW.at(offset-1.35f))*mix;
                coil=Math.max(coil,load);
                extend=Math.max(extend,push);
                follow=Math.max(follow,release);
                plant=Math.max(plant,PLANT.at(offset)*mix);
                hipTurn+=sign*HIP_TURN.at(offset)*mix;
                heel+=sign*HEEL.at(offset)*mix;
                lag+=sign*LAG.at(offset)*mix;
                transfer+=sign*(load-release);
                reach+=sign*(.61f*load-.92f*FOLLOW.at(offset+1.2f)*mix);
                if (beat.kind()==Edge.LOW_EDGE) low=Curve.hold(offset,Math.max(-22,cue.warning()-cue.impact()),-7,2,12)*mix;
                if (beat.kind()==Edge.LINE) {
                    slam=Curve.hold(offset,-3,1,3,12)*mix;
                    bladeContact=Curve.hold(offset,-1.6f,0,4,9)*mix;
                    bladeBounce=ForgeJoints.rebound(offset)*mix;
                }
                if (beat.kind()==Edge.THRUST) {
                    brace=BRACE.at(offset)*mix;
                    thrust=push;
                }
            }
        }
        if (draw>0) {
            control=attack==DRAW ? draw : mix;
            bladeYaw=Mth.lerp(draw,bladeYaw,-.31f);
            bladePitch=Mth.lerp(draw,bladePitch,.87f);
            turn=Mth.lerp(draw,turn,.55f*draw);
            lift=Mth.lerp(draw,lift,.69f);
        }
        // Faux start: let the elbow give under the load. Neither heel commits
        // until the true release, so this can be read from inside melee range.
        bladePitch-=.54f*dip;
        bladeYaw+=.47f*dip;
        lift-=.44f*dip;
        turn+=.48f*dip;
        float flash=0, flick=0, flashAge=0, broken=0;
        if (!dying && (move==FLASH || attack==FLASH)) {
            var cue=FLASH.combo.beats().getFirst().cue();
            broken=move==FLASH ? 0 : t;
            flashAge=move==FLASH ? t : input.cutAt;
            float offset=flashAge-cue.impact();
            flash=Curve.hold(offset,-cue.impact(),-4,3,15)*(1-Curve.ease(broken,0,7));
            flick=sweep(cue,flashAge+.51f);
            turn=Mth.lerp(flash,turn,-.64f+1.45f*flick);
            transfer=Mth.lerp(flash,transfer,-.71f+1.38f*sweep(cue,flashAge+1.46f));
            hipTurn-=HIP_TURN.at(offset)*flash;
            lag-=LAG.at(offset)*flash;
            plant=Math.max(plant,PLANT.at(offset)*flash);
            extend=Math.max(extend,DRIVE.at(offset)*flash);
        }
        float active=Math.max(Math.max(control,flash),Math.max(Math.max(press,drop),Math.max(shoot,spread)));
        active=Math.max(active,Math.max(deploy,Math.max(hammer,plunge)));
        turn+=-.63f*drop+.4f*press+.60f*shoot-.28f*recoilShot+.5f*back-.74f*hammer+.71f*plunge;
        float spinAt=attack==LOW ? 22 : 63;
        float spinWeight=attack==FLURRY || attack==LOW ? mix : 0;
        float finish=-Mth.TWO_PI*Curve.ease(at,spinAt-13,spinAt-4)*spinWeight;
        // A parry in the second half of a revolution settles into the nearest
        // neutral pose, without rewinding the whole turn through the player.
        if (carry && (attack==FLURRY || attack==LOW) && input.cutAt>=spinAt) finish=-Mth.TWO_PI;
        turn+=finish*(1-control);
        float pivot=-Mth.TWO_PI*Curve.ease(at,spinAt-9,spinAt+9)*spinWeight;
        if (carry && (attack==FLURRY || attack==LOW) && input.cutAt>=spinAt) pivot-=Mth.TWO_PI*(1-mix);
        float pivotStep=Curve.hold(at,spinAt-11,spinAt-6,spinAt+5,spinAt+10)*spinWeight;
        float idle = 1-Math.max(active,Math.max(vent,Math.abs(shift)));
        float sway = idle*Mth.sin(clock*.081f)*stand;
        float weightX = 1.03f*sway + 3.44f*transfer + 2.3f*shift + 1.48f*support - 2.8f*drop + 1.9f*hipTurn;
        float weightZ = -3.34f*coil + 4.45f*extend + 1.22f*follow - 3.22f*recoilShot - 1.5f*recoil
                - 1.6f*draw + 2.61f*clap - 1.6f*press - 1.35f*dip + 3.4f*thrust;
        weightX+=2.4f*hammer-3.7f*plunge+1.8f*rise-1.5f*rip;
        weightZ+=4.6f*plunge-2.2f*hammer+1.6f*rise-3.3f*rip-1.4f*kick;
        weightZ+=2.6f*boost-1.9f*brake;
        weightZ-=1.48f*gather+.95f*deflect;
        float sink = 1.65f-.39f*breath + 2.08f*coil + 2.13f*plant + 3.6f*follow + 2.5f*brake + 2.8f*brace
                + Math.max(vent*4,Math.max(low*3,drop*5)) + 2.2f*Math.abs(shift)
                + 1.36f*footfall + rush*2.5f - .72f*glide
                + 4.1f*clap + 2.44f*spread + 2.4f*back + 2*shoot + 2.25f*dip;
        sink+=1.52f*gather+1.36f*deflect;
        sink=Math.max(.6f,sink+5.9f*jump+2.4f*hop+2.35f*rise-2.5f*rip+5.2f*planted+2.4f*kick+.81f*settle);
        sink=Mth.lerp(kneel,sink,13.5f+1.4f*Curve.hold(death,8,12,12,16));
        float bank = .047f*sway - .21f*transfer - .23f*shift + .24f*drop - .09f*support -.15f*press+.14f*shoot;
        bank=bank*(1-shoot)+.24f*rise-.24f*rip-.28f*hammer+.24f*plunge;
        bank+=.14f*deflect-.11f*gather;
        p.pushPose();
        p.mulPose(Axis.YP.rotation(input.facing));
        p.scale(.0625f,.0625f,.0625f);
        // Cancel the camera or Flywheel origin before measuring any height.
        var floor=new Matrix4f(p.last().pose()).invert();
        float altitude=input.altitude;
        floor.m31(floor.m31()+16*Math.clamp(altitude,0,2.5f));
        body.begin(move,clock,move==FLASH ? 2.8f : 4.4f,input.x,input.z,input.facing+pivot,1f/16);
        BodyMotion.Foot left=null,right=null;
        for (int side : new int[]{-1,1}) {
            var stride=BodyMotion.stride(cycle/Mth.TWO_PI+(side<0 ? 0 : .5f),.55f,33.96f);
            float walking=Curve.ease(walk,0,.4f);
            float turnLift=Math.max(0,side*Mth.sin(2*pivot));
            float raised=4.2f*walking*stride.lift()+glide*(side<0 ? 4.8f : 1.6f)
                    +5.2f*pivotStep*turnLift*turnLift;
            float across=side*(7.83f+2.64f*planted+1.2f*plunge);
            float forward=side*(2.65f+5*glide+1.6f*brake)+stride.forward()*walking;
            raised+=Math.min(1,airborne)*(side<0 ? 6.5f : 2.4f);
            forward-=side*airborne*3.13f;
            var step=ForgeJoints.step(attack,at,input.stride,side);
            across+=step.x()*mix;
            forward+=step.z()*mix+side*(6.3f*brace+9*kneel);
            raised+=step.lift()*mix;
            if (attack.sidestep()!=0) {
                float progress=stepFoot(at,side==attack.sidestep());
                across+=16*(2*progress*attack.sidestep()-attack.lateral(at))*mix;
                raised+=4.82f*Mth.sin(Mth.PI*progress)*mix;
            }
            float pitch=step.pitch()*mix+.32f*Math.max(0,-side*heel)+.15f*airborne
                    -.023f*walking*stride.forward()*stride.lift()+.19f*glide;
            float yaw=.14f*side+.2f*hipTurn+.16f*pivotStep*side;
            // Place the boot ahead of the turn, so the belt can pass over a fixed
            // sole. The last half-step squares up the trailing boot on recovery.
            float turning=spinWeight*Curve.hold(at,spinAt-9,spinAt-5,spinAt+10,spinAt+14);
            float advance=-.60f*turning*Mth.cos(2*pivot)*side;
            if (side>0) advance*=1-Curve.ease(at,spinAt+4,spinAt+8);
            if (side<0) raised+=2.6f*spinWeight*Curve.hold(at,spinAt+8,spinAt+10,spinAt+10,spinAt+14);
            float footX=across*Mth.cos(advance)+forward*Mth.sin(advance);
            float footZ=forward*Mth.cos(advance)-across*Mth.sin(advance);
            var foot=body.foot(side<0 ? 0 : 1,footX,raised,footZ,yaw+advance,pitch,
                    airborne>0 || kneel>.01f,15+9*turning);
            if (side<0) left=foot; else right=foot;
        }
        var balance=body.support();
        float supportX=balance.x()*Mth.cos(pivot)+balance.z()*Mth.sin(pivot);
        float supportZ=balance.z()*Mth.cos(pivot)-balance.x()*Mth.sin(pivot);
        // A wide crossing step can span nearly three blocks. Do not snap the
        // frame between both boots as their support weights exchange.
        supportX=7*(float)Math.tanh(supportX/9);
        supportZ=6*(float)Math.tanh(supportZ/8);
        float transferWeight=1-.82f*Math.abs(shift)-.65f*pivotStep;
        supportX*=transferWeight;
        supportZ*=transferWeight;
        weightX+=.32f*supportX;
        weightZ+=.21f*supportZ;
        bank-=.012f*supportX;
        // Transfer the load through the planted leg. Let the upper frame overshoot the belt.
        sink+=.72f*Math.abs(left.load()-right.load())+.65f*headBounce;
        float beltYaw=.36f*Mth.sin(turn)+hipTurn+.105f*shoulderLead;
        float beltBank=.33f*bank;
        float lean = .13f+.031f*breath+.48f*vent+.26f*low-.2f*lift+.19f*slam-.25f*recoil-.065f*hit
                +.45f*back+.37f*drop+.33f*rush+.23f*extend-.23f*recoilShot+.1f*Math.abs(shift)
                +.23f*follow+.38f*clap-.19f*crush-.2f*fill+.13f*dip+.18f*thrust;
        lean=lean*(1-shoot)+.29f*rise-.38f*rip+.53f*plunge-.35f*hammer+.19f*hop+.29f*planted-.25f*deploy+.2f*kick;
        lean+=.084f*settle-.097f*(bladeBounce+headBounce);
        lean+=.14f*boost-.17f*brake+.48f*kneel;
        var root=body.joint(0,weightX,sink,weightZ,lean,bank,-turn);
        weightX=root.x(); sink=root.y(); weightZ=root.z();
        lean=root.rotation().x(); bank=root.rotation().y(); turn=-root.rotation().z();
        var belt=body.joint(1,0,0,0,0,beltBank,-beltYaw).rotation();
        beltYaw=-belt.z(); beltBank=belt.y();
        float groundX=weightX*Mth.cos(pivot)-weightZ*Mth.sin(pivot);
        float groundZ=weightX*Mth.sin(pivot)+weightZ*Mth.cos(pivot);
        for (int side : new int[]{-1,1}) {
            var f=side<0 ? left : right;
            sink=Math.max(sink,ForgeJoints.minimumSink(side,beltYaw,beltBank,f,groundX,groundZ));
        }
        p.translate(weightX,30-sink,weightZ);
        p.mulPose(Axis.YP.rotation(pivot));
        for (int side : new int[]{-1,1}) {
            var f=side<0 ? left : right;
            var ankle=ForgeJoints.roll(f.pitch());
            var joint=ForgeJoints.solve(side,beltYaw,beltBank,f.x()-groundX+ankle.forward()*Mth.sin(f.yaw()),
                    sink+f.lift()+ankle.height()-30,f.z()-groundZ+ankle.forward()*Mth.cos(f.yaw()));
            if (out instanceof LegOutput legs) legs.leg(p,side,joint,f.yaw(),f.pitch());
            else leg(p,out,side,joint,f.yaw(),f.pitch());
        }
        // Pelvis drives the cut. The woven apron hangs from it, independently
        // of the upper frame, and swings through after the body has stopped.
        p.pushPose();
        p.mulPose(Axis.YP.rotation(beltYaw));
        p.mulPose(Axis.ZP.rotation(beltBank));
        out.part(HIPS,p);
        p.translate(0,-2,6.6);
        var cloth=body.joint(2,0,0,0,-.15f-clothSwing*clothPhase*.41f-.55f*follow-.32f*vent-.42f*rush
                -.1f*breath-.36f*airborne-.43f*plunge-.11f*apron,0,.18f*transfer+.26f*lag+.34f*shift-.13f*glide+.08f*clothSwing).rotation();
        p.mulPose(Axis.XP.rotation(cloth.x()));
        p.mulPose(Axis.ZP.rotation(cloth.z()));
        out.part(APRON,p);
        p.translate(0,-9,0);
        p.mulPose(Axis.XP.rotation(-.27f*hem+.21f*lag-.21f*airborne-.18f*kick));
        p.mulPose(Axis.ZP.rotation(.29f*lag-.19f*hipTurn+.11f*brake+.12f*walk*Mth.sin(cycle-.87f)));
        p.translate(0,9,0);
        out.part(SKIRT,p);
        p.popPose();
        thruster(p,out,buffers,at,boost,drive,attack==VAULT);
        p.mulPose(Axis.YP.rotation(turn-pivot));
        p.mulPose(Axis.ZP.rotation(bank));
        p.mulPose(Axis.XP.rotation(lean));
        out.part(FRAME,p);
        p.pushPose();
        p.translate(1.8,14.7,7.5);
        out.part(MANIFOLD,p);
        pulse(p,out,flow,0,.19f,0,0,2,13,0,0);
        p.popPose();
        p.pushPose();
        p.translate(0,16.6,0);
        p.mulPose(Axis.YP.rotation(.11f*reach+.22f*lag));
        p.mulPose(Axis.XP.rotation(-.14f*settle-.13f*kick+.09f*(bladeBounce+headBounce)));
        p.mulPose(Axis.ZP.rotation(.08f+.15f*transfer+.07f*breath+.052f*clothSwing));
        out.part(MANTLE,p);
        p.popPose();
        p.pushPose();
        var head=body.joint(3,0,25.1f-.91f*settle-2*kneel,2.9f+.45f*settle,
                .09f+.26f*vent-.34f*fill+.07f*follow-.18f*recoil-.75f*lean+.14f*plant+.4f*planted-.58f*deploy+.16f*kick,
                -.66f*bank,.94f*Mth.sin(turn)+.27f*shift+.13f*sway+.17f*transfer-.52f*back+.25f*hipTurn+.34f*lag);
        p.translate(head.x(),head.y(),head.z());
        p.mulPose(Axis.XP.rotation(.49f*kneel-.28f*Curve.hold(wake,10,20,24,39)));
        p.mulPose(Axis.YP.rotation(-head.rotation().z()));
        p.mulPose(Axis.ZP.rotation(head.rotation().y()));
        p.mulPose(Axis.XP.rotation(head.rotation().x()));
        out.part(MASK,p);
        float gaze=Curve.ease(wake,8,14)*power;
        if (gaze>0) {
            p.pushPose();
            p.scale(gaze,1,1);
            out.part(EYES,p);
            p.popPose();
        }
        if (drive>0) {
            p.translate(0,5.4-4.24*drive,5.5+2.38*drive);
            out.part(VISOR,p);
        }
        p.popPose();
        p.pushPose();
        p.translate(0,10,9);
        float ignition=Curve.ease(wake,2,14)*power;
        if (ignition>0) {
            p.scale(1,ignition*(1+fill*(.45f-.14f*input.interrupts)),1);
            out.part(CORE,p);
        }
        p.popPose();
        for (int side : new int[]{-1,1}) {
            float pod=side<0 ? Curve.hold(input.seekerAge,0,7,10,16) : 0;
            ForgeMissile.rack(p,out,side,Math.max(deploy,pod),kick);
            if (drive>0 || vent>0 || back>0 || spread>0 || fill>0 || deploy>0) {
                float flare = Math.max(deploy,Math.max(Math.max(spread,fill),Math.max(back,Math.max(drive,vent))));
                for (int i=0;i<3;i++) {
                    p.pushPose();
                    p.translate(side*(7+i*2),16,-6.8);
                    p.mulPose(Axis.ZP.rotation(-side*flare*(.31f+i*.38f+.53f*back+.42f*spread)));
                    p.scale(1,flare*(1.3f-i*.14f),1);
                    out.part(FIN,p);
                    p.popPose();
                }
            }
            p.pushPose();
            p.translate(side*(5.26+open*3.56+shoot*1.9),9.3,9.95);
            p.mulPose(Axis.YP.rotation(side*open*.86f));
            out.part(SHUTTER,p);
            p.popPose();
            p.pushPose();
            p.translate(side*9,16+drive*5+(1.3f+.48f*drive)*Mth.sin(spin*2+side)+5*plant+6*guard+7*fill,-8.6);
            out.part(RAM,p);
            p.popPose();
            p.pushPose();

            float armYaw = side>0 ? reach+.19f*shift-.41f*guard : .26f*transfer+.42f*shoot+.6f*guard;
            float roll = side*(.19f+.19f*active+.24f*recoil+.05f*breath+1.02f*spread+.34f*fill+.31f*back)
                    -.5f*guard+.19f*shoot-.18f*shift;
            float pump = .37f*walk*Mth.sin(cycle-.18f)+.15f*glide;
            float shoulder = side>0 ? -.16f-.28f*active-.73f*lift+.2f*low+.24f*vent
                    +.48f*coil-.72f*extend-.26f*follow+.29f*rush+.04f*sway+pump-1.82f*crush-.79f*clap
                    : -.22f-.72f*fill-pump-.82f*guard+.18f*follow-1.8f*press-.64f*drop
                    -.48f*coil+.65f*extend-1.03f*shoot+.45f*recoilShot-.32f*shift-1.96f*crush-.72f*clap;
            float elbow = side>0 ? -.36f-.86f*coil+.24f*extend-.24f*Math.abs(shift)-.42f*guard
                    : -.39f-.76f*guard-.52f*press+.3f*shoot-.18f*active+.07f*breath;
            if (side>0) {
                // Draw the elbow in at the hip, then straighten through the planted foot.
                shoulder+=.32f*brace-.29f*thrust;
                elbow-=.25f*follow+.38f*brace-.44f*thrust;
                armYaw=Mth.lerp(thrust,armYaw,-.38f);
                roll-=.24f*thrust;
                armYaw-=.22f*shoulderLead;
                shoulder-=.17f*shoulderLead;
                elbow+=.19f*handLag;
                shoulder+=.61f*rise-.86f*rip+.86f*hammer-.74f*plunge+.28f*planted;
                elbow+=.61f*rise-.48f*rip+.26f*hammer;
                elbow-=.44f*gather;
                shoulder+=.25f*gather+.23f*deflect;
            } else {
                shoulder+=.23f*lag+.56f*thrust;
                roll-=.32f*brace+.24f*Math.abs(hipTurn);
                armYaw=Mth.lerp(flash,armYaw,-.49f+.94f*flick);
                roll=Mth.lerp(flash,roll,-.62f+.62f*flick);
                shoulder=Mth.lerp(flash,shoulder,-.37f-.84f*flick);
                elbow=Mth.lerp(flash,elbow,-1.04f+.87f*flick);
                float aim=shoot*(1-.62f*recoilShot);
                armYaw=Mth.lerp(aim,armYaw,-.14f);
                roll=Mth.lerp(aim,roll,0);
                shoulder=Mth.lerp(aim,shoulder,-1.17f);
                elbow=Mth.lerp(aim,elbow,-.2f);
                shoulder-=2.21f*hammer+.32f*plunge+.95f*deploy;
                elbow+=.52f*plunge-.33f*hammer;
            }
            roll+=side*(.6f*deploy-.15f*kick+.21f*hammer);
            shoulder-=.24f*Curve.hold(wake,17,29,31,45);
            elbow-=.38f*Curve.hold(wake,22,34,37,49);
            float rebound=side>0 ? bladeBounce : headBounce;
            shoulder+=.1f*settle-.12f*rebound;
            elbow-=.16f*settle+.21f*rebound;
            // Ease into the mechanical stop without a hard change in speed.
            if (elbow>-.25f) elbow=-.045f-.205f*(float)Math.exp(-(elbow+.25f)/.205f);
            elbow=Math.max(-2.27f,elbow);
            // The rig applies X, Z, Y. Map this to the mixer's right-handed X, Z, -Y basis.
            var upper=body.joint(side<0 ? 4 : 5,side*16,(side<0 ? 15.5f : 13)+side*(2*coil-2.2f*extend)+3*crush-.92f*settle,
                    side*(2.4f*shoulderLead-1.6f*transfer)+.86f*settle,shoulder,roll,-armYaw);
            shoulder=upper.rotation().x(); roll=upper.rotation().y(); armYaw=-upper.rotation().z();
            elbow=body.joint(side<0 ? 6 : 7,0,0,0,elbow,0,0).rotation().x();
            p.translate(upper.x(),upper.y(),upper.z());
            p.mulPose(Axis.YP.rotation(armYaw));
            p.mulPose(Axis.ZP.rotation(roll));
            p.mulPose(Axis.XP.rotation(shoulder));
            // Take up excess travel at the shoulder before emitting any meshes.
            var socket=new Matrix4f(floor).mul(p.last().pose());
            float hingeY=socket.m31()-12*socket.m11();
            float lowerUp=socket.m11()*Mth.cos(elbow)+socket.m21()*Mth.sin(elbow);
            float liftArm=side>0 ? 8+14*lowerUp-hingeY : 18.5f-hingeY;
            if (liftArm>0) p.translate(liftArm*socket.m01(),liftArm*socket.m11(),liftArm*socket.m21());
            out.part(SHOULDER,p);
            if (seal>0) {
                p.pushPose();
                if (side<0) p.mulPose(Axis.YP.rotation(Mth.PI));
                p.translate(1,3.2+4.65*seal,0);
                p.mulPose(Axis.ZP.rotation(-1.35f+1.56f*seal+.41f*drive-.13f*kick));
                p.scale(.55f+.45f*seal+.26f*drive,1,1);
                out.part(PAULDRON,p);
                p.popPose();
            }
            if (side>0) pulse(p,out,flow,.19f,.32f,0,-4,4.5f,0,-6,0);
            p.pushPose();
            if (side<0) {
                p.translate(0,1.8,0);
                out.part(SLEEVE,p);
            } else {
                p.translate(0,1,7.8);
                wheel(p,out,side*spin,.43f);
            }
            p.popPose();
            p.translate(0,-12,0);
            elbowLink(p,out,side,elbow);
            p.mulPose(Axis.XP.rotation(elbow));
            pin(p,out,side,side<0 ? 5.7f : 4.6f,1);
            if (side<0) {
                float flight=!dying && move.handShot() ? t-move.combo.beats().getFirst().cue().impact() : -20;
                float port=Curve.hold(flight,-10,-5,2,9);
                if (port>0) {
                    var arm=new Matrix4f(floor).mul(p.last().pose());
                    var align=arm.getNormalizedRotation(new Quaternionf()).conjugate();
                    align.mul(new Quaternionf().rotationTo(0,0,1,-arm.m30(),33.6f-arm.m31(),
                            (float)boltFront(0)*16-arm.m32())).rotateX(-Mth.HALF_PI);
                    p.mulPose(new Quaternionf().slerp(align,port));
                }
                pressHead(p,out,floor,1.2f+5*drop+5.4f*plunge,headContact,headBounce);
                launcher(p,out,port);
                if (move.handShot() && drawsParts(out, buffers))
                    ForgeMissile.load(p,out,move,flight,floor);
                if (flash>0 && (buffers!=null || out instanceof ForgePose)) {
                    p.translate(0,-14,0);
                    p.mulPose(new Matrix4f(floor).mul(p.last().pose()).getNormalizedRotation(new Quaternionf()).conjugate());
                    if (out instanceof ForgePose stream) stream.blade(p,flashAge,broken);
                    else flashBlade(p,buffers,flashAge,broken);
                }
            } else out.part(BRACER,p);
            if (side>0) {
                pulse(p,out,flow,.32f,.5f,0,-2,5.45f,0,-7,0);
                p.translate(0,-14,0);
                // Cancel the shoulder and trunk at full extension. Blend the
                // unwrapped angles so a rear cut cannot flip at the quaternion seam.
                float home = -.41f+.095f*sway+.43f*shift+.63f*hammer-.4f*plunge-.27f*deploy;
                float restPitch = -.07f+.4f*fill-.25f*vent-.26f*shift+.06f*breath+.39f*deploy-.24f*hammer+.11f*lag;
                var wrist = new Quaternionf().rotationX((-shoulder-elbow)*control)
                        .rotateZ(-roll*control).rotateY(-armYaw*control)
                        .rotateX(-lean*control).rotateZ(-bank*control)
                        .rotateY(Mth.lerp(control,home+finish,bladeYaw)-turn)
                        .rotateZ(Mth.lerp(control,restPitch,bladePitch))
                        .rotateX(.38f*handLag-.23f*transfer+.14f*lag-.16f*settle);
                var angles=wrist.getEulerAnglesZYX(new org.joml.Vector3f());
                var grip=body.joint(8,0,0,0,angles.x,angles.y,angles.z).rotation();
                p.mulPose(wrist.rotationZYX(grip.z(),grip.y(),grip.x()));
                seatBlade(p,floor,bladeContact,bladeBounce);
                out.part(GRIP,p);
                out.part(BLADE,p);
                if (seal>0 && !dying) out.part(CHANNEL,p);
                for (int edge : new int[]{-1,1}) {
                    pulse(p,out,flow,.5f,1,10,0,edge*1.8f,23,0,0);
                }
            }
            p.popPose();
        }
        p.translate(0,12,-12);
        wheel(p,out,-spin,1.21f+.32f*drive);
        p.popPose();
    }
}
