package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kansamu.boss.Curve;
import dev.kansamu.fx.minecraft.FxCanvas;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static dev.kansamu.pyrion.PyrionEffects.*;
import static dev.kansamu.pyrion.WardenMove.*;

/** A fixed casting bed. Moving the golem never drags the glowing channels or pressure plate. */
final class ForgeCourtEffects {
    private static final RenderType HEAT = RenderType.entityTranslucentEmissive(
            Pyrion.id("textures/block/fx/filament.png"), false);
    private static final ResourceLocation FLAME = Pyrion.id("block/fx/flame");
    private static final ResourceLocation COAL = Pyrion.id("block/fx/coal");
    private static final int WHITE = 0xfff5d6, COPPER = 0xff7623;
    private static final MachineAnimation.Part RIM = MachineAnimation.Part.boxes(p -> {
        var copper = Pyrion.id("block/forge/copper");
        var steel = Pyrion.id("block/icon_metal");
        p.box(steel,-19,0,-14,19,1,14);
        p.box(steel,-14,0,-19,14,1,19);
        for (int side : new int[]{-1,1}) {
            int end=side*17;
            p.box(copper,-14,1,end-2,14,3,end+2);
            p.box(copper,end-2,1,-14,end+2,3,14);
            p.warm(15).box(Pyrion.id("block/icon_light"),end-1,3,-8,end+1,3.4f,8);
            p.warm(15).box(Pyrion.id("block/icon_light"),-8,3,end-1,8,3.4f,end+1);
        }
    });
    private static final MachineAnimation.Part PLATE = MachineAnimation.Part.boxes(p -> {
        var metal = Pyrion.id("block/forge/rolled_bronze");
        p.warm(14).box(Pyrion.id("block/icon_light"),-13,0,-13,13,1,13);
        for (int i=-2;i<=2;i++) {
            int width=13-Math.abs(i)*2;
            p.box(metal,-width,1,i*5-2,width,2,i*5+2);
        }
    });

    static void draw(ForgeGolem boss, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var move = boss.move();
        boolean vent = move==EXPOSED && boss.outgoing()==INFUSE;
        if (boss.isInvisible() || !boss.isAlive() || !(move.transforming() || move==INFUSE || vent)) return;
        float age = boss.elapsed(partial);
        float power = vent ? 1-Curve.ease(age,1,17) : Curve.hold(age,0,9,move.duration()-13,move.duration());
        if (power<=0) return;
        var center = Vec3.atBottomCenterOf(CrownStone.FLOOR_CENTER);
        var offset = center.subtract(boss.getPosition(partial));
        pose.pushPose();
        pose.translate(offset.x,offset.y,offset.z);
        float progress = move.transforming() ? Curve.ease(age,0,ForgeSalvo.FIRST_LAUNCH)
                : Curve.ease(age,0,IGNITION);
        channels(pose.last(),buffers.getBuffer(HEAT),age,power,progress,vent);
        boolean open = boss.hasValve() && (vent || age<IGNITION);
        var at = Vec3.atBottomCenterOf(boss.valve()).subtract(center);
        float held = Math.clamp((boss.held() + (boss.held()>0 ? partial : 0))/ForgeCourt.HOLD_TICKS,0,1);
        if (open) {
            pose.pushPose();
            pose.translate(at.x,0,at.z);
            pose.scale(1/16f,power/16f,1/16f);
            var output = new MachineAnimation.Direct(buffers,light,OverlayTexture.NO_OVERLAY);
            output.part(RIM,pose);
            pose.translate(0,3.3-2.2*held,0);
            output.part(PLATE,pose);
            pose.popPose();
        }
        var fx = arena(pose,buffers,center);
        if (open) steam(fx,at,age,power,vent,held);
        if (!vent) furnaces(fx,age,power,progress,move);
        pose.popPose();
    }

    // The eight copper runs carry the heat from the rim to the inner ring.
    private static void channels(PoseStack.Pose pose, VertexConsumer out, float age, float power,
                                 float progress, boolean vent) {
        float front = vent ? 6 + age*1.2f : 18 - 12*progress;
        for (int spoke=0;spoke<8;spoke++) {
            float angle = spoke*Mth.PI/4;
            float x = Mth.sin(angle), z = Mth.cos(angle);
            for (int r=6;r<18;r++) {
                float pulse = .5f+.5f*Mth.cos(r*1.15f + age*.39f);
                float heat = vent ? 1-Curve.ease(front,r-1,r+2) : Curve.ease(r-front,-1.8f,.6f);
                if (heat<=0) continue;
                int color = tint(power*heat*(.45f+.46f*pulse),vent ? WHITE : pulse>.88f ? 0xffbb42 : COPPER);
                band(pose,out,x*r,z*r,x*(r+1),z*(r+1),z*.42f,-x*.42f,color);
            }
        }
        for (int radius=6;radius<=18;radius+=12) {
            float heat = radius==18 ? power : power*(vent ? 1-Curve.ease(age,0,6) : Curve.ease(progress,.67f,1));
            if (heat<=0) continue;
            int count = radius*8;
            float step = 2*Mth.PI/count;
            for (int i=0;i<count;i++) {
                float a = step*i;
                float shine = .5f+.5f*Mth.cos(8*a + (radius==18 ? -1 : 1)*age*.36f);
                int color = tint(heat*(.46f+shine*.48f),vent ? WHITE : shine>.8f ? 0xffca57 : COPPER);
                band(pose,out,radius*Mth.sin(a),radius*Mth.cos(a),radius*Mth.sin(a+step),radius*Mth.cos(a+step),
                        .51f*Mth.sin(a+step*.5f),.51f*Mth.cos(a+step*.5f),color);
            }
        }
    }

    private static int tint(float opacity,int rgb) {
        return Math.round(255*opacity)<<24 | rgb;
    }

    private static void band(PoseStack.Pose pose, VertexConsumer out, float x, float z, float endX, float endZ,
                             float dx, float dz, int color) {
        point(pose,out,x-dx,z-dz,0,color);
        point(pose,out,x+dx,z+dz,1,color);
        point(pose,out,endX+dx,endZ+dz,1,color);
        point(pose,out,endX-dx,endZ-dz,0,color);
    }

    private static void point(PoseStack.Pose pose, VertexConsumer out,float x,float z,float v,int color) {
        out.addVertex(pose.pose(),x,.036f,z).setColor(color).setUv(.5f,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,1,0);
    }

    private static void steam(FxCanvas fx,Vec3 at,float age,float power,boolean vent,float held) {
        float height = vent ? 3.4f : 2.1f-1.5f*held;
        fx.draw(GLOW,true,at.x,.37,at.z,4.4f,0,WHITE,power*.8f);
        for (int i=0;i<4;i++) {
            double angle = i*Math.PI/2;
            double x = at.x + Math.sin(angle)*1.04, z = at.z + Math.cos(angle)*1.04;
            fx.light(GLOW,x,.26,z,1.8f,WHITE,power);
            for (int n=0;n<9;n+=fx.stride()) {
                float f = ((age*.074f + n/9f + i*.23f)%1);
                double drift = f*f*(vent ? 1.7 : .48);
                float alpha = power*(1-f);
                fx.light(GLOW,x+drift*Math.sin(angle+f),.24+f*height,z+drift*Math.cos(angle+f),
                        .55f+1.12f*f,0xeefaff,alpha*.87f);
            }
        }
    }

    private static void furnaces(FxCanvas fx,float age,float power,float progress,WardenMove move) {
        float blast = 0;
        if (move==INFUSE) blast = Curve.hold(age,IGNITION-5,IGNITION,IGNITION+2,IGNITION+12);
        else if (age>=ForgeSalvo.FIRST_LAUNCH && age<move.duration()-ForgeSalvo.FLIGHT)
            blast = 1-Curve.ease((age-ForgeSalvo.FIRST_LAUNCH)%ForgeSalvo.PERIOD,0,13);
        for (int i=0;i<8;i++) {
            double angle=i*Math.PI/4;
            double x=18*Math.sin(angle), z=18*Math.cos(angle);
            float lift=(.56f+progress*.66f+blast*2.3f)*power;
            fx.light(GLOW,x,.3,z,3.4f,COPPER,.8f*power);
            fx.light(FLAME,x,lift*.42,z,lift*(1+.12f*Mth.sin(age*.83f+i)),0xff9e36,power);
            for (int j=0;j<13;j+=fx.stride()) {
                float t=(age*.042f+j*.385f+i*.241f)%1;
                double swirl=age*.1+j*2.4;
                fx.light(COAL,x+t*Math.sin(swirl),.1+t*lift*1.7,z+t*Math.cos(swirl),
                        .18f,(j%2==0 ? WHITE : COPPER),power*(1-t));
            }
        }
    }
}
