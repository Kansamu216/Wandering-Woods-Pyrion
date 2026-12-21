package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import dev.kansamu.fx.minecraft.FxFieldShader;
import dev.kansamu.boss.Pattern;
import dev.kansamu.fx.minecraft.FxCanvas;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import static dev.kansamu.pyrion.PyrionEffects.*;

final class StagEffects {
    private static final int SAP = 0x94e775, AMBER = 0xffb342;
    private static final ResourceLocation LEAF = Pyrion.id("block/fx/leaf");
    private static final MachineAnimation.Part BLOSSOM = MachineAnimation.Part.boxes(p -> {
        var stem = Pyrion.id("block/cloudcrown_log_lichen");
        var gold = Pyrion.id("block/icon_gold");
        p.box(stem, -1,0,-1, 1,6,1);
        p.box(stem, -4,2,-1, 0,3,2);
        p.box(stem, 1,3,-2, 4,4,1);
        p.warm(15).box(gold, -4,6,-1.5f, 4,8,1.5f);
        p.warm(15).box(gold, -1.5f,6,-4, 1.5f,8,-1.5f);
        p.warm(15).box(gold, -1.5f,6,1.5f, 1.5f,8,4);
        p.warm(15).box(Pyrion.id("block/icon_light"), -1.5f,8,-1.5f, 1.5f,10,1.5f);
    });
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
        if (move==StagMove.SOW) {
            var anchor=stag.sowOrigin().subtract(stag.getPosition(partial));
            pose.translate(anchor.x,anchor.y,anchor.z);
        }
        pose.mulPose(Axis.YP.rotation(stag.aim()));
        boolean pixel=FxFieldShader.available() && RenderPolicy.useFieldShader();
        if (pixel) {
            var fx=CrownFields.draw(move,time,stag.harvest(),stag.brokenRoots(),PyrionEffects.FIELDS.stride());
            FxFieldShader.submit(fx,pose,buffers);
        } else {
            var vertices=buffers.getBuffer(RenderType.debugQuads());
            CrownPattern.draw(move,time,stag.harvest(),pose,vertices);
            var ink=new BossInk(pose,vertices);
            switch (move) {
                case BOUND -> ink.burst(time-move.secondHit(),.08f,3.75f,1.14f,19,SAP);
                case CHARGE -> ink.burst(time-35,.08f,2.18f,.6f,12,AMBER);
                case FORK -> ink.burst(time-move.impact,.14f,2.45f,1.31f,14,SAP);
                case EVOLVE -> ink.burst(time-39,4.45f,3.4f,.71f,18,SAP);
                case STAGGER -> ink.burst(time,1.4f,3.6f,1.2f,26,SAP);
                default -> { }
            }
        }
        pose.popPose();
        if (!pixel) PyrionEffects.stag(move, time, stag.getPosition(partial), pose, buffers);
        if (!RenderBackend.active(stag.level())) {
            emitRoots(stag,partial,pose,new MachineAnimation.Direct(buffers,0x00b00090,OverlayTexture.NO_OVERLAY));
        }
        if (pixel) return;
        if (move==StagMove.TIDE) {
            var fx = arena(pose,buffers,stag.getPosition(partial));
            flowers(stag, time, (i,x,z,size,growth) -> {
                float pulse = (float)(.5+.5*Math.sin(time*.31-i*.8));
                fx.light(GLOW,x,.47*size,z,1.7f,0xffbc30,growth*(.52f+.38f*pulse));
                if (i%fx.stride()==0) fx.light(STAR,x,.61*size+.62*pulse,z,.21f,0xfff49e,growth*pulse);
            });
        } else if (move==StagMove.EVOLVE || move==StagMove.RENEW || move==StagMove.STAGGER) {
            canopy(stag,time,arena(pose,buffers,stag.getPosition(partial)));
        }
    }

    private static void canopy(CrownStag stag, float time, FxCanvas fx) {
        boolean evolve = stag.move()==StagMove.EVOLVE;
        boolean broken = stag.move()==StagMove.STAGGER;
        float release = broken ? time : evolve ? time-39 : -1;
        float intensity = broken ? 1-Curve.ease(time,1,18)
                : Curve.hold(time,0,7,stag.move().duration()-8,stag.move().duration());
        if (intensity<=0) return;
        // Each severed root takes its own climbing sap stream with it.
        for (int i=stag.brokenRoots(); i<StagMove.ROOT_BIND.focus() && release<0; i++) {
            double angle = i * 2*Math.PI/3 + stag.aim();
            double span = evolve ? 12 - 9*Curve.ease(time,3,36) : 8.5 - .055*time;
            double head = (time*.042 + i*.29)%1;
            fx.ribbon(INK, t -> sap(angle,span,t), 0, 1, .46f, SAP, .76f*intensity);
            fx.ribbon(INK, t -> sap(angle,span,t), Math.max(0,head-.52),head,.23f,0xffed9a,intensity);
            var spark = sap(angle,span,head);
            fx.light(GLOW,spark.x,spark.y,spark.z,1.7f,0xffd764,.83f*intensity);
            fx.light(STAR,spark.x,spark.y,spark.z,.49f,0xfff3b2,intensity);
        }
        // Inward leaf gusts reverse as the antlers unfurl or the player breaks the channel.
        for (int i=0;i<108;i+=fx.stride()) {
            double seed = (i*.618034)%1;
            double f = (seed + time*.019)%1;
            double r = release>=0 ? 1 + release*(.37+.86*seed) : 1.2 + 17*(1-f);
            double a = i*2.4 + f*1.25 + time*.017;
            double x = r*Math.sin(a), z = r*Math.cos(a);
            double y = release>=0 ? 1.2 + seed*2 + release*.21 - .018*release*release
                    : .17 + f*f*(2.4+1.3*Math.sin(i)) + .5*Math.sin(f*Math.PI);
            float alpha = intensity*(release>=0 ? 1 : (float)Math.sin(f*Math.PI));
            if (y<.02) continue;
            int color = i%3==0 ? 0xffd75d : 0xb4f066;
            fx.draw(LEAF,false,x,y,z,.22f+.07f*(i%4),i+time*.16f,color,alpha);
            if (i%3==0) fx.light(GLOW,x,y,z,1.04f,color,alpha*.58f);
        }
    }

    private static Vec3 sap(double angle,double span,double t) {
        double radius = .83 + span*(1-t)*(1-t);
        double turn = angle + 3*t;
        return new Vec3(Math.sin(turn)*radius, .12+4.2*t*t, Math.cos(turn)*radius);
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
            int count = tide ? 84 : 12;
            for (int i=0;i<count;i++) {
                double angle = i*2*Math.PI/count;
                double x=radius*Math.sin(angle), z=radius*Math.cos(angle);
                if (tide && StagMove.flowerGap(x,z)) continue;
                sprout(pose,out,x,z,height*(i%3==0 ? 1.55f : .93f),i);
            }
        }
        pose.popPose();
        if (move==StagMove.TIDE) flowers(stag,time,(i,x,z,size,growth) -> {
            pose.pushPose();
            pose.translate(x,0,z);
            pose.mulPose(Axis.YP.rotation(i*2.4f));
            pose.mulPose(Axis.ZP.rotation(.17f*(float)Math.sin(time*.21+i)));
            pose.scale(size/16,size/16,size/16);
            out.part(BLOSSOM,pose);
            pose.popPose();
        });
    }

    private interface Flower {
        void place(int index, double x, double z, float size, float growth);
    }

    private static void flowers(CrownStag stag, float time, Flower flower) {
        for (int lane=0; lane<StagMove.FLOWER_PATHS; lane++) {
            double angle = stag.aim()+StagMove.pathAngle(lane);
            double sin = Math.sin(angle), cos = Math.cos(angle);
            for (int i=0; i<17; i++) {
                float growth = Curve.hold(time-i*1.25f,0,6,73-i*1.6f,81-i*1.6f);
                if (growth<.02f) continue;
                double r = 3.35 + .84*i + .15*Math.sin(i*1.42+lane);
                double offset = .53*Math.sin(i*1.64+lane) + .13*Math.sin(lane+i*.71);
                double x = r*sin + offset*cos, z = r*cos - offset*sin;
                float size = growth*(.8f+.22f*(i%3));
                flower.place(i,x,z,size,growth);
            }
        }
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
