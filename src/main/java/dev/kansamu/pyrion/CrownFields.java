package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.fx.FxBudget;
import dev.kansamu.fx.FxFields;
import dev.kansamu.fx.FxImpact;
import dev.kansamu.fx.FxPoint;

import static dev.kansamu.fx.FxPoint.*;
import static java.lang.Math.*;

/** Crown Stag only. Restrained crown, root pulse and resin effects in local space. */
final class CrownFields {
    private static final int RESIN=0x4f9b7e, AMBER=0xb78a55, DEEP=0x27564c;
    private static final int HONEY=0xffce61, THORN=0xcb6945;
    private static final FxPoint FLOOR=Y.scale(.075);

    private CrownFields() {}

    static FxFields draw(StagMove move, float t, int harvested, int broken, int stride) {
        var budget=new FxBudget(512);
        budget.reset(stride);
        var fx=new FxFields(budget,1,FxFields.Style.PIXEL);
        if (move==StagMove.EVOLVE || move==StagMove.RENEW || move==StagMove.STAGGER)
            channel(fx,move,t,broken,budget.stride());
        if (move==StagMove.BLOOM && t<move.seedDeadline(StagMove.CENTRE))
            pod(fx,StagMove.CENTRE,t,move.seedDeadline(StagMove.CENTRE));
        float rootTime=move.rootTime(t);
        if (rootTime>=StagMove.ROOT_WARNING && rootTime<StagMove.ROOT_TELL.end())
            rootSlam(fx,rootTime);
        for (var cue:move.cues(t)) {
            if (cue==StagMove.ROOT_SLAM) continue;
            if (move==StagMove.SOW) {
                if ((harvested & (1<<cue.pulse()))==0) seed(fx,cue,t);
            } else if (move==StagMove.BLOOM) {
                if (t>=cue.warning()) bloom(fx,cue,t);
            } else if (cue.visible(t)) {
                if (move.stomp()) wave(fx,cue,t,FLOOR,move==StagMove.REND || move.heavy(cue.pulse()));
                else if (move.antlerOpener()) antlers(fx,move,cue,t);
                else if (move==StagMove.TIDE) tide(fx,cue,t);
                else if (move==StagMove.CHARGE || move==StagMove.FORK) roots(fx,move,cue,t);
            }
        }
        return fx;
    }

    private static FxPoint ray(double a) { return new FxPoint(sin(a),0,cos(a)); }

    private static void ring(FxFields fx,FxPoint center,double radius,double width,
                             int rgb,double power,double progress,double ticks) {
        if (radius<=.1) return;
        int pieces=radius>7 ? 5 : 6;
        double gap=radius>7 ? .11 : .08;
        for (int i=0;i<pieces;i++) {
            double start=TAU*i/pieces+gap;
            double span=TAU/pieces-2*gap;
            fx.band(FxFields.Material.FOAM,center,X,Z,ZERO,
                    max(0,radius-width),radius,start,span,rgb,power,progress,ticks,0);
        }
    }

    private static void shard(FxFields fx,FxPoint at,double yaw,int rgb,double power) {
        fx.shard(at,.055,.14,yaw,rgb,power);
    }

    // A fixed toothed perimeter and resin converging on the hooves, then a low travelling wave.
    private static void rootSlam(FxFields fx,float t) {
        var tell=StagMove.ROOT_TELL;
        double radius=((Pattern.Arc)StagMove.ROOT_SLAM.shape()).outer();
        double charge=tell.charge(t);
        boolean hit=tell.live(t);
        ring(fx,FLOOR,radius,hit ? .48 : .23,THORN,.38+.52*charge,charge,t);
        for (int i=0;i<12;i++) {
            double a=i*TAU/12;
            var axis=ray(a);
            double tip=hit ? radius-.45 : radius*(1-charge);
            fx.ribbon(u -> new FxFields.Slice(FLOOR.add(axis.scale(.45+(radius-.45)*u)),
                    ray(a+PI/2).scale(.06+.08*u)),3,THORN,hit ? .76 : .14+.23*charge,t,0);
            shard(fx,FLOOR.add(axis.scale(tip)).add(Y.scale(hit ? .27 : .1)),a,HONEY,.86);
        }
    }

    private static void wave(FxFields fx,Cue cue,float t,FxPoint origin,boolean heavy) {
        var w=cue.window();
        var area=(Pattern.Arc)cue.shape();
        double radius=w.live(t) ? area.outer() : StagMove.waveArea(w.span()-1,w.span()).outer();
        double progress=w.charge(t);
        double power=w.live(t) ? .72 : .10+.24*progress;
        ring(fx,origin,radius,w.live(t) ? radius-area.inner() : .20,heavy ? AMBER : RESIN,power,progress,t);
        if (!w.live(t) && heavy)
            ring(fx,origin,radius*(1-progress),.16,AMBER,.45,progress,t);
        if (!w.live(t)) return;
        int count=heavy ? 4 : 3;
        for (int i=0;i<count;i++) {
            double a=TAU*i/count+t*.015;
            shard(fx,origin.add(ray(a).scale(radius-.05)).add(Y.scale(.16)),
                    a+.5,heavy ? AMBER : RESIN,.55);
        }
    }

    private static void bloom(FxFields fx,Cue cue,float t) {
        var area=(Pattern.Arc)cue.shape();
        var w=cue.window();
        float dt=w.offset(t);
        if (t>=cue.end()) return;
        var pulse=FxImpact.sample(w.charge(t),dt,w.span());
        double radius=area.outer();
        int rgb=cue.pulse()==0 ? RESIN : THORN;
        if (area.inner()>0)
            ring(fx,FLOOR,area.inner()+.19,.19,rgb,.32+.38*w.charge(t),w.charge(t),t);
        ring(fx,FLOOR,radius,area.inner()>0 ? .32 : .24,rgb,
                dt<0 ? .15+.25*pulse.warning() : pulse.edge(),w.charge(t),t);
        if (dt<0) return;
        double fade=1-Curve.ease(dt,w.span()-1,10);
        for (int i=0;i<4;i++) {
            double a=TAU*i/4+.785;
            shard(fx,FLOOR.add(ray(a).scale(radius-.08)).add(Y.scale(.14)),
                    a+.4,i%2==0 ? rgb : RESIN,.44*fade);
        }
    }

    private static void pod(FxFields fx,int lane,float t,int deadline) {
        double f=Curve.ease(t,0,StagMove.SPROUT);
        double press=Curve.ease(t,StagMove.SPROUT,deadline);
        var base=FLOOR.add(new FxPoint(StagMove.seedX(lane),0,StagMove.seedZ(lane)));
        var at=base.scale(f).add(new FxPoint(0,
                (1-f)*(3.4+3*sin(f*PI))+.46+.08*sin(t*.26),(1-f)*1.25));
        // A standing, split husk stays visible at eye level from either side.
        for (int i=0;i<2;i++)
            fx.stamp(FxFields.Stamp.POD,at,ray(i*PI/2).scale(.38),Y.scale(.50+.09*press),
                    0,HONEY,.91,1,t);
        ring(fx,base,StagMove.SEED_TOUCH,.16,HONEY,.28+.56*f,press,t);
    }

    private static void seed(FxFields fx,Cue cue,float t) {
        int lane=cue.pulse();
        var w=cue.window();
        float dt=w.offset(t);
        if (dt>=11) return;
        var base=FLOOR.add(new FxPoint(StagMove.seedX(lane),0,StagMove.seedZ(lane)));
        double radius=((Pattern.Arc)cue.shape()).outer();
        if (t>=cue.warning() && t<cue.end())
            ring(fx,base,radius,.22,THORN,dt<0 ? .12+.31*w.charge(t) : .82,w.charge(t),t);
        if (dt<0) {
            pod(fx,lane,t,cue.impact());
        } else {
            for (int i=0;i<3;i++) {
                double a=TAU*i/3;
                shard(fx,base.add(ray(a).scale(.45+.14*dt)).add(Y.scale(.12+.14*dt-.014*dt*dt)),a,
                        i==0 ? AMBER : RESIN,.42*(1-Curve.ease(dt,2,10)));
            }
        }
    }

    private static void antlers(FxFields fx,StagMove move,Cue cue,float t) {
        var beat=move.combo().beats().get(cue.pulse());
        if (beat.kind()==StagMove.Strike.LAND) {
            var at=FLOOR.add(new FxPoint(0,-move.airborne(t),move.travel(cue.impact())-move.travel(t)));
            wave(fx,cue,t,at,true);
            return;
        }
        var area=(Pattern.Arc)cue.shape();
        double half=area.halfAngle(), radius=area.outer();
        double power=cue.live(t) ? .68 : .12+.22*cue.window().charge(t);
        double axis=beat.angle();
        fx.band(FxFields.Material.SWEEP,FLOOR,X,Z,ZERO,
                radius-.18,radius,axis-half,2*half,AMBER,power,cue.progress(t),t,0);
        if (beat.kind()!=StagMove.Strike.ANTLER || t<cue.impact()-1) return;
        double head=move.rack(t)*half;
        for (int i=-1;i<=1;i++) {
            double a=axis+head+i*.22;
            shard(fx,ray(a).scale(radius-.05).add(Y.scale(.34)),
                    a+.35,i==0 ? AMBER : RESIN,.55-.12*abs(i));
        }
    }

    private static void roots(FxFields fx,StagMove move,Cue cue,float t) {
        var line=(Pattern.Strip)cue.shape();
        boolean charge=move==StagMove.CHARGE;
        FxPoint start=new FxPoint(line.x(),.08,line.z());
        var delta=new FxPoint(line.endX()-line.x(),0,line.endZ()-line.z());
        double angle=atan2(delta.x(),delta.z());
        double width=line.width()*.5;
        var across=ray(angle+PI/2);
        if (!charge) {
            double elapsed=t-cue.impact();
            double tail=clamp((elapsed-3)/StagMove.FORK_TRAVEL,0,1);
            double tip=clamp((elapsed+1)/StagMove.FORK_TRAVEL,0,1);
            if (tip<1) fx.ribbon(u -> new FxFields.Slice(start.add(delta.scale(tip+(1-tip)*u)),
                    across.scale(width)),14,THORN,.19+.21*cue.window().charge(t),t,0);
            if (cue.live(t)) fx.ribbon(u -> new FxFields.Slice(start.add(delta.scale(tail+(tip-tail)*u)),
                    across.scale(width)),6,THORN,.87,t,0);
            return;
        }
        fx.ribbon(u -> new FxFields.Slice(start.add(delta.scale(u)),
                across.scale(width*(.55+.45*sin(PI*u)))),
                14,DEEP,.36+.42*cue.window().charge(t),t,0);
        if (!cue.live(t)) return;
        shard(fx,start.add(delta).add(Y.scale(.22)),angle,AMBER,.72);
    }

    private static void tide(FxFields fx,Cue cue,float t) {
        var area=(Pattern.Arc)cue.shape();
        double radius=(area.inner()+area.outer())*.5;
        double gap=asin(StagMove.PATH_HALF/area.inner());
        for (int i=0;i<StagMove.FLOWER_PATHS;i++) {
            double start=StagMove.pathAngle(i)+gap;
            double span=TAU/StagMove.FLOWER_PATHS-2*gap;
            fx.band(FxFields.Material.FOAM,FLOOR,X,Z,ZERO,area.inner(),area.outer(),
                    start,span,THORN, cue.live(t) ? .68 : .12+.2*cue.window().charge(t),
                    cue.progress(t),t,0);
            double a=start+span*.5;
            if (cue.live(t))
                shard(fx,FLOOR.add(ray(a).scale(radius)).add(Y.scale(.18)),a+.4,AMBER,.36);
        }
    }

    private static void channel(FxFields fx,StagMove move,float t,int broken,int stride) {
        boolean evolve=move==StagMove.EVOLVE;
        float dt=move==StagMove.STAGGER ? t : evolve ? t-39 : -1;
        double fade=dt<0 ? Curve.ease(t,0,6) : 1-Curve.ease(dt,1,14);
        if (fade<=0) return;
        int n=StagMove.ROOTS.size();
        if (dt<0) for(int i=broken;i<n;i++) {
            double a=i*TAU/n;
            double span=evolve ? 12-9*Curve.ease(t,3,36) : 8.5-.055*t;
            fx.ribbon(u -> new FxFields.Slice(ray(a+2.4*u).scale(.83+span*(1-u)*(1-u))
                    .add(Y.scale(.12+3.7*u*u)),ray(a+2.4*u).scale(.16)),
                    18,RESIN,.38*fade,t,0);
        }
        for(int i=0;i<18;i++) {
            double f=(i*.618034+t*.023)%1;
            double a=i*2.4+t*.044;
            double r=dt<0 ? 1+9*(1-f) : 1+dt*(.21+.51*f);
            double h=dt<0 ? .3+4.2*f*f : 1.6+f*2.1+dt*.18-.014*dt*dt;
            shard(fx,ray(a).scale(r).add(Y.scale(h)),a+1.4,
                    i%3==0 ? AMBER : RESIN,(.34*fade)*sin(PI*f));
        }
    }
}
