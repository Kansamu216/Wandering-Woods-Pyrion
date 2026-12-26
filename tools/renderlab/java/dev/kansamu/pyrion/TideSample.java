package dev.kansamu.pyrion;

import dev.engine_room.flywheel.api.backend.Backend;
import dev.engine_room.flywheel.api.backend.BackendManager;
import dev.engine_room.flywheel.lib.util.ShadersModHelper;
import dev.kansamu.fx.FxBatch;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** One warm world, full loops ABBA, then optionally record outside benchmark windows. */
final class TideSample implements AutoCloseable {
    private final Path dir;
    private final boolean movie, scout;
    private final long created=System.nanoTime();
    private final StringBuilder rows=new StringBuilder("run,mode,phase,frame_ns,actors,surface,glow,shadowActors,shadowSurface,shadowGlow\n");
    private final StringBuilder record=new StringBuilder("clip,frame,phase,partial,repeat\n");
    private int phase=-1, prev=-1, run=-1, index;
    private int clipStart;
    private final int[] count = new int[6];
    private long last;
    private TideMovie clip;
    private final Field surface,light,vertices;
    private boolean finished;

    TideSample(Path dir,String scenario) throws ReflectiveOperationException {
        this.dir=dir;
        movie=scenario.startsWith("movie");
        scout=scenario.startsWith("scout");
        surface=FxBatch.class.getDeclaredField("surface");
        light=FxBatch.class.getDeclaredField("light");
        vertices=surface.getType().getDeclaredField("count");
        surface.setAccessible(true);
        light.setAccessible(true);
        vertices.setAccessible(true);
        LossaDuetRenderer.probe=this::observe;
        select(Minecraft.getInstance(),true);
    }

    private void select(Minecraft mc,boolean pixel) {
        LossaDuetRenderer.compact=pixel;
        mc.getWindow().setTitle("Pyrion  |  沉城实测  |  "+(pixel?"新版 PIXEL":"旧版 对照组")+
                (movie?"  |  录制采样中":scout?"  |  实景检查":"  |  性能采样"));
    }

    private void observe(FxBatch batch,Boolean shadow) {
        int k=shadow?3:0;
        try {
            count[k]++;
            count[k+1]+=vertices.getInt(surface.get(batch))/4;
            count[k+2]+=vertices.getInt(light.get(batch))/4;
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    void prepare(Minecraft mc) {
        java.util.Arrays.fill(count,0);
        prev=phase;
        phase=TideScene.phase(mc.level);
        if (phase<0) return;
        if (prev>380 && phase<10 && System.nanoTime()-created>10_000_000_000L) {
            ++run;
            clipStart=mc.player.tickCount;
            select(mc,scout || run==1 || run==2);
            System.out.println("[LAB] loop "+run+" compact="+LossaDuetRenderer.compact);
        }
    }

    boolean frame(Minecraft mc,long now) throws IOException {
        if (now-created>300_000_000_000L) throw new IOException("Stopped timeline "+prev+"/"+phase);
        if (phase<0) throw new IOException("Lost spirits");
        if (prev!=phase && phase%100==0 && run<0) System.out.println("[LAB] warming "+phase+" entities="+count[0]);
        if (run<0 && now-created>5_000_000_000L && !Files.exists(dir.resolve("scene.txt"))) {
            var rt=mc.getMainRenderTarget();
            var backend=Backend.REGISTRY.getId(BackendManager.currentBackend());
            var info=mc.level.dimension().location()+" camera="+mc.gameRenderer.getMainCamera().getPosition()
                    +" yaw="+TideScene.YAW+" pitch="+TideScene.PITCH+" size="+rt.width+"x"+rt.height
                    +" pack="+ShadersModHelper.isShaderPackInUse()+" backend="+backend
                    +" quality="+RenderPolicy.current().quality()+" fluid="+mc.gameRenderer.getMainCamera().getFluidInCamera()
                    +" nightVision="+mc.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
            System.out.println("[LAB] "+info);
            Files.writeString(dir.resolve("scene.txt"),info);
            shot(mc,"warm");
        }
        if (scout && now-created>6_000_000_000L && prev!=phase && (phase%20==0 || phase==28 || phase==132 || phase==151 || phase==269 || phase==226 || phase==101 || phase==31)) {
            System.out.println("[LAB] view "+phase+" "+java.util.Arrays.toString(count));
            shot(mc,"view-"+phase);
        }
        if (scout) return now-created>27_000_000_000L;
        if (run<0) {
            if (movie && clip==null && now-created>6_000_000_000L) open(mc,"before");
            last=now;
            return false;
        }
        if (!movie) {
            if (run==4) {
                Files.writeString(dir.resolve("tide.csv"),rows);
                return true;
            }
            rows.append(run).append(',').append(LossaDuetRenderer.compact?"after":"before").append(',')
                    .append(phase).append(',').append(now-last);
            for (var value:count) rows.append(',').append(value);
            rows.append('\n');
            last=now;
            return false;
        }
        if (run>=3) {
            finish(mc,1);
            Files.writeString(dir.resolve("record.csv"),record);
            return true;
        }
        if (run==1 && !finished) {
            finish(mc,0);
            finished=true;
            open(mc,"after");
        }
        if (run==1) return false; // Let the muxer close between clips without losing the next opening.
        float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);
        // Entity move ages reset separately at each hand-off. Sample the continuous client clock.
        int due=Math.min(1199,Math.round(3*(mc.player.tickCount-clipStart+partial)));
        if (due>=index) {
            while (index<=due) {
                record.append(run/2).append(',').append(index++).append(',').append(phase).append(',')
                        .append(partial).append(',').append(index<=due?1:0).append('\n');
                clip.capture(mc);
            }
        }
        return false;
    }
    private void shot(Minecraft mc,String name) throws IOException {
        try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(dir.resolve(name+".png"));
        }
    }
    private void open(Minecraft mc,String name) throws IOException {
        index=0;
        clip=new TideMovie(mc,dir.resolve(name+".mp4"));
    }
    private void finish(Minecraft mc,int loop) throws IOException {
        if (index<1194) throw new IOException("Recording fell behind "+index);
        while (index<1200) {
            record.append(loop).append(',').append(index++).append(",399,1,1\n");
            clip.capture(mc);
        }
        clip.close();
        clip=null;
    }
    @Override public void close() throws IOException {
        LossaDuetRenderer.probe=null;
        LossaDuetRenderer.compact=true;
        if (clip!=null) clip.close();
    }
}
