package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.fx.FxBudget;
import dev.kansamu.fx.FxFields;
import dev.kansamu.fx.FxPoint;

import static dev.kansamu.fx.FxPoint.*;
import static java.lang.Math.*;

/** The foundry's four-jaw impact die. Local origin is the projected landing point. */
final class ForgeFields {
    private ForgeFields() {}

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
