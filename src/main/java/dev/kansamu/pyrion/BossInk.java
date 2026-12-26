package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.AttackWindow;
import dev.kansamu.boss.Pattern;
import dev.kansamu.fx.FxImpact;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Draw in cast-local coordinates, using the server's shape and impact clock. */
final class BossInk {
    private final Matrix4f matrix;
    private final VertexConsumer ink;

    BossInk(PoseStack pose, VertexConsumer ink) {
        this.matrix = pose.last().pose();
        this.ink = ink;
    }

    private void point(double x, double y, double z, int color) {
        ink.addVertex(matrix, (float)x, (float)y, (float)z).setColor(color);
    }

    private static int tint(int color, double alpha) {
        return (color & 0xffffff) | (int)Math.round(255 * Math.clamp(alpha, 0, 1)) << 24;
    }

    // Consecutive sections share the same endpoints. The dark face, fine
    // cutting edge and bright ridge narrow together at the tip.
    void glassEdge(int index, float opacity, boolean echo) {
        float a=index*.2f, b=(index+1)*.2f;
        float start=4.35f*a*a, end=4.35f*b*b;
        float root=2.48f*(1-a*a), tip=2.48f*(1-b*b);
        if (echo) {
            facet(start,end,root,tip,-1,-.34f,0,0,tint(0xffcf7a,opacity),tint(0xff792e,0));
            return;
        }
        facet(start,end,root,tip,-1.15f,-1,0,0,tint(0xffac48,0),tint(0xffbc54,.52f*opacity));
        facet(start,end,root,tip,-1,-.81f,0,.06f,tint(0xfffce7,opacity),tint(0xffdf90,.91f*opacity));
        facet(start,end,root,tip,-.81f,.18f,.06f,.25f,tint(0xffbe55,.56f*opacity),tint(0xff822e,.12f*opacity));
        facet(start,end,root,tip,.18f,.85f,.25f,0,tint(0xffcb69,.32f*opacity),tint(0xffad46,.08f*opacity));
        facet(start,end,root,tip,.85f,1,0,0,tint(0xffba67,.16f*opacity),tint(0xffe7ab,.73f*opacity));
    }

    private void facet(float start,float end,float root,float tip,float lo,float hi,float z0,float z1,int lower,int upper) {
        point(0,start+lo*root,z0*root,lower);
        point(7,end+lo*tip,z0*tip,lower);
        point(7,end+hi*tip,z1*tip,upper);
        point(0,start+hi*root,z1*root,upper);
    }

    void eruption(float age, float seed) {
        if (age<=0 || age>=6) return;
        float flare=Curve.hold(age,0,.65f,1,5.6f);
        float spread=1-(1-age/6)*(1-age/6);
        for (int i=0;i<11;i++) {
            float angle=seed+2.39996f*i;
            float x=Mth.sin(angle), z=Mth.cos(angle);
            float reach=.67f+.31f*Mth.sin(4*angle);
            float foot=.06f+.76f*spread*spread;
            float tip=foot+spread*reach*1.46f;
            float width=(.09f+.17f*reach)*flare;
            float height=.08f+flare*(1.69f-1.29f*reach);
            point(x*foot,.045,z*foot,tint(0xfff7c7,flare*.87f));
            point(x*(foot+.18f)+z*width,height*.29f,z*(foot+.18f)-x*width,tint(0xffb22f,flare*.51f));
            point(x*tip,height,z*tip,tint(0xff561b,0));
            point(x*(foot+.18f)-z*width,height*.22f,z*(foot+.18f)+x*width,tint(0xff7323,flare*.38f));
        }
    }

    // Always submitted, including minimal particles. Only the live contact has two solid rims.
    void impact(AttackWindow timing, float age, Pattern.Arc area, double reach, int color) {
        if (age<timing.warning() || age>=timing.end()) return;
        var pulse=FxImpact.sample(timing.charge(age),timing.offset(age),timing.span());
        if (timing.warningAt(age)) {
            double r=reach;
            double alpha=.18+.52*pulse.warning();
            // Broken outer line stays still. The inner line contracts toward impact.
            for (int i=0;i<24;i++) {
                double a=i*Math.TAU/24,b=a+.16;
                double inner=r-.09;
                int tint=tint(color,alpha);
                point(inner*Math.sin(a),.055,inner*Math.cos(a),tint);
                point(r*Math.sin(a),.055,r*Math.cos(a),tint);
                point(r*Math.sin(b),.055,r*Math.cos(b),tint);
                point(inner*Math.sin(b),.055,inner*Math.cos(b),tint);
            }
            double hole=area.inner()>0 && area.outer()==reach ? area.inner() : 0;
            if (area.outer()==reach) band(hole,r,Math.PI,.042,color,.04,.08+.065*pulse.warning());
            if (hole>0) band(hole,hole+.11,Math.PI,.058,color,alpha,.05);
            double front=hole+(reach-hole)*(1-pulse.warning());
            if (front>hole+.13) band(front-.085,front,Math.PI,.06,color,0,alpha*.72);
            return;
        }
        double a=area.inner(), b=area.outer();
        double w=Math.min(.135,(b-a)*.32);
        band(a,b,Math.PI,.047,color,.04,.16*pulse.edge());
        band(b-w,b,Math.PI,.067,color,.24,pulse.edge());
        if (a>.01) band(a,a+w,Math.PI,.068,color,pulse.edge()*.72,.08);
        if (pulse.flash()>0) band(b-w*.6,b,Math.PI,.073,0xfff9d4,0,pulse.flash());
    }

    void petal(double angle,double distance,double foot,double reach,double rise,double width,int color,double alpha) {
        if (alpha<=.005 || width<=.001) return;
        double x=Math.sin(angle), z=Math.cos(angle);
        double waist=distance+reach*.46;
        for(int side:new int[]{1,-1}) {
            point(distance*x,foot,distance*z,tint(color,alpha*.39));
            point(x*waist+side*z*width,foot+rise*.37,z*waist-side*x*width,tint(color,alpha));
            point(x*(distance+reach),foot+rise,z*(distance+reach),tint(0xffef9b,alpha*.96));
            point(x*waist-side*z*width,foot+rise*.37,z*waist+side*x*width,tint(color,alpha*.67));
        }
    }

    void seed(float age,float warning,float impact) {
        float f=Curve.ease(age,0,warning);
        float pressure=Curve.ease(age,warning,impact);
        double lift=(1-f)*(3.4+3*Math.sin(f*Math.PI))+.46+.08*Math.sin(age*.26);
        double size=.29+.11*pressure;
        for(int i=0;i<6;i++){
            double a=i*Math.TAU/6+age*.09;
            double b=a+Math.TAU/6;
            point(0,lift-size*1.24,0,0xffff8f19);
            point(size*Math.sin(a),lift,size*Math.cos(a),0xffffc340);
            point(0,lift+size*1.52,0,0xffffffcb);
            point(size*Math.sin(b),lift,size*Math.cos(b),0xffffdf6c);
            petal(a,.05,lift-.31,.44,.13+.27*(1-pressure),.13,0x58e8ad,.9*f);
        }
    }

    void strip(Pattern.Strip line,double lo,double hi,int rgb,double alpha) {
        if (hi<=lo) return;
        double dx=line.endX()-line.x(), dz=line.endZ()-line.z();
        double half=line.width()*.5/Math.hypot(dx,dz);
        double x=dz*half, z=-dx*half;
        double a=line.x()+lo*dx,b=line.z()+lo*dz,c=line.x()+hi*dx,d=line.z()+hi*dz;
        int tint=tint(rgb,alpha);
        point(a-x,.06,b-z,tint);
        point(c-x,.06,d-z,tint);
        point(c+x,.06,d+z,tint);
        point(a+x,.06,b+z,tint);
    }

    void band(double inner, double outer, double half, double height, int color, double a, double b) {
        int count = (int)Math.ceil(half*22);
        double x = -Math.sin(half), z = Math.cos(half);
        int inside = tint(color,a), outside = tint(color,b);
        for (int i=1;i<=count;i++) {
            double angle = half*(2.0*i/count-1);
            double u = Math.sin(angle), v = Math.cos(angle);
            point(inner*x,height,inner*z,inside);
            point(outer*x,height,outer*z,outside);
            point(outer*u,height,outer*v,outside);
            point(inner*u,height,inner*v,inside);
            x=u;
            z=v;
        }
    }

    /** Ballistic splinters always originate at the impact, even with particle settings on minimal. */
    void burst(float time, float y, float reach, float lift, int count, int color) {
        if (time<0 || time>=11) return;
        float f = time/11;
        for (int i=0;i<count;i++) {
            double angle = 2.39996*i;
            double x = Math.sin(angle), z = Math.cos(angle);
            double r = reach*(.17+.83*f)*(.68+.08*(i%5));
            double h = y+lift*4*f*(1-f)*(.55+.15*(i%4));
            double w = .058*(1-f), tail = reach*.14*(1-f);
            int hot = tint(i%3==0 ? 0xfff3bd : color,1-f*f);
            point(x*(r-tail),h-.12,z*(r-tail),tint(color,0));
            point(x*r-z*w,h,z*r+x*w,hot);
            point(x*(r+w),h+w*2,z*(r+w),hot);
            point(x*r+z*w,h,z*r-x*w,hot);
        }
    }
}
