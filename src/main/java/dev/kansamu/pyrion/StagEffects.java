package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

final class StagEffects {
    private static final int SAP = 0x94e775, AMBER = 0xffb342;
    private static final MachineAnimation.Part ROOT = MachineAnimation.Part.boxes(p -> {
        var bark = Pyrion.id("block/cloudcrown_log");
        var moss = Pyrion.id("block/cloudcrown_log_lichen");
        var resin = Pyrion.id("block/icon_gold");
        p.box(moss,-5,0,-5,5,4,5);
        p.box(bark,-4,4,-3,3,10,4);
        p.box(moss,-4,10,-1,1,15,3);
        p.box(bark,-3,15,1,0,18,3);
        p.box(moss,3,5,-2,6,8,2);
        p.box(bark,5,8,-1,7,12,1);
        p.warm(13).box(resin,-2,4,3.95f,-.7f,9,4.14f);
        p.warm(13).box(resin,-3,10,-1.2f,-2,14,-.93f);
        p.warm(13).box(resin,5.2f,12,-.85f,6.8f,13,.85f);
    });

    static void draw(CrownStag stag,float partial,PoseStack pose,MultiBufferSource buffers) {
        var move = stag.move();
        if (move==StagMove.IDLE || stag.isInvisible()) return;
        float time = stag.elapsed(partial);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(stag.aim()));
        var ink = new BossInk(pose,buffers.getBuffer(RenderType.debugQuads()));
        if (move.stomp()) ink.burst(time-move.hoofImpact(time),.05f,4.1f,.94f,22,AMBER);
        switch (move) {
            case BOUND -> ink.burst(time-move.secondHit(),.08f,3.75f,1.14f,19,SAP);
            case CHARGE -> ink.burst(time-35,.08f,2.18f,.6f,12,AMBER);
            case FORK -> ink.burst(time-move.impact,.14f,2.45f,1.31f,14,SAP);
            case EVOLVE -> {
                float rise = Curve.ease(time,8,46);
                for (int i=0;i<3 && time<46;i++) ink.current(time,i,2.5f,4.65f*rise,3.7f,1.9f,AMBER);
                ink.burst(time-39,4.45f,3.4f,.71f,18,SAP);
            }
            case RENEW -> {
                float span = 5.5f-4*time/move.duration();
                for (int i=stag.brokenRoots();i<StagMove.ROOT_BIND.focus();i++) {
                    ink.current(time,i,span,4.16f,3.45f,.82f,SAP);
                }
            }
            case STAGGER -> ink.burst(time,1.4f,3.6f,1.2f,26,SAP);
            default -> { }
        }
        pose.popPose();
        PyrionEffects.stag(move, time, stag.getPosition(partial), pose, buffers);
        if (!BossVisual.active(stag)) {
            emitRoots(stag,partial,pose,new MachineAnimation.Direct(buffers,0x00b00090,OverlayTexture.NO_OVERLAY));
        }
    }

    static void emitRoots(CrownStag stag, float partial, PoseStack pose, MachineAnimation.Output out) {
        var move = stag.move();
        float time = stag.elapsed(partial);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(stag.aim()));
        if (move.stomp() || move==StagMove.BOUND) {
            // The surface physically ripples outwards from the hoof contact.
            for (var cue:move.cues(time)) {
                if (!cue.live(time) || move==StagMove.BOUND && cue.pulse()==0) continue;
                var wave=(Pattern.Arc)cue.shape();
                double radius=(wave.inner()+wave.outer())*.5;
                int count=Math.max(10,(int)Math.ceil(radius*6));
                float height=Curve.hold(time,cue.impact()-.1f,cue.impact()+1,cue.end()-1,cue.end());
                for (int i=0;i<count;i++) {
                    double angle=i*2.399963;
                    double r=radius+.19*Math.sin(4.7*i);
                    sprout(pose,out,r*Math.sin(angle),r*Math.cos(angle),height*(.26f+.09f*(i%3)),i);
                }
            }
        } else if (move==StagMove.FORK) {
            for (var line : StagMove.ROOTS) {
                for (int i=0;i<=StagMove.FORK_TRAVEL;i++) {
                    double f = (double)i/StagMove.FORK_TRAVEL;
                    double x = line.x()+f*(line.endX()-line.x());
                    double z = line.z()+f*(line.endZ()-line.z());
                    float height = Curve.hold(time-move.impact-i,-3,0,2,7);
                    sprout(pose,out,x,z,height*(i%3==0 ? 2.28f : 1.47f),i);
                }
            }
        } else if (move == StagMove.RENEW) {
            for (int i=0; i<9; i++) {
                if (i%3 < stag.brokenRoots()) continue;
                double angle = i*2*Math.PI/9;
                float height = Curve.ease(time,0,14) * (.6f + 1.4f * time/move.duration());
                sprout(pose,out,1.8*Math.sin(angle),1.8*Math.cos(angle),height,i);
            }
        } else if (move==StagMove.TIDE || move==StagMove.EVOLVE) {
            boolean tide = move==StagMove.TIDE;
            float height = tide ? Curve.hold(time,28,42,66,72) : Curve.hold(time,6,21,30,50);
            double radius = tide ? StagMove.tideRadius(time)+.6 : 2.4;
            int count = tide ? 42 : 12;
            for (int i=0;i<count;i++) {
                double angle = i*2*Math.PI/count;
                sprout(pose,out,radius*Math.sin(angle),radius*Math.cos(angle),height*(i%3==0 ? 1.55f : .93f),i);
            }
        }
        pose.popPose();
    }

    private static void sprout(PoseStack pose,MachineAnimation.Output out,double x,double z,float height,int i) {
        if (height<.025f) return;
        pose.pushPose();
        pose.translate(x,-.07,z);
        pose.mulPose(Axis.YP.rotation(i*2.4f));
        pose.mulPose(Axis.ZP.rotation(.15f));
        pose.scale(.86f/16,height/16,.86f/16);
        out.part(ROOT,pose);
        pose.popPose();
    }
}
