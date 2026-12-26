package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kansamu.fx.minecraft.RigVertices;
import dev.engine_room.flywheel.api.backend.Backend;
import dev.engine_room.flywheel.api.backend.BackendManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import static net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.*;
import static org.lwjgl.opengl.GL33C.*;

/** Isolated rendering experiment. Timings are taken on the render thread and GPU separately. */
final class GpuTrial implements AutoCloseable {
    private enum Mode { FULL, MAIN, EMPTY, NEXT, SEPARATE, SHARED }
    private final FightProbe fight;
    private int fightFrames;
    private TideMovie movie;
    private int firstTick,videoFrames,repeats;
    private boolean saved;
    private static GpuTrial current;
    private final Mode[] order;
    private final Path dir;
    private final boolean dry, paired;
    private final HashSet<String> shots=new HashSet<>();
    private final long[] input=new long[2], output=new long[2], feet=new long[2];
    private int warm;
    private final StringBuilder frames = new StringBuilder("pass,mode,tick,frame_ns,main_ns,shadow_ns,draws,shadows,move,uptime_ms\n");
    private final long epoch=System.nanoTime()-java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime()*1_000_000;
    private final StringBuilder gpu = new StringBuilder("pass,mode,tick,sky,entities,weather,level,post\n");
    private final ArrayDeque<Sample> free = new ArrayDeque<>(), pending = new ArrayDeque<>();
    private int pass, count, draws, shadows;
    private long readyAt, start, last, mainNs, shadowNs;
    private Sample active;
    private WardenMove move;
    private Mode mode;

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WoodlandFauna.GOLEM.get(), ProfileRenderer::new);
    }

    private static final class ProfileRenderer extends ForgeGolemRenderer {
        ProfileRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

        @Override public void render(ForgeGolem mob,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
            var run=current;
            if (run==null) { super.render(mob,yaw,partial,pose,buffers,light); return; }
            run.move=mob.move();
            boolean shadow=RenderPolicy.shadowPass();
            if (shadow) run.shadows++; else run.draws++;
            if (run.mode==Mode.EMPTY || (shadow && run.mode==Mode.MAIN)) return;
            long begin=System.nanoTime();
            super.render(mob,yaw,partial,pose,buffers,light);
            if (shadow) run.shadowNs+=System.nanoTime()-begin;
            else run.mainNs+=System.nanoTime()-begin;
        }

        @Override void renderBody(ForgeGolem mob,float partial,PoseStack pose,MultiBufferSource buffers) {
            if (current!=null && current.fight!=null) {
                current.fight.render(this,mob,partial,pose,buffers,current.mode==Mode.SHARED,current.warm);
                return;
            }
            if (current!=null && current.paired && current.mode==Mode.NEXT && current.pass<2
                    && current.last==0 && current.warm%227==0)
                ForgeRig.pose(mob,partial,pose,current.new Check(buffers),buffers);
            else if (current!=null && current.mode!=Mode.NEXT)
                ForgeRig.pose(mob,partial,pose,new FullBatch(buffers),buffers);
            else super.renderBody(mob,partial,pose,buffers);
        }
    }

    // Compare the retained vertices to the full stream under the exact same bone transform.
    private final class Check extends ForgeBatch {
        final int index=RenderPolicy.shadowPass()?1:0;
        final FullBatch reference=new FullBatch(null);
        Check(MultiBufferSource buffers) { super(buffers); }
        @Override int write(MachineAnimation.Part part,PoseStack.Pose pose,VertexConsumer out) {
            RigVertices src=new RigVertices(), dst=new RigVertices();
            input[index]+=reference.write(part,pose,src);
            output[index]+=super.write(part,pose,dst);
            if (part==ForgeRig.BOOT) feet[index]++;
            if (dst.vertexCount()==0 && (part==ForgeRig.BOOT || part==ForgeRig.ANKLE || part==ForgeRig.SHIN || part==ForgeRig.THIGH))
                throw new IllegalStateException("Missing leg geometry");
            int at=0;
            for (int i=0;i<dst.vertexCount();i+=4) {
                while (at<src.vertexCount() && !matches(src,at,dst,i)) at+=4;
                if (at>=src.vertexCount()) throw new IllegalStateException("Changed visible quad");
                at+=4;
            }
            return super.write(part,pose,out);
        }
        boolean matches(RigVertices a,int i,RigVertices b,int j) {
            for(int k=0;k<4;k++,i++,j++) {
                if(a.x(i)!=b.x(j) || a.y(i)!=b.y(j) || a.z(i)!=b.z(j) || a.u(i)!=b.u(j) || a.v(i)!=b.v(j)
                        || a.normalX(i)!=b.normalX(j) || a.normalY(i)!=b.normalY(j) || a.normalZ(i)!=b.normalZ(j)
                        || a.light(i)!=b.light(j) || a.overlay(i)!=b.overlay(j)
                        || a.r(i)!=b.r(j) || a.g(i)!=b.g(j) || a.b(i)!=b.b(j) || a.a(i)!=b.a(j)) return false;
            }
            return true;
        }
    }

    GpuTrial(Path dir,String scenario) throws IOException {
        this.dir=dir;
        fight=scenario.startsWith("gpufight")?new FightProbe(dir,scenario):null;
        dry=scenario.startsWith("gpudry");
        paired=scenario.startsWith("gpupair");
        order=paired ? new Mode[]{Mode.FULL,Mode.NEXT,Mode.NEXT,Mode.FULL,Mode.NEXT,Mode.FULL,Mode.FULL,Mode.NEXT}
                : dry ? new Mode[]{Mode.FULL,Mode.EMPTY,Mode.EMPTY,Mode.FULL}
                : new Mode[]{Mode.FULL,Mode.MAIN,Mode.EMPTY,Mode.EMPTY,Mode.MAIN,Mode.FULL};
        if (paired && scenario.charAt(scenario.length()-1)%2==0)
            for (int i=0;i<order.length;i++) order[i]=order[i]==Mode.FULL?Mode.NEXT:Mode.FULL;
        RenderConfig.GOLEM.set(dry?RenderConfig.GolemRender.BATCHED:RenderConfig.GolemRender.AUTO);
        int bits=glGetQueryi(GL_TIMESTAMP,GL_QUERY_COUNTER_BITS);
        if (bits<32) throw new IOException("No timestamp queries");
        Files.writeString(dir.resolve("gpu.txt"),glGetString(GL_RENDERER)+"\n"+glGetString(GL_VERSION)
                +"\ntimestampBits="+bits+"\nbackend="+Backend.REGISTRY.getId(BackendManager.currentBackend())+"\n");
        for(int i=0;i<24;i++) free.add(new Sample());
        mode=order[0];
        readyAt=System.nanoTime()+10_000_000_000L;
        if (fight!=null) readyAt+=5_000_000_000L;
        current=this;
    }

    // No GL_TIME_ELAPSED nesting with Minecraft or Iris. Never wait on a query.
    private static final class Sample {
        final int[] q = new int[6];
        int mask,pass;
        long tick;
        Mode mode;
        Sample() { for(int i=0;i<q.length;i++) q[i]=glGenQueries(); }
        void mark(int slot) {
            if ((mask & (1<<slot))!=0) return;
            mask |= 1<<slot;
            glQueryCounter(q[slot],GL_TIMESTAMP);
        }
        boolean read(StringBuilder out) {
            if(glGetQueryObjecti(q[5],GL_QUERY_RESULT_AVAILABLE)==0) return false;
            long base=glGetQueryObjectui64(q[0],GL_QUERY_RESULT);
            out.append(pass).append(',').append(mode).append(',').append(tick);
            for (int i=1;i<q.length;i++) out.append(',').append((mask&(1<<i))==0?-1:glGetQueryObjectui64(q[i],GL_QUERY_RESULT)-base);
            out.append('\n');
            return true;
        }
    }

    static void stage(RenderLevelStageEvent event) {
        if (current==null || current.active==null || RenderPolicy.shadowPass()) return;
        var stage=event.getStage();
        if (stage==AFTER_SKY) current.active.mark(1);
        else if (stage==AFTER_ENTITIES) current.active.mark(2);
        else if (stage==AFTER_WEATHER) current.active.mark(3);
        else if (stage==AFTER_LEVEL) current.active.mark(4);
    }

    void begin() {
        warm++;
        if (fight!=null) mode=fight.begin(fightFrames,last!=0)?Mode.SHARED:Mode.SEPARATE;
        draws=shadows=0;
        mainNs=shadowNs=0;
        move=null;
        if (last!=0 && count++%11==0 && !free.isEmpty()) {
            active=free.remove();
            active.mask=0;
            active.pass=pass;
            active.mode=mode;
            active.mark(0);
        }
    }

    boolean end(Minecraft mc,long now) throws IOException {
        long tick=mc.level.getGameTime();
        if (active!=null) {
            active.mark(5);
            active.tick=tick;
            pending.add(active);
            active=null;
        }
        while (!pending.isEmpty() && pending.peek().read(gpu)) free.add(pending.remove());
        if (now-readyAt>(fight==null?45:130)*1_000_000_000L) throw new IOException("GPU trial timeout");
        if (pass==order.length) {
            if (!pending.isEmpty()) return false;
            if (saved) return record(mc);
            Files.writeString(dir.resolve("frames.csv"),frames);
            Files.writeString(dir.resolve("gpu.csv"),gpu);
            if (fight!=null) {
                fight.save();
                if (!System.getProperty("pyrion.ffmpeg","").isBlank()) {
                    saved=true;
                    movie=new TideMovie(mc,dir.resolve("forge.mp4"));
                    var server=mc.getSingleplayerServer();
                    server.execute(() -> server.tickRateManager().setTickRate(10f));
                    firstTick=mc.player.tickCount+15;
                    System.out.println("[GPU] recording after benchmark");
                    return false;
                }
            }
            if (paired) {
                if (feet[0]<10 || feet[1]<10 || shots.size()!=18) throw new IOException("Missing parity evidence");
                Files.writeString(dir.resolve("check.csv"),"pass,input,output,boots\nmain,"+input[0]+","+output[0]+","+feet[0]
                        +"\nshadow,"+input[1]+","+output[1]+","+feet[1]+"\n");
            }
            return true;
        }
        if (last==0) {
            if (fight!=null) {
                if (now<readyAt-3_000_000_000L) fight.capture(mc,move);
                if (now<readyAt) return false;
                var rt=mc.getMainRenderTarget();
                if (rt.width!=1920 || rt.height!=1080 || !RenderPolicy.current().shaderPack()
                        || RenderBackend.golemActive(mc.level) || shadows==0 || draws==0)
                    throw new IOException("Unexpected pipeline "+draws+"/"+shadows);
                System.out.println("[GPU] live forge "+fight.status());
                last=now;
                start=tick;
                return false;
            }
            if (now<readyAt) return false;
            String audit=BossScene.audit(mc.level);
            if (paired && pass<2 && shots.size()<9*(pass+1)) {
                if (audit!=null) for(int d:new int[]{-5,0,4}) if(audit.contains("|hitDelta="+d+"|")) {
                    String name=mode+"_"+move+"_"+d;
                    if (shots.add(name)) {
                        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                            img.writeToFile(dir.resolve(name+".png"));
                        }
                        Files.writeString(dir.resolve(name+".txt"),audit);
                    }
                }
                return false;
            }
            if (audit==null || !audit.contains("|move=VAULT|age=5/")) return false;
            var rt=mc.getMainRenderTarget();
            if (rt.width!=1920 || rt.height!=1080 || RenderPolicy.current().shaderPack()==dry
                    || RenderBackend.golemActive(mc.level) || draws==0) throw new IOException("Unexpected pipeline "+audit+" draws="+draws);
            last=now;
            start=tick;
            System.out.println("[GPU] "+pass+" "+mode+" "+audit+" shadowPasses="+shadows);
            return false;
        }
        if (move==null || draws==0) throw new IOException("Missing golem renderer");
        frames.append(pass).append(',').append(mode).append(',').append(tick).append(',').append(now-last)
                .append(',').append(mainNs).append(',').append(shadowNs).append(',').append(draws)
                .append(',').append(shadows).append(',').append(move).append(',').append((now-epoch)/1_000_000).append('\n');
        last=now;
        if (fight!=null) {
            fight.frame(fightFrames++,tick,mode==Mode.SHARED,mc);
            if (fightFrames%4096==0) System.out.println("[GPU] "+fightFrames+" "+fight.status());
            if (tick-start>=800 && fightFrames%64==0) {
                last=0;
                pass=order.length;
            }
            return false;
        }
        if (tick-start<BossScene.PERIOD*(paired?2:1)) return false;
        last=0;
        if (++pass<order.length) mode=order[pass];
        readyAt=now+900_000_000L;
        return false;
    }

    private boolean record(Minecraft mc) throws IOException {
        float time=mc.player.tickCount-firstTick+mc.getTimer().getGameTimeDeltaPartialTick(false);
        if (time<0) return false;
        int due=Math.min(719,Math.round(3*time));
        while (videoFrames<=due) {
            if (videoFrames<due) repeats++;
            movie.capture(mc);
            videoFrames++;
        }
        if (videoFrames<720) return false;
        movie.close();
        movie=null;
        Files.writeString(dir.resolve("video.txt"),"fps=60 frames="+videoFrames+" repeats="+repeats+"\n");
        return true;
    }

    @Override public void close() {
        if (current!=this) return;
        if (movie!=null) try { movie.close(); } catch(IOException e) { e.printStackTrace(); }
        current=null;
        if (active!=null) free.add(active);
        free.addAll(pending);
        for (var sample:free) for (int q:sample.q) glDeleteQueries(q);
    }
}
