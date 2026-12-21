package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static dev.kansamu.pyrion.MachineAnimation.Part;
import static dev.kansamu.pyrion.WardenMove.*;

/** Nose at the origin, travelling along +Z. All launchers use the same folded shell. */
final class ForgeMissile {
    private static ResourceLocation finish(String name) { return ResourceLocation.fromNamespaceAndPath(Pyrion.ID,"block/forge/"+name); }
    private static final ResourceLocation IRON=finish("basalt"), COPPER=finish("copper"), SOOT=finish("soot");
    private static final ResourceLocation IVORY=finish("ivory_slip"), STEEL=finish("steel_edge"), GREEN=finish("sage_wrap");
    private static final ResourceLocation EMBER=finish("ember"), HOT=finish("pyrion"), PALE=finish("porcelain");

    private static final Part CASING=Part.boxes(p -> {
        p.box(SOOT,-2.6f,-2.6f,-18,2.6f,2.6f,-4);
        p.box(IRON,-3.5f,-2.55f,-10,3.5f,2.55f,-4);
        p.box(IRON,-2.55f,-3.5f,-10,2.55f,3.5f,-4);
        p.box(IVORY,-2.67f,-2.67f,-4,2.67f,2.67f,-2);
        p.box(COPPER,-1.87f,-1.87f,-2,1.87f,1.87f,-.8f);
        p.warm(14).box(EMBER,-1,-1,-.8f,1,1,0);
        p.box(COPPER,-3.27f,-3.27f,-11.1f,3.27f,3.27f,-9.8f);
        p.warm(12).box(HOT,-2.72f,-2.72f,-15,2.72f,2.72f,-11.1f);
        p.warm(15).box(EMBER,-2.78f,-2.78f,-13.5f,2.78f,2.78f,-12.4f);
        p.box(COPPER,-3.14f,-3.14f,-16,3.14f,3.14f,-15);
        p.box(IRON,-2.94f,-2.94f,-19,2.94f,2.94f,-16);
        p.box(STEEL,-2.45f,-2.45f,-20,2.45f,2.45f,-19);
        p.warm(15).box(EMBER,-1.84f,-1.84f,-20.4f,1.84f,1.84f,-20);
        for (int s:new int[]{-1,1}) {
            p.box(IVORY,-.6f,s*3.51f-.11f,-8,.6f,s*3.51f+.11f,-5);
            p.box(COPPER,s*3.51f-.11f,-.6f,-9,s*3.51f+.11f,.6f,-6);
            p.box(IRON,s*2.56f-.5f,s*2.56f-.5f,-15,s*2.56f+.5f,s*2.56f+.5f,-11.1f);
        }
    });
    private static final Part FIN=Part.boxes(p -> {
        p.box(COPPER,-.9f,-.65f,-1.45f,.9f,.92f,1);
        p.box(IRON,-.55f,0,-6,.55f,1.47f,0);
        p.box(GREEN,-.57f,1.47f,-6,.57f,2.6f,-2.7f);
        p.box(IVORY,-.59f,2.6f,-6,.59f,3.1f,-4.1f);
    });
    private static final Part JET=Part.boxes(p -> {
        p.warm(15).box(PALE,-1.18f,-1.18f,-3,1.18f,1.18f,0);
        p.warm(15).box(EMBER,-.76f,-.76f,-6.5f,.76f,.76f,-3);
        p.warm(14).box(HOT,-.38f,-.38f,-9.5f,.38f,.38f,-6.5f);
    });
    private static final Part POD=Part.boxes(p -> {
        p.box(IRON,-4,-5,-5,4,6,5);
        p.box(COPPER,-4.44f,4,-5.45f,4.44f,6,5.45f);
        p.box(SOOT,-3.55f,6,-4.22f,3.55f,6.3f,4.22f);
        p.box(IVORY,-2,0,5,2,3,5.36f);
        p.warm(14).box(EMBER,-.6f,-3,5,.6f,1,5.58f);
    });
    private static final Part PLATE=Part.boxes(p -> {
        p.box(IRON,-1.66f,-.54f,-1.26f,1.66f,.54f,1.26f);
        p.box(COPPER,-1.69f,.54f,-1.25f,1.69f,.88f,-.27f);
        p.warm(13).box(HOT,-1.64f,-.84f,-.96f,1.64f,-.54f,.85f);
    });
    private static final Part SEAM=Part.boxes(p -> {
        p.warm(15).box(EMBER,-3.68f,-1.1f,-.47f,3.68f,1.1f,.47f);
        p.warm(15).box(EMBER,-1.1f,-3.68f,-.47f,1.1f,3.68f,.47f);
    });
    private static final Curve.Track ROLL=new Curve.Track(0,0, 6,1.72f, 16,3.36f, 24,3.82f,
            29,4.91f, 32,5.97f, 32.9f,6.08f, 34,6.01f, 36,6.03f);
    private static final Curve.Track EXHAUST=new Curve.Track(0,0, 1.7f,1.42f, 6,1, 13,.31f,
            19,.1f, 24,.19f, 27,1.24f, 30,1, 32,.22f, 32.6f,0);
    private static final Curve.Track FINS=new Curve.Track(0,0, 4,1, 12,.79f, 20,1.21f,
            24,1.15f, 29,.54f, 32,.31f, 32.8f,1.23f, 34,.86f, 36,.26f);

    private static void shell(PoseStack p, MachineAnimation.Output out, float age, float size) {
        shell(p,out,age,size,Curve.ease(age,0,3.6f),Curve.ease(age,0,.8f),.21f*Math.max(0,age),0);
    }
    private static void shell(PoseStack p, MachineAnimation.Output out, float age, float size,
                              float open, float thrust, float roll, float heat) {
        if (size<=0) return;
        p.pushPose();
        float scale=size/16;
        p.scale(scale,scale,scale);
        p.mulPose(Axis.ZP.rotation(.785f+roll));
        out.part(CASING,p);
        if (heat>0) {
            p.pushPose();
            p.translate(0,0,-6-10*heat);
            p.scale(1,1,heat*5);
            out.part(SEAM,p);
            p.popPose();
        }
        for (int i=0;i<4;i++) {
            p.mulPose(Axis.ZP.rotation(Mth.HALF_PI));
            p.pushPose();
            p.translate(0,2.97,-15.7);
            p.mulPose(Axis.XP.rotation(-.24f+1.02f*open));
            out.part(FIN,p);
            p.popPose();
        }
        if (thrust>0) {
            p.translate(0,0,-20.4);
            p.scale(1,1,thrust*(.77f+.26f*Mth.sin(2.4f*age)));
            out.part(JET,p);
        }
        p.popPose();
    }

    private static void flying(PoseStack p, MachineAnimation.Output out, Vec3 tip, Vec3 delta, float flight, float size) {
        p.pushPose();
        p.translate(tip.x,tip.y,tip.z);
        p.mulPose(Axis.YP.rotation((float)Math.atan2(delta.x,delta.z)));
        p.mulPose(Axis.XP.rotation((float)-Math.atan2(delta.y,delta.horizontalDistance())));
        shell(p,out,flight,size);
        p.popPose();
    }

    // Draw the loaded round in the moving wrist frame, then hand it off to
    // exactly the same position and direction as the first live sample.
    static void load(PoseStack p, MachineAnimation.Output out, WardenMove move, float flight, Matrix4f floor) {
        if (flight<=-7 || flight>=0) return;
        p.pushPose();
        p.mulPose(Axis.XP.rotation(Mth.HALF_PI));
        p.scale(16,16,16);
        var local=new Matrix4f(floor).mul(p.last().pose()).invert();
        float feed=Curve.ease(flight,-7,-2);
        float release=Curve.ease(flight,-2,0);
        for (int side=move==SPLIT ? -1 : 0;side<=1;side+=2) {
            var tip=new Vector3f(side*.225f,0,.76f+.92f*feed);
            var axis=new Vector3f(0,0,1);
            var start=tipAt(side,boltFront(0)).scale(16).toVector3f();
            var direction=directionAt(side,boltFront(0)).toVector3f();
            tip.lerp(local.transformPosition(start),release);
            axis.lerp(local.transformDirection(direction),release);
            flying(p,out,new Vec3(tip),new Vec3(axis),flight,side==0 ? 1.08f : .84f);
        }
        p.popPose();
    }

    private static Vec3 tipAt(int side,double front) {
        float fall=Curve.ease((float)front,3,9);
        return new Vec3(side*splitOffset(front),2.1-.98*fall,front);
    }

    private static Vec3 directionAt(int side,double front) {
        float u=Math.clamp(((float)front-3)/6,0,1);
        double slope=side*(splitOffset(front+1)-splitOffset(front-1))*.5;
        return new Vec3(slope,-.98*u*(1-u),1);
    }

    private static void handShot(PoseStack p, MachineAnimation.Output out, WardenMove move, float flight) {
        if (flight<0 || flight>=20) return;
        double front=boltFront(flight);
        for (int side=move==SPLIT ? -1 : 0; side<=1; side+=2) {
            flying(p,out,tipAt(side,front),directionAt(side,front),flight,
                    (1-Curve.ease(flight,19,20))*(side==0 ? 1.08f : .84f));
        }
    }

    private static void debris(PoseStack p, MachineAnimation.Output out, float t, int seed, float yaw) {
        for (int i=0;i<4;i++) {
            float age=t-.16f*((seed+i)%4);
            if (age<=0) continue;
            float angle=yaw+.785f+ROLL.at(36)+i*Mth.HALF_PI;
            float duration=5.8f+.58f*((i+seed)%4);
            float u=Math.min(1,age/duration);
            float bounce=Math.clamp((age-duration)/2.4f,0,1);
            float scale=.093f*Curve.hold(age,0,.65f,duration-.4f,duration+2.4f);
            if (scale<=0) continue;
            float r=.11f+(u+.15f*bounce)*(1.35f+.33f*i);
            float h=.085f+.32f*(1-u)+(3.25f+.63f*((i+seed)%4))*u*(1-u)+.8f*bounce*(1-bounce);
            p.pushPose();
            p.translate(r*Mth.sin(angle),h,r*Mth.cos(angle));
            p.mulPose(Axis.YP.rotation(angle));
            p.mulPose(Axis.XP.rotation(Mth.HALF_PI-u*(4.71f+Mth.PI*(i%2))-.64f*bounce*(1-bounce)));
            p.scale(scale,scale,scale);
            out.part(PLATE,p);
            p.popPose();
        }
    }

    private static void rain(PoseStack p, MachineAnimation.Output out, ForgeGolem mob, Vec3 origin, float t) {
        var floor=CrownStone.FLOOR_CENTER;
        var center=Vec3.atBottomCenterOf(floor).subtract(origin);
        for (var beat:mob.move().combo.beats()) {
            float blast=t-beat.cue().impact();
            float grounded=blast+ForgeSalvo.FUSE;
            float flight=grounded+ForgeSalvo.FLIGHT;
            if (flight<0 || blast>=11) continue;
            var wave=mob.wave(beat.cue().pulse());
            for (int i=0;i<wave.size();i++) {
                float time=ForgeSalvo.flightTime(flight,i);
                if (time<=0) continue;
                var site=wave.get(i);
                int side=i%2==0 ? -1 : 1;
                var launch=new Vec3(side*(.91+.15*((i/2)%3)),0,-.49).yRot(mob.aim());
                var travel=center.add(site.x(),0,site.z()).subtract(launch);
                var tip=launch.add(travel.scale(ForgeSalvo.progress(time)));
                float yaw=(float)Math.atan2(travel.x,travel.z);
                p.pushPose();
                p.translate(tip.x,tip.y,tip.z);
                if (blast>0) debris(p,out,blast,i,yaw);
                if (blast<1.45f) {
                    float size=.74f*Curve.ease(time,0,1.25f)*(1-Curve.ease(blast,0,1.45f));
                    p.translate(0,ForgeSalvo.height(time)+.39f*Curve.ease(blast,0,1.45f),0);
                    p.mulPose(Axis.YP.rotation(yaw));
                    p.mulPose(Axis.XP.rotation(ForgeSalvo.pitch(time,travel.horizontalDistance())));
                    shell(p,out,time,size,FINS.at(time),EXHAUST.at(time),ROLL.at(time),Curve.ease(grounded,0,ForgeSalvo.FUSE));
                }
                p.popPose();
            }
        }
    }

    static void render(ForgeGolem mob, float partial, PoseStack p, MachineAnimation.Output out) {
        var move=mob.move();
        float t=mob.elapsed(partial);
        var origin=mob.getPosition(partial);
        if (move.transforming()) rain(p,out,mob,origin,t);
        float seeker=mob.seekerAge(partial);
        if (seeker>=ForgeSalvo.PRIME && mob.seekerVelocity().lengthSqr()>.01) {
            var tip=mob.seekerPosition(partial).subtract(origin);
            var direction=new Vec3(0,0,1).yRot(mob.aim()).lerp(mob.seekerDirection(partial),
                    Curve.ease(seeker,ForgeSalvo.PRIME,ForgeSalvo.PRIME+2));
            flying(p,out,tip,direction,seeker-ForgeSalvo.PRIME,.88f);
        }
        p.pushPose();
        p.mulPose(Axis.YP.rotation(mob.aim()));
        if (seeker>=0 && seeker<ForgeSalvo.PRIME) {
            p.pushPose();
            float raise=Curve.ease(seeker,0,7);
            p.translate(-1.12,2.61+.86*raise,0);
            p.mulPose(Axis.XP.rotation(-1.1f*(1-raise)));
            shell(p,out,-1,.88f*raise);
            p.popPose();
        }
        if (move.handShot())
            handShot(p,out,move,t-move.combo.beats().getFirst().cue().impact());
        p.popPose();
    }

    static void rack(PoseStack p, MachineAnimation.Output out, int side, float deploy, float recoil) {
        if (deploy<=0) return;
        p.pushPose();
        p.translate(side*(9+8*deploy),11+9*deploy-3*recoil,-8.1);
        p.mulPose(Axis.ZP.rotation(side*(1-deploy)*.86f));
        p.scale(deploy,deploy,deploy);
        out.part(POD,p);
        p.popPose();
    }
}
