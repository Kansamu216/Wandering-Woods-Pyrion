package dev.kansamu.pyrion;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.phys.Vec3;

/** Wall-clock camera, not frame-driven, so a slower backend still travels the same route. */
final class RouteTrial implements AutoCloseable {
    private record Key(double time, double x, double y, double z, float yaw, float pitch, String zone) {}
    private static final Key[] PATH = {
        new Key(0, .5,-9,64.5,180,23,"wide"),
        new Key(4, -10,-10,63,187,22,"travel"),
        new Key(8, -31,-59,43,190,6,"models"),
        new Key(23, 31,-59,43,190,6,"travel"),
        new Key(26, 38,-56.5,29,170,5,"moving"),
        new Key(29, 18,-56.5,29,170,5,"belts"),
        new Key(31, 10,-58,29,170,15,"belts"),
        new Key(34, -12,-58,29,170,15,"steam"),
        new Key(37, -34,-57,29,170,10,"travel"),
        new Key(42, .5,-9,64.5,180,23,"wide")
    };
    private static final int LENGTH=42;
    private static final Key[] PHOTOS={
        new Key(0,-34,-57,30,180,10,"steam"),
        new Key(0,2,-57.5,30,180,18,"belts"),
        new Key(0,35,-56,30,180,6,"moving"),
        new Key(0,-25,-59,43,180,3,"west"),
        new Key(0,-19,-59,43,180,3,"mixer"),
        new Key(0,-12,-59,44,180,3,"left"),
        new Key(0,-5,-59,43,180,3,"middle"),
        new Key(0,1,-59,43,180,3,"assembly"),
        new Key(0,8,-59,44,180,3,"right"),
        new Key(0,15,-57,45,180,1,"east"),
        new Key(0,21,-59,43,180,1,"filter"),
        new Key(0,27,-57,45,180,1,"end"),
        new Key(0,.5,-9,64.5,180,23,"wide")
    };
    private final Path dir;
    private final int laps;
    private final AtomicLong ticks=new AtomicLong(),slowTicks=new AtomicLong();
    private final RouteMemory memory;
    private final BufferedWriter frames,stats;
    private long epoch,last,next,photoTime;
    private int photo=-1;
    private String zone="wide";
    private Method mirror,saved;

    RouteTrial(Path dir) throws IOException {
        this.dir=dir;
        laps=Integer.parseInt(Files.readString(dir.resolve("../laps.txt")).trim());
        frames=Files.newBufferedWriter(dir.resolve("tour.csv"));
        frames.write("elapsed_ns,zone,frame_ns,main,shadow,main_ns,shadow_ns\n");
        stats=Files.newBufferedWriter(dir.resolve("engine.csv"));
        stats.write("seconds,mirrorBytes,savedSectionBytes,ticks,slowTicks\n");
        memory=new RouteMemory(dir.resolve("memory.csv"));
        try {
            Class<?> backend=Class.forName("dev.kansamu.link.iris.backend.PyrionBackend");
            mirror=backend.getMethod("mirrorBytes");
            saved=backend.getMethod("savedSectionBytes");
        } catch (ReflectiveOperationException ignored) {}
    }
    void tick(long ns) {
        if (ns>50_000_000L) slowTicks.incrementAndGet();
        ticks.incrementAndGet();
    }
    private void sample(double elapsed) throws IOException {
        memory.sample(elapsed);
        try {
            stats.write(elapsed+","+(mirror==null?-1:mirror.invoke(null))+","+(saved==null?-1:saved.invoke(null))
                    +","+ticks.get()+","+slowTicks.get()+"\n");
        } catch (ReflectiveOperationException ex) { throw new IOException(ex); }
        stats.flush();
    }
    void start() throws IOException {
        sample(0);
        epoch=last=System.nanoTime();
        next=epoch+1_000_000_000L;
    }
    void move(Minecraft mc,Vec3 view) {
        if (epoch==0) { mc.player.moveTo(view,180,23); return; }
        if (photo>=0) {
            Key p=PHOTOS[photo];
            mc.player.moveTo(p.x,p.y,p.z,p.yaw,p.pitch);
            return;
        }
        double t=((System.nanoTime()-epoch)*1e-9)%LENGTH;
        int i=1;
        while(PATH[i].time<t) i++;
        Key a=PATH[i-1],b=PATH[i];
        zone=a.zone;
        double f=(t-a.time)/(b.time-a.time);
        if(zone.equals("travel")) f=f*f*(3-2*f);
        mc.player.moveTo(a.x+f*(b.x-a.x),a.y+f*(b.y-a.y),a.z+f*(b.z-a.z),
                a.yaw+(float)f*(b.yaw-a.yaw),a.pitch+(float)f*(b.pitch-a.pitch));
    }
    boolean frame(Minecraft mc,long now,int draws,int shadows,long mainNs,long shadowNs) throws IOException {
        if (photo>=0) {
            if (now-photoTime<700_000_000L) return false;
            try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(dir.resolve(PHOTOS[photo].zone+".png"));
            }
            photoTime=System.nanoTime();
            return ++photo==PHOTOS.length;
        }
        long t=now-epoch;
        frames.write(t+","+zone+","+(now-last)+","+draws+","+shadows+","+mainNs+","+shadowNs+"\n");
        last=now;
        if (now>=next || t>=LENGTH*laps*1_000_000_000L) {
            sample(t*1e-9);
            next+=1_000_000_000L;
        }
        if (t>=LENGTH*laps*1_000_000_000L) {
            frames.flush();
            photo=0;
            photoTime=now;
        }
        return false;
    }
    public void close() {
        try (frames; stats; memory) {} catch(IOException ex) { throw new UncheckedIOException(ex); }
    }
}
