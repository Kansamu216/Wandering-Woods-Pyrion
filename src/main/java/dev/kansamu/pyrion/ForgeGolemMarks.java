package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kansamu.boss.Combo;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.fx.minecraft.FxFieldShader;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static dev.kansamu.pyrion.WardenMove.*;
import static java.lang.Math.*;

/** Solid silhouettes and operator feedback survive particle and field budget cuts. */
final class ForgeGolemMarks {
    private static final int COPPER=0xeaff7628, HOT=0xffffe896, STEAM=0xffd3ffff;
    private final Matrix4f matrix;
    private final VertexConsumer out;

    private ForgeGolemMarks(PoseStack pose,MultiBufferSource buffers) {
        matrix=pose.last().pose();
        out=buffers.getBuffer(RenderType.debugQuads());
    }

    static void draw(ForgeGolem boss,float partial,PoseStack pose,MultiBufferSource buffers) {
        var move=boss.move();
        float age=boss.elapsed(partial);
        if (boss.hasValve() && (move==INFUSE && age<IGNITION || move==VALVE_BREAK)) {
            var plate=Vec3.atBottomCenterOf(boss.valve()).subtract(boss.getPosition(partial));
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation((float)atan2(plate.x,plate.z)));
            new ForgeGolemMarks(pose,buffers).valve(plate.horizontalDistance(),plate.y,
                    boss.held(),age,move==VALVE_BREAK);
            pose.popPose();
        }
        for (var beat:move.combo.beats()) {
            var cue=beat.cue();
            if (!ForgeFields.marked(move,beat) || age<cue.warning() || age>=cue.impact()+11) continue;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(boss.aim()));
            // CHASE continues to advance after the warning begins.
            pose.translate(0,0,move.advance(cue.impact(),boss.stride())-move.advance(age,boss.stride()));
            pose.mulPose(Axis.YP.rotation((float)beat.angle()));
            if (cue.visible(age)) new ForgeGolemMarks(pose,buffers).warning(beat,age);
            if (FxFieldShader.available() && RenderPolicy.useFieldShader())
                FxFieldShader.submit(ForgeFields.strike(beat,age,PyrionEffects.FIELDS),pose,buffers);
            pose.popPose();
        }
    }

    private void warning(Combo.Beat<Edge> beat,float age) {
        var cue=beat.cue();
        int color=cue.live(age) ? HOT : COPPER;
        cue.shape().trace((x,z,u,v) -> bar(x,z,u,v,.063,.105,color));
        if (cue.shape() instanceof Pattern.Strip strip) {
            double gap=ForgeFields.jawGap(cue,age);
            for (int i=0;i<strip.endZ();i++) {
                double x=gap+.08*(i%2);
                if (cue.live(age)) bar(0,i,0,i+1,.081,.23,HOT);
                else {
                    bar(-x,i,-x,i+.78,.081,.14,color);
                    bar(x,i,x,i+.78,.081,.14,color);
                }
            }
            return;
        }
        var arc=(Pattern.Arc)cue.shape();
        if (ForgeFields.radial(beat.kind())) {
            double radius=ForgeFields.toothRadius(arc,cue.progress(age));
            for (int i=0;i<16;i++) {
                double angle=i*PI/8;
                double x=sin(angle),z=cos(angle);
                bar(x*radius,z*radius,x*(radius-.43),z*(radius-.43),.083,.2,color);
            }
            return;
        }
        // Three ribs match the press head. Opposed jaws latch, pause and close together.
        double center=ForgeFields.hammerCenter(arc);
        double jaw=1.17-.42*WardenMove.piston(cue,age)-.65*Curve.ease(age,cue.impact()-4,cue.impact());
        for (int side=-1;side<=1;side+=2) {
            double x=side*jaw;
            bar(x,center-.78,x,center+.78,.083,.16,color);
            for (int rib=-1;rib<=1;rib++) {
                double z=center+rib*.53;
                bar(x,z,x-side*.32,z,.084,.15,HOT);
            }
        }
    }

    private void valve(double distance,double floor,int held,float age,boolean opened) {
        // Each rivet counts a confirmed tick. Reverse the teeth toward the core on release.
        if (!opened || age<12) {
            for (int i=0;i<ForgeCourt.HOLD_TICKS;i++) {
                double a=2*PI*i/ForgeCourt.HOLD_TICKS;
                double x=sin(a),z=cos(a);
                double r=ForgeCourt.VALVE_RADIUS;
                double end=r+(i<held ? .47 : .19);
                bar(x*r,distance+z*r,x*end,distance+z*end,floor+.24,.23,i<held ? STEAM : 0xbd84bac6);
            }
        }
        if (!opened || age<28) {
            int sign=opened ? -1 : 1;
            for (double z=1.5;z<distance-1.25;z+=.94) {
                int color=cos(2.4*z-sign*age*.62)>.25 ? STEAM : 0xbb68bccc;
                for (int side=-1;side<=1;side+=2)
                    bar(side*.34,z-sign*.19,0,z+sign*.19,floor+.105,.13,color);
            }
        }
        if (opened) {
            int remaining=(int)ceil(12*(1-age/VALVE_BREAK.duration()));
            for (int i=0;i<remaining;i++) {
                double a=i*PI/6;
                double r=1.33+.41*VALVE_BREAK.ventPose(age);
                bar(sin(a)*r,cos(a)*r,sin(a)*(r+.34),cos(a)*(r+.34),.105,.23,STEAM);
            }
        }
    }

    private void bar(double x,double z,double u,double v,double height,double width,int color) {
        double scale=width*.5/hypot(u-x,v-z);
        double dx=(v-z)*scale,dz=(x-u)*scale;
        point(x-dx,z-dz,height,color);
        point(u-dx,v-dz,height,color);
        point(u+dx,v+dz,height,color);
        point(x+dx,z+dz,height,color);
    }

    private void point(double x,double z,double height,int color) {
        out.addVertex(matrix,(float)x,(float)height,(float)z).setColor(color);
    }
}
