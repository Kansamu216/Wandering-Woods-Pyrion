package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.api.backend.Backend;
import dev.engine_room.flywheel.api.backend.BackendManager;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.*;
import static org.lwjgl.opengl.GL33C.*;

final class MillTrial implements AutoCloseable {
    private static volatile MillTrial current;
    private enum Mode { FULL, NO_OVERLAY, NO_SHADOW_OVERLAY, NEXT }
    private final Path dir;
    private final MillScene scene;
    private final boolean dry,fallback;
    private final String expectedBackend;
    private long closeStart;
    private int closeFrames;
    private final Mode[] sequence;
    private final long epoch=System.nanoTime();
    private final StringBuilder frames=new StringBuilder("frame,mode,tick,frame_ns,main_ns,shadow_ns,draws,shadows\n");
    private final StringBuilder gpu=new StringBuilder("frame,mode,sky,entities,blocks,weather,end\n");
    private final StringBuffer ticks=new StringBuffer("tick,ns\n");
    private final ArrayDeque<Sample> free=new ArrayDeque<>(),pending=new ArrayDeque<>();
    private Sample active;
    private volatile boolean timing;
    private Mode mode=Mode.FULL;
    private int frame,draws,shadows;
    private long last,mainNs,shadowNs;
    private String initial;
    private MillScene.Output before;
    final RouteTrial route;

    static void tick(int tick,long ns) {
        var r=current;
        if (r!=null && r.route!=null) r.route.tick(ns);
        if (r!=null && r.timing) synchronized(r.ticks) { r.ticks.append(tick).append(',').append(ns).append('\n'); }
    }
    static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(Pyrion.FORGING_BE.get(),ctx->new Overlay());
    }
    private static final class Overlay implements BlockEntityRenderer<ForgingTable> {
        final WorkshopRenderer<ForgingTable> original=new WorkshopRenderer<>();
        @Override public int getViewDistance() { return original.getViewDistance(); }
        @Override public AABB getRenderBoundingBox(ForgingTable table) { return original.getRenderBoundingBox(table); }
        @Override public void render(ForgingTable table,float partial,PoseStack p,MultiBufferSource out,int light,int overlay) {
            var trial=current;
            if (trial==null) { original.render(table,partial,p,out,light,overlay); return; }
            boolean shadow=RenderPolicy.shadowPass();
            if (shadow) trial.shadows++; else trial.draws++;
            if (trial.mode==Mode.NO_OVERLAY || shadow && trial.mode==Mode.NO_SHADOW_OVERLAY) return;
            long start=System.nanoTime();
            original.render(table,partial,p,out,light,overlay);
            if(shadow) trial.shadowNs+=System.nanoTime()-start;
            else trial.mainNs+=System.nanoTime()-start;
        }
    }

    MillTrial(Path dir,String name,MillScene scene) throws IOException {
        this.dir=dir;
        this.scene=scene;
        route=scene.tour?new RouteTrial(dir):null;
        if (scene.nativeLine) System.out.println("[MILL] verified vertices="+MillCheck.verify());
        dry=name.startsWith("milldry");
        fallback=name.startsWith("millfallback");
        expectedBackend=switch (name.replaceFirst("[0-9]+$","")) {
            case "milllive","millboth","millxlive","millxref" -> "irisflw:iris_instancing";
            case "millpyrion","millxpyrion","millxbase","millxwalk" -> "pyrion:iris_instancing";
            case "millfallback" -> "flywheel:off";
            default -> null;
        };
        sequence=name.matches("mill[0-9]+")?new Mode[]{Mode.FULL,Mode.NO_OVERLAY,Mode.NO_SHADOW_OVERLAY,
                Mode.NO_SHADOW_OVERLAY,Mode.NO_OVERLAY,Mode.FULL}:name.startsWith("millpair")
                ?new Mode[]{Mode.FULL,Mode.NEXT,Mode.NEXT,Mode.FULL,Mode.NEXT,Mode.FULL,Mode.FULL,Mode.NEXT}:new Mode[]{Mode.FULL};
        if (name.startsWith("millpair") && name.charAt(name.length()-1)%2==0)
            for(int i=0;i<sequence.length;i++) sequence[i]=sequence[i]==Mode.FULL?Mode.NEXT:Mode.FULL;
        for (int i=0;i<24;i++) free.add(new Sample());
        current=this;
    }
    static final class Sample {
        final int[] q=new int[6];
        int mask,frame;
        Mode mode;
        Sample(){ glGenQueries(q); }
        void mark(int slot) {
            if((mask&(1<<slot))!=0) return;
            mask|=1<<slot;
            glQueryCounter(q[slot],GL_TIMESTAMP);
        }
        boolean read(StringBuilder csv) {
            if(glGetQueryObjecti(q[5],GL_QUERY_RESULT_AVAILABLE)==0) return false;
            long start=glGetQueryObjectui64(q[0],GL_QUERY_RESULT);
            csv.append(frame).append(',').append(mode);
            for(int i=1;i<6;i++) csv.append(',').append((mask&(1<<i))==0?-1:glGetQueryObjectui64(q[i],GL_QUERY_RESULT)-start);
            csv.append('\n');
            return true;
        }
    }
    static void stage(RenderLevelStageEvent e) {
        var trial=current;
        if (trial==null || trial.active==null || RenderPolicy.shadowPass()) return;
        var s=e.getStage();
        if (s==AFTER_SKY) trial.active.mark(1);
        if (s==AFTER_ENTITIES) trial.active.mark(2);
        if (s==AFTER_BLOCK_ENTITIES) trial.active.mark(3);
        if (s==AFTER_WEATHER) trial.active.mark(4);
    }
    void begin() {
        draws=shadows=0;
        mainNs=shadowNs=0;
        mode=timing?sequence[(frame/10)%sequence.length]:Mode.FULL;
        RenderBackend.instanceBillets=mode==Mode.NEXT || !timing || sequence.length==1;
        if(timing && frame%7==0 && !free.isEmpty()) {
            active=free.remove();
            active.mask=0;
            active.frame=frame;
            active.mode=mode;
            active.mark(0);
        }
    }
    private int shot;
    net.minecraft.world.phys.Vec3 inspection() {
        return new net.minecraft.world.phys.Vec3(switch(shot) {case 1 -> -34; case 2 -> 35; default -> 0;},-50,39);
    }
    boolean closeUp() { return closeStart!=0; }
    private java.util.concurrent.CompletableFuture<Void> reload;
    private long restored;
    boolean reloading() { return reload!=null; }
    private String status(Minecraft mc) throws IOException {
        var rt=mc.getMainRenderTarget();
        var manager=VisualizationManager.get(mc.level);
        int visuals=manager==null?0:manager.blockEntities().visualCount();
        String backend=String.valueOf(Backend.REGISTRY.getId(BackendManager.currentBackend()));
        int expectedVisuals=fallback?0:840;
        if (expectedBackend!=null && (!expectedBackend.equals(backend) || (scene.large?visuals<scene.count*7:visuals!=expectedVisuals)))
            throw new IOException("Expected backend="+expectedBackend+" visuals="+expectedVisuals
                    +", got backend="+backend+" visuals="+visuals);
        String audit=scene.audit(mc.level);
        if (rt.width!=1920 || rt.height!=1080 || dry==RenderPolicy.current().shaderPack() ||
                RenderBackend.active(mc.level)==fallback || !fallback && manager==null || audit==null
                || scene.nativeLine && (draws==0 || !dry && shadows==0 && route==null))
            throw new IOException("Invalid mill "+audit+" passes="+draws+"/"+shadows);
        return audit+" passes="+draws+"/"+shadows+" visuals="+visuals
            +" backend="+backend+" pack="+!dry+" quality="+RenderPolicy.current().quality();
    }
    boolean end(Minecraft mc,long now) throws IOException {
        if (route!=null) {
            if (before==null) {
                if(now-epoch<12_000_000_000L) return false;
                initial=status(mc);
                before=scene.output();
                System.out.println("[TOUR] begin "+initial);
                route.start();
            } else if (route.frame(mc,now,draws,shadows,mainNs,shadowNs)) {
                String end=status(mc);
                var after=scene.output();
                if (after.plates()<=before.plates() || after.sheets()<=before.sheets())
                    throw new IOException("Production stopped");
                Files.writeString(dir.resolve("mill.txt"),glGetString(GL_RENDERER)+"\n"+initial+"\n"+end+"\n");
                System.out.println("[TOUR] complete "+end);
                return true;
            }
            return false;
        }
        if(active!=null) {
            active.mark(5);
            pending.add(active);
            active=null;
        }
        while(!pending.isEmpty() && pending.peek().read(gpu)) free.add(pending.remove());
        if(now-epoch>80_000_000_000L) throw new IOException("Mill timeout");
        if (reloading()) {
            if (!reload.isDone() || mc.getOverlay()!=null) return false;
            reload.join();
            if (restored==0) {
                restored=now;
                ArtTrial.mark("restored");
                ArtTrial.validate(mc);
            }
            if (now-restored<4_000_000_000L) return false;
            String state=status(mc);
            Files.writeString(dir.resolve("reload.txt"),state+"\n");
            try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(dir.resolve("reload.png")); }
            System.out.println("[MILL] reload OK "+state);
            return true;
        }
        if (closeUp()) {
            if (++closeFrames<40 || now-closeStart<3_000_000_000L) return false;
            try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(dir.resolve(shot==1?"steam.png":shot==2?"moving.png":"close.png")); }
            System.out.println("[MILL] close.png");
            if (scene.large) {
                if(++shot>=3) return true;
                closeFrames=0;
                closeStart=now;
                return false;
            }
            if ("pyrion:iris_instancing".equals(expectedBackend)) {
                // Rebuild the client resources outside the measured GPU window, back at the wide view.
                closeStart=0;
                ArtTrial.mark("reload");
                reload=mc.reloadResourcePacks();
                reload.thenRun(() -> ArtTrial.mark("ready"));
                return false;
            }
            return true;
        }
        if (last==0) {
            if(now-epoch<(scene.large?15:10)*1_000_000_000L) return false;
            initial=status(mc);
            System.out.println("[MILL] sampling "+initial);
            ArtTrial.mark("sample");
            before=scene.output();
            last=now;
            timing=true;
            return false;
        }
        if (timing) {
            frames.append(frame++).append(',').append(mode).append(',').append(mc.level.getGameTime()).append(',').append(now-last)
                .append(',').append(mainNs).append(',').append(shadowNs).append(',').append(draws).append(',').append(shadows).append('\n');
            last=now;
            if(now-epoch>(scene.large?35:sequence.length>1?34:25)*1_000_000_000L && frame%(10*sequence.length)==0) timing=false;
            return false;
        }
        if(!pending.isEmpty()) return false;
        String end=status(mc);
        var after=scene.output();
        if (scene.nativeLine && after.plates()<=before.plates() || scene.create && after.sheets()<=before.sheets())
            throw new IOException("Production stopped");
        Files.writeString(dir.resolve("mill.txt"),glGetString(GL_RENDERER)+"\n"+initial+"\n"+end+"\n");
        Files.writeString(dir.resolve("frames.csv"),frames);
        Files.writeString(dir.resolve("gpu.csv"),gpu);
        Files.writeString(dir.resolve("ticks.csv"),ticks);
        try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(dir.resolve("mill.png")); }
        System.out.println("[MILL] complete "+end);
        ArtTrial.mark("end");
        if (expectedBackend!=null) {
            // Timing, pending GPU samples and the wide shot are all finished.
            closeStart=System.nanoTime();
            return false;
        }
        return true;
    }
    @Override public void close() {
        if(current!=this) return;
        current=null;
        if(route!=null) route.close();
        RenderBackend.instanceBillets=true;
        free.addAll(pending);
        if(active!=null) free.add(active);
        for(var sample:free) glDeleteQueries(sample.q);
    }
}
