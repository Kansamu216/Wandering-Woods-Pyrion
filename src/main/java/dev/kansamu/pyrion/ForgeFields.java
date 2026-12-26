package dev.kansamu.pyrion;

import dev.kansamu.boss.Combo;
import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.fx.FxBudget;
import dev.kansamu.fx.FxFields;
import dev.kansamu.fx.FxPoint;

import static dev.kansamu.fx.FxPoint.*;
import static dev.kansamu.pyrion.WardenMove.*;
import static java.lang.Math.*;

/** Local +Z points along the current beat, including the off-hand hammer offset. */
final class ForgeFields {
    private ForgeFields() {}

    static boolean marked(WardenMove move, Combo.Beat<Edge> beat) {
        return beat.kind()==Edge.LINE || move==PRESS || move==REHEAT || move==INFUSE || move==ECLIPSE;
    }

    static double hammerCenter(Pattern.Arc arc) {
        return arc.halfAngle()==PI ? 0 : arc.outer()*.52;
    }

    static double jawGap(Cue cue, float age) {
        double seated=.9-.68*Curve.ease(age,cue.warning(),cue.impact()-7);
        return seated*(1-Curve.ease(age,cue.impact()-4,cue.impact()));
    }

    static boolean radial(Edge kind) {
        return kind==Edge.OUTER || kind==Edge.SURGE;
    }

    static double toothRadius(Pattern.Arc arc,double progress) {
        double stop=max(arc.inner()+.55,1.6);
        return arc.outer()-(arc.outer()-stop)*progress;
    }

    static FxFields strike(Combo.Beat<Edge> beat, float age, FxBudget budget) {
        var fx=new FxFields(budget,1,FxFields.Style.PIXEL);
        var cue=beat.cue();
        float dt=age-cue.impact();
        if (age<cue.warning() || dt>=11) return fx;
        double length=cue.shape() instanceof Pattern.Strip strip ? strip.endZ() : 0;
        double center=cue.shape() instanceof Pattern.Arc arc ? hammerCenter(arc) : 0;
        boolean radial=radial(beat.kind());
        double load=Curve.ease(age,cue.warning(),cue.impact()-7);
        if (cue.visible(age)) {
            if (beat.kind()==Edge.LINE) {
                // A paired row of square billets pinches into one seam on contact.
                double gap=jawGap(cue,age);
                for (int i=0;i<length;i++) {
                    double z=i+.5;
                    for (int side=-1;side<=1;side+=2) {
                        if (gap==0 && side==1) continue;
                        fx.stamp(FxFields.Stamp.DIE,new FxPoint(side*gap,.078,z),
                                X.scale(dt<0 ? .21 : .48),Z.scale(.48),0,
                                dt<0 ? 0xff6415 : 0xffdc69,.4+.6*load,load,age);
                    }
                }
            } else {
                var arc=(Pattern.Arc)cue.shape();
                if (radial) {
                    // The outer blast leaves the entire inner opening clear.
                    fx.stamp(FxFields.Stamp.DIE,Y.scale(.063),X.scale(arc.outer()),Z.scale(arc.outer()),
                            arc.inner()/arc.outer(),0xff7620,.12+.22*load,load,age);
                } else {
                    double size=center==0 ? 1.65 : 1.14;
                    fx.stamp(FxFields.Stamp.DIE,new FxPoint(0,.074,center),X.scale(size),Z.scale(size),
                            0,dt<0 ? 0xff781e : 0xffeb92,.48+.52*load,load,age);
                }
            }
        }
        if (dt<0) return fx;
        for (int i=0;i<32;i+=budget.stride()) {
            double f=dt/(7+3.8*cos(17*i));
            if (f>=1) continue;
            double angle=i*2.4;
            double spread=f*(1.1+.5*cos(i));
            double x=sin(angle)*spread;
            double z=beat.kind()==Edge.LINE ? (i+.5)*length/32 : center+cos(angle)*spread;
            if (radial) {
                var arc=(Pattern.Arc)cue.shape();
                double radius=arc.outer()-.5-spread;
                x=sin(angle)*radius;
                z=cos(angle)*radius;
            }
            fx.shard(new FxPoint(x,.1+f*(1-f)*(4+2*sin(i)),z),.066,.13-.08*f,angle+f*4,
                    i%3==0 ? 0xff6523 : 0xffce55,1-Curve.ease((float)f,.58f,1));
        }
        return fx;
    }

    static FxFields vault(float t,int stride) {
        var budget=new FxBudget(384);
        budget.reset(stride);
        var fx=new FxFields(budget,1,FxFields.Style.PIXEL);
        var cue=WardenMove.VAULT.combo.beats().getFirst().cue();
        double r=((Pattern.Arc)cue.shape()).outer();
        float dt=t-cue.impact();
        double close=cue.window().charge(t);
        if (cue.visible(t)) fx.stamp(FxFields.Stamp.DIE,Y.scale(.07),X.scale(r),Z.scale(r),0,
                dt<0 ? 0xff621d : 0xffb735,dt<0 ? .38+.47*close : 1,close,t);
        if (dt>=0 && dt<13) {
            for (int i=0;i<40;i+=budget.stride()) {
                double a=(i%4)*PI/2+PI/4+.23*sin(27*i);
                double f=dt/(9+3.9*cos(45*i));
                if (f>=1) continue;
                double dist=.96+f*(r+.54*sin(i));
                var p=new FxPoint(sin(a)*dist,.12+f*(1-f)*(5+4*cos(i)),cos(a)*dist);
                fx.shard(p,.045+.045*(i%3),.12+.13*(1-f),a+f*3,
                        i%3==0 ? 0xff5614 : 0xffc44a,1-Curve.ease((float)f,.62f,1));
            }
        }
        return fx;
    }
}
