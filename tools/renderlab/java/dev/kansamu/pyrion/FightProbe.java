package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.minecraft.PosePalette;
import dev.kansamu.fx.minecraft.RigVertices;
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

final class FightProbe {
    final Path dir;
    final boolean reverse;
    final HashSet<String> exported=new HashSet<>();
    final StringBuilder audit=new StringBuilder("tick,move,partial,parts,boots,delta,shadow\n");
    final StringBuilder combat=new StringBuilder("frame,tick,partial,shared,hits,solves,life,boss,distance,phase\n");
    private PosePalette<Object> sample;
    private int hits,solves;
    private float partial,hp,range,elapsed;
    private int phase;
    private boolean sampling;
    private int checks;
    private float maxDelta;

    FightProbe(Path dir,String scenario) {
        this.dir=dir;
        reverse=scenario.charAt(scenario.length()-1)%2==0;
    }

    boolean begin(int frame,boolean measuring) {
        sampling=measuring;
        sample=null;
        hits=solves=0;
        // ABBA then BAAB, eight full frames per block. Change only at Pre.
        if (!measuring) return true;
        return reverse ^ (Integer.bitCount((frame/8)&7)%2!=0);
    }

    void render(ForgeGolemRenderer renderer,ForgeGolem mob,float t,PoseStack p,MultiBufferSource buffers,boolean shared,int warm) {
        partial=t;
        hp=mob.getHealth();
        phase=mob.phase();
        elapsed=mob.elapsed(t);
        range=mob.distanceTo(Minecraft.getInstance().player);
        if (!shared) {
            ForgeRig.pose(mob,t,p,new ForgeBatch(buffers),buffers);
            solves++;
            return;
        }
        var cache=renderer.cache(mob);
        if (warm==50 || warm==1901) System.out.println("[GPU] ROOT "+RenderPolicy.shadowPass()+" partial="+t
                +" tick="+mob.tickCount+" frame="+System.identityHashCode(RenderPolicy.current())+" cache="+System.identityHashCode(cache)
                +" matrix="+java.util.Arrays.toString(p.last().pose().get(new float[16]))
                +" normal="+java.util.Arrays.toString(p.last().normal().get(new float[9])));
        boolean hit=cache.render(mob,t,p,buffers);
        if (hit) hits++; else solves++;
        if (sampling) return;
        if (warm%37==0) check(mob,t,p,cache.entries);
        if (!RenderPolicy.shadowPass()) sample=cache.entries;
    }

    private void check(ForgeGolem mob,float t,PoseStack p,PosePalette<Object> stream) {
        // Re-solve with the actual pass root. Suppress all writes to the framebuffer.
        var ref=new PosePalette<Object>();
        ref.begin(this,mob.tickCount,t,p.last());
        ForgeRig.pose(mob,t,p,new ForgePose(ref));
        ref.finish();
        if (ref.size()!=stream.size()) throw new IllegalStateException("Pose count mismatch");
        int boots=0;
        float delta=0;
        for (int i=0;i<stream.size();i++) {
            if (!ref.key(i).equals(stream.key(i))) throw new IllegalStateException("Pose order mismatch");
            if (stream.key(i)==ForgeRig.BOOT) boots++;
            var actual=ForgePose.Cache.transform(p.last(),stream.pose(i));
            for (int j=0;j<16;j++) delta=Math.max(delta,Math.abs(ref.pose(i).pose().get(j/4,j%4)-actual.pose().get(j/4,j%4)));
            for (int j=0;j<9;j++) delta=Math.max(delta,Math.abs(ref.pose(i).normal().get(j/3,j%3)-actual.normal().get(j/3,j%3)));
        }
        if (boots!=2 || !(delta<.0001f)) throw new IllegalStateException("Invalid replay boots="+boots+" delta="+delta);
        maxDelta=Math.max(maxDelta,delta);
        checks++;
        audit.append(mob.tickCount).append(',').append(mob.move()).append(',').append(t).append(',').append(stream.size())
                .append(',').append(boots).append(',').append(delta).append(',').append(RenderPolicy.shadowPass()?1:0).append('\n');
    }

    void capture(Minecraft mc,WardenMove move) throws IOException {
        if (sample==null || move==null || elapsed<5 && move!=WardenMove.IDLE || exported.size()>=6) return;
        if (!exported.add(move.name())) return;
        try (var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(dir.resolve(move+".png"));
        }
        try (var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(dir.resolve(move+".skin"))))) {
            int parts=0;
            for(int i=0;i<sample.size();i++) if (sample.key(i) instanceof MachineAnimation.Part) parts++;
            out.writeInt(0x50595231);
            out.writeInt(parts);
            var v=new Vector3f();
            for (int i=0;i<sample.size();i++) if (sample.key(i) instanceof MachineAnimation.Part part) {
                var pose=sample.pose(i);
                var src=new RigVertices();
                part.draw(new PoseStack(),src,0x00b00090,OverlayTexture.NO_OVERLAY);
                for(float f:pose.pose().get(new float[16])) out.writeFloat(f);
                for(float f:pose.normal().get(new float[9])) out.writeFloat(f);
                out.writeInt(src.vertexCount());
                for (int k=0;k<src.vertexCount();k++) {
                    write(out,v.set(src.x(k),src.y(k),src.z(k)));
                    write(out,v.set(src.normalX(k),src.normalY(k),src.normalZ(k)));
                    write(out,pose.pose().transformPosition(v.set(src.x(k),src.y(k),src.z(k))));
                    write(out,pose.transformNormal(src.normalX(k),src.normalY(k),src.normalZ(k),v));
                }
            }
        }
    }
    private static void write(DataOutputStream out,Vector3f v) throws IOException {
        out.writeFloat(v.x); out.writeFloat(v.y); out.writeFloat(v.z);
    }
    void frame(int n,long tick,boolean shared,Minecraft mc) {
        combat.append(n).append(',').append(tick).append(',').append(partial).append(',').append(shared?1:0).append(',')
                .append(hits).append(',').append(solves).append(',').append(mc.player.getHealth()).append(',').append(hp)
                .append(',').append(range).append(',').append(phase).append('\n');
    }
    String status() { return "checks="+checks+" delta="+maxDelta+" hits="+hits+" solves="+solves+" hp="+hp; }
    void save() throws IOException {
        Files.writeString(dir.resolve("parity.csv"),audit);
        Files.writeString(dir.resolve("combat.csv"),combat);
    }
}
