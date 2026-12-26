package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;

/** Cast-local geometry, also consumed by the offline model renderer. */
final class CrownPattern {
    private static final int SAP=0x77f1af, SUN=0xffbd42, THORN=0xff763d;
    private CrownPattern() {}

    static void draw(StagMove move,float t,int mask,PoseStack pose,VertexConsumer vertices) {
        var ink=new BossInk(pose,vertices);
        float rootTime=move.rootTime(t);
        if (rootTime>=StagMove.ROOT_WARNING && rootTime<StagMove.ROOT_TELL.end()) {
            var disk=(Pattern.Arc)StagMove.ROOT_SLAM.shape();
            ink.impact(StagMove.ROOT_TELL,rootTime,disk,disk.outer(),THORN);
            return;
        }
        if (move.stomp()) {
            var timing=move.stompWindow(t);
            float offset=timing.offset(t);
            boolean heavy=move==StagMove.REND || move.heavy(timing.impact()==move.impact ? 0 : 1);
            var area=StagMove.waveArea(offset,timing.span());
            double reach=StagMove.waveArea(timing.span()-1,timing.span()).outer();
            ink.impact(timing,t,area,reach,heavy ? SUN : SAP);
            ink.burst(offset,.05f,heavy ? 4.1f : 3.2f,heavy ? 1.14f : .76f,heavy ? 24 : 16,SUN);
            if (timing.live(t)) petals(ink,t,area.outer()-.45,heavy ? .9 : .51,heavy ? SUN : SAP,1);
            return;
        }
        if (move==StagMove.CHARGE && t<move.impact) {
            double reach=move.travel(move.impact+14)-move.travel(t)+2.75;
            ink.strip(new Pattern.Strip(0,0,0,reach,3.6),0,1,THORN,.18*Curve.ease(t,0,12));
            for(int s=-1;s<=1;s+=2)
                ink.strip(new Pattern.Strip(s*1.8,0,s*1.8,reach,.09),0,1,SUN,.72*Curve.ease(t,0,12));
        }
        for (var cue:move.cues(t)) {
            var timing=cue.window();
            float after=timing.offset(t);
            if (move==StagMove.SOW) {
                int lane=cue.pulse();
                if ((mask&(1<<lane))!=0 || after>=11) continue;
                pose.pushPose();
                float f=Curve.ease(t,0,StagMove.SPROUT);
                pose.translate(StagMove.seedX(lane)*f,0,1.25+(StagMove.seedZ(lane)-1.25)*f);
                var seed=new BossInk(pose,vertices);
                if (after<0) {
                    seed.seed(t,StagMove.SPROUT,cue.impact());
                    double r=StagMove.SEED_TOUCH;
                    seed.band(r-.12,r,Math.PI,.08,SUN,.16*f,.93*f);
                }
                seed.impact(timing,t,(Pattern.Arc)cue.shape(),StagMove.SEED_BLAST,THORN);
                if (after>=0) {
                    seed.burst(after,.16f,2.25f,1.6f,16,SUN);
                    petals(seed,t,1.3,2.05,THORN,Curve.hold(after,-1,0,3,6));
                }
                pose.popPose();
            } else if (move==StagMove.BLOOM) {
                var area=(Pattern.Arc)cue.shape();
                int color=cue.pulse()==0 ? SAP : SUN;
                ink.impact(timing,t,area,area.outer(),color);
                if (after>=0 && after<10) {
                    double strength=1-Curve.ease(after,0,10);
                    petals(ink,t,area.outer()-.82,1.35,color,strength);
                    if (area.inner()>0) petals(ink,t,area.inner(),1.04,color,strength);
                }
            } else if (move==StagMove.FORK && t<cue.end()) {
                var ray=(Pattern.Strip)cue.shape();
                ink.strip(ray,0,1,SAP,.17*timing.charge(t));
                if (cue.live(t)) ink.strip(ray,Math.max(0,(after-3)/StagMove.FORK_TRAVEL),
                        Math.min(1,(after+1)/StagMove.FORK_TRAVEL),SUN,.69);
            } else if (move.antlerOpener() && cue.visible(t)) {
                var area=(Pattern.Arc)cue.shape();
                var beat=move.combo().beats().get(cue.pulse());
                pose.pushPose();
                pose.mulPose(Axis.YP.rotation((float)beat.angle()));
                var edge=new BossInk(pose,vertices);
                if (beat.kind()==StagMove.Strike.LAND) {
                    double reach=((Pattern.Arc)beat.cue().shape()).outer();
                    pose.translate(0,-move.airborne(t),move.travel(cue.impact())-move.travel(t));
                    edge.impact(timing,t,area,reach,SUN);
                } else if (after<0 || beat.kind()==StagMove.Strike.KICK) {
                    edge.band(area.outer()-.15,area.outer(),area.halfAngle(),.08,SUN,.02,.84*timing.charge(t));
                    edge.band(0,area.outer(),area.halfAngle(),.05,SUN,.04,after<0 ? .12 : .45);
                } else {
                    pose.mulPose(Axis.YP.rotation((float)(move.rack(t)*area.halfAngle())));
                    edge.band(.35,area.outer(),.125,.56,SUN,.11,.92);
                }
                pose.popPose();
            }
        }
    }

    private static void petals(BossInk ink,float age,double radius,double height,int color,double power) {
        int count=Math.max(12,(int)(radius*5));
        for(int i=0;i<count;i++) {
            double angle=Math.TAU*i/count;
            double wave=.68+.32*Math.sin(3*angle-age*.38);
            ink.petal(angle,Math.max(0,radius),.07,.65,height*wave*power,.27,color,.79*power);
        }
    }
}
