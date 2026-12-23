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
    private static final int PETAL=0xfff3d5, THORN=0xc46140;
    private static final ResourceLocation LEAF = Pyrion.id("block/fx/leaf");
    private static final MachineAnimation.Part BLOSSOM = MachineAnimation.Part.boxes(p -> {
        var stem = Pyrion.id("block/cloudcrown_log_lichen");
        var petal = Pyrion.id("block/icon_light");
        p.box(stem, -1,0,-1, 1,6,1);
        p.box(stem, -4,2,-1, 0,3,2);
        p.box(stem, 1,3,-2, 4,4,1);
        p.warm(15).box(petal, -4,6,-1.5f, 4,8,1.5f);
        p.warm(15).box(petal, -1.5f,6,-4, 1.5f,8,-1.5f);
        p.warm(15).box(petal, -1.5f,6,1.5f, 1.5f,8,4);
        p.warm(15).box(Pyrion.id("block/icon_gold"), -1.5f,8,-1.5f, 1.5f,10,1.5f);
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
        if (move.sows()) {
            var anchor=stag.sowOrigin().subtract(stag.getPosition(partial));
            pose.translate(anchor.x,anchor.y,anchor.z);
        }
        pose.mulPose(Axis.YP.rotation(stag.aim()));
        boolean pixel=FxFieldShader.available() && RenderPolicy.useFieldShader();
        if (pixel) {
            var fx=CrownFields.draw(move,time,stag.harvest(),stag.brokenRoots(),PyrionEffects.FIELDS.stride());
            FxFieldShader.submit(fx,pose,buffers);
        }
        // Six resin petals close on the fixed landing point beneath the raised hooves.
        // Draw over either field backend and stop at contact, when the live wave takes over.
        if (move==StagMove.BOUND && time>=StagMove.LAND_LOCK && time<move.secondHit()) {
            pose.pushPose();
            pose.translate(0,-move.airborne(time),move.landingOffset(time));
            var ink=new BossInk(pose,buffers.getBuffer(RenderType.debugQuads()));
            float close=Curve.ease(time,StagMove.LAND_LOCK,move.secondHit());
            for (int i=0;i<6;i++) {
                ink.petal(i*Math.PI/3,1.65-1.1*close,.09,-.52,.18+.22*close,.14,AMBER,.86);
            }
            pose.popPose();
        }
        if (move.sows() || move==StagMove.TIDE || move==StagMove.FORK || stag.lastPod()>=0) {
            var vertices=buffers.getBuffer(RenderType.debugQuads());
            var ink=new BossInk(pose,vertices);
            if (move.sows()) {
                for (var cue:StagMove.SEEDS) {
                    int lane=cue.pulse(), end=move.seedDeadline(lane);
                    if (time>=end || (stag.harvest() & (1<<lane))!=0) continue;
                    pose.pushPose();
                    double x=StagMove.seedX(lane), z=StagMove.seedZ(lane);
                    if (!pixel && move==StagMove.BLOOM) {
                        double f=Curve.ease(time,0,StagMove.SPROUT);
                        pose.translate(x*f,0,1.25+(z-1.25)*f);
                        new BossInk(pose,vertices).seed(time,StagMove.SPROUT,end);
                        pose.translate(x*(1-f),0,(z-1.25)*(1-f));
                    } else pose.translate(x,0,z);
                    hoofPrint(new BossInk(pose,vertices),time,end,!pixel && (move==StagMove.BLOOM || time<StagMove.SPROUT));
                    pose.popPose();
                }
            }
            if (stag.lastPod()>=0) {
                pose.pushPose();
                rebound(stag,partial,pose,new BossInk(pose,vertices));
                pose.popPose();
            }
            if (move==StagMove.TIDE) flowerBanks(ink,time,pixel);
            if (move==StagMove.FORK) thorns(ink,time);
        }
        if (!pixel) {
            var vertices=buffers.getBuffer(RenderType.debugQuads());
            if (move!=StagMove.FORK) CrownPattern.draw(move,time,stag.harvest(),pose,vertices);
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
                fx.light(GLOW,x,.47*size,z,1.05f,PETAL,growth*(.38f+.21f*pulse));
                if (i%fx.stride()==0) fx.light(STAR,x,.61*size+.62*pulse,z,.21f,0xfff49e,growth*pulse);
            });
        } else if (move==StagMove.EVOLVE || move==StagMove.RENEW || move==StagMove.STAGGER) {
            canopy(stag,time,arena(pose,buffers,stag.getPosition(partial)));
        }
    }

    // Two blunt toes press down together. Keep the footprint even without particles or shaders.
    private static void hoofPrint(BossInk ink,float t,int end,boolean rim) {
        double r=StagMove.SEED_TOUCH;
        if (rim) ink.band(r-.11,r,Math.PI,.085,AMBER,.15,.81);
        double beat=Curve.ease((t-StagMove.SPROUT+16)%16,0,13);
        for (int side=-1;side<=1;side+=2) {
            double x=side*(.29-.09*beat);
            for (int i=0;i<4;i++) {
                double z=-.82+.125*i+.19*beat;
                double width=i==0 || i==3 ? .14 : .24;
                ink.strip(new Pattern.Strip(x,z,x,z+.125,width),0,1,PETAL,
                        t<StagMove.SPROUT ? .36 : .95-.38*beat);
            }
        }
        if (t>=end-10) ink.band(r-.24,r-.16,Math.PI,.09,THORN,.17,.8);
    }

    private static void rebound(CrownStag stag,float partial,PoseStack pose,BossInk ink) {
        float t=stag.treadAge(partial);
        if (t<0 || t>=12) return;
        if (stag.move()==StagMove.STAGGER) {
            var anchor=stag.sowOrigin().subtract(stag.getPosition(partial)).yRot(-stag.aim());
            pose.translate(anchor.x,anchor.y,anchor.z);
        }
        double x=StagMove.seedX(stag.lastPod()), z=StagMove.seedZ(stag.lastPod());
        pose.translate(x,0,z);
        ink.burst(t,.12f,.93f,.56f,6,AMBER);
        pose.translate(-x,0,-z);
        for (int i=0;i<4;i++) {
            double f=(t-i)/9;
            if (f<0 || f>1) continue;
            ink.petal(Math.atan2(x,z),Math.hypot(x,z)*(1-f)+.8*f,.12+2.16*f*f,
                    .58,.14,.12,PETAL,.88-.14*i);
        }
    }

    private static void flowerBanks(BossInk ink,float time,boolean pixel) {
        if (time>=StagMove.TIDE_END) return;
        double lo=StagMove.tideRadius(StagMove.TIDE_END-1);
        double hi=StagMove.tideRadius(0)+StagMove.TIDE_WIDTH;
        double head=1-(time%22)/22;
        for (int lane=0;lane<StagMove.FLOWER_PATHS;lane++) {
            double a=StagMove.pathAngle(lane), s=Math.sin(a), c=Math.cos(a);
            for (int side=-1;side<=1;side+=2) {
                double x=side*c*StagMove.PATH_HALF, z=-side*s*StagMove.PATH_HALF;
                var bank=new Pattern.Strip(x+lo*s,z+lo*c,x+hi*s,z+hi*c,.09);
                ink.strip(bank,0,1,PETAL,.44);
                ink.strip(bank,Math.max(0,head-.12),head,PETAL,.86);
            }
            if (!pixel) {
                double inner=StagMove.tideRadius(time);
                double gap=Math.asin(StagMove.PATH_HALF/inner);
                double span=Math.TAU/StagMove.FLOWER_PATHS-2*gap;
                double r=inner+StagMove.TIDE_WIDTH*.5;
                for (int i=0;i<24;i++) {
                    double u=a+gap+span*i/24, v=u+span/24;
                    ink.strip(new Pattern.Strip(r*Math.sin(u),r*Math.cos(u),r*Math.sin(v),r*Math.cos(v),
                            StagMove.TIDE_WIDTH),0,1,THORN,time<StagMove.TIDE.impact ? .18 : .53);
                }
            }
        }
    }

    private static void thorns(BossInk ink,float time) {
        float dt=time-StagMove.FORK.impact;
        if (dt>=StagMove.FORK_TRAVEL+3) return;
        for (var line:StagMove.ROOTS) {
            double tail=Math.max(0,(dt-3)/StagMove.FORK_TRAVEL);
            double tip=Math.clamp((dt+1)/StagMove.FORK_TRAVEL,0,1);
            ink.strip(line,tip,1,THORN,.16);
            if (dt>=0) ink.strip(line,tail,tip,THORN,.72);
            double dx=line.endX()-line.x(), dz=line.endZ()-line.z();
            double half=.5*line.width()/Math.hypot(dx,dz);
            for (int i=0;i<StagMove.FORK_TRAVEL;i++) {
                double u=(double)i/StagMove.FORK_TRAVEL;
                if (u<tail) continue;
                double x=line.x()+u*dx, z=line.z()+u*dz;
                double side=(i%2==0 ? 1 : -1)*half;
                ink.strip(new Pattern.Strip(x,z,x+dz*side+dx*.035,z-dx*side+dz*.035,.14),
                        0,1,THORN,.78);
            }
        }
    }

    private static void canopy(CrownStag stag, float time, FxCanvas fx) {
        boolean evolve = stag.move()==StagMove.EVOLVE;
        boolean broken = stag.move()==StagMove.STAGGER;
        float release = broken ? time : evolve ? time-39 : -1;
        float intensity = broken ? 1-Curve.ease(time,1,18)
                : Curve.hold(time,0,7,stag.move().duration()-8,stag.move().duration());
        if (intensity<=0) return;
        for (int i=stag.brokenRoots(); i<StagMove.ROOTS.size() && release<0; i++) {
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
                if (move==StagMove.BOUND) pose.translate(0,0,move.landingOffset(time));
                var wave=(Pattern.Arc)cue.shape();
                boolean slam=cue==StagMove.ROOT_SLAM;
                double radius=slam ? wave.outer()-.22 : (wave.inner()+wave.outer())*.5;
                int count=Math.max(10,(int)Math.ceil(radius*6));
                float height=Curve.hold(time,cue.impact()-.1f,cue.impact()+1,cue.end()-1,cue.end());
                for (int i=0;i<count;i++) {
                    double angle=i*2.399963;
                    double r=radius+.19*Math.sin(4.7*i);
                    sprout(pose,out,r*Math.sin(angle),r*Math.cos(angle),height*(slam ? .94f : .26f+.09f*(i%3)),i);
                }
            }
        } else if (move==StagMove.FORK) {
            for (var line : StagMove.ROOTS) {
                for (int i=0;i<=StagMove.FORK_TRAVEL;i++) {
                    double f = (double)i/StagMove.FORK_TRAVEL;
                    double x = line.x()+f*(line.endX()-line.x());
                    double z = line.z()+f*(line.endZ()-line.z());
                    float height = Curve.hold(time-move.impact-i,-3,0,2,3);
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
            float height = tide ? Curve.hold(time,23,move.impact,StagMove.TIDE_END-1,StagMove.TIDE_END) : Curve.hold(time,6,21,30,50);
            double radius = tide ? StagMove.tideRadius(time)+StagMove.TIDE_WIDTH*.5 : 2.4;
            int count = tide ? 84 : 12;
            for (int i=0;i<count;i++) {
                double angle = i*2*Math.PI/count;
                double x=radius*Math.sin(angle), z=radius*Math.cos(angle);
                if (tide && StagMove.flowerGap(x,z,.36)) continue;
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
