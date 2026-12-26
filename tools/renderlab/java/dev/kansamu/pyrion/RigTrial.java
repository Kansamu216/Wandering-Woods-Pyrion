package dev.kansamu.pyrion;

import dev.engine_room.flywheel.api.backend.Backend;
import dev.engine_room.flywheel.api.backend.BackendManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import static dev.kansamu.pyrion.RenderConfig.GolemRender.*;

/** Paired shader trials. First cycle per mode is for validation only. */
final class RigTrial {
    static volatile boolean tree, probe;
    private final String[] order;
    private final Path dir;
    private final HashSet<String> shots = new HashSet<>();
    private final StringBuilder rows = new StringBuilder("pass,mode,ns,tick\n");
    private int pass;
    private long entered, last, startTick, startFrame, sample0, dirty0, spans0;
    private boolean ready;

    RigTrial(Path dir, String scenario) {
        this.dir=dir;
        // Balance first/last and middle positions across two consecutive runs.
        order = scenario.charAt(scenario.length()-1)%2==1
                ? new String[]{"tree","flat","original","baked","baked","original","flat","tree"}
                : new String[]{"baked","original","flat","tree","tree","flat","original","baked"};
        select();
    }

    private void select() {
        String mode=order[pass];
        tree=mode.equals("tree");
        probe=pass<4 && (tree || mode.equals("flat"));
        RenderConfig.GOLEM.set(switch(mode) {
            case "original" -> BATCHED;
            case "baked" -> AUTO;
            default -> INSTANCED;
        });
        last=0;
        ready=false;
        shots.clear();
        sample0=RigVisual.samples; dirty0=RigVisual.dirty; spans0=RigVisual.spans;
        entered=System.nanoTime();
        System.out.println("[RIG] warmup "+pass+" "+mode+" period="+BossScene.PERIOD);
    }

    boolean frame(Minecraft mc,long now) throws IOException {
        long tick=mc.level.getGameTime();
        String mode=order[pass];
        if (probe && tree && !(RigVisual.matrixError<0.0001f))
            throw new IOException("Leg transform mismatch "+RigVisual.matrixPart+" "+RigVisual.matrixSample);
        if (now-entered>55_000_000_000L) throw new IOException("Trial timeout "+mode+" "+shots);
        if (last==0) {
            if (now-entered< (pass==0 ? 5_000_000_000L : 1_500_000_000L)) return false;
            var audit=BossScene.audit(mc.level);
            if (audit==null) return false;
            if (pass<4 && shots.size()<9) {
                for (int offset : new int[]{-5,0,4}) {
                    if (!audit.contains("|hitDelta="+offset+"|")) continue;
                    String name=mode+"_"+audit.split("[|]")[1].substring(5)+"_"+offset;
                    if (shots.add(name)) {
                        try (var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                            image.writeToFile(dir.resolve(name+".png"));
                        }
                        Files.writeString(dir.resolve(name+".txt"),audit);
                    }
                }
                return false;
            }
            if (!ready) {
                if (probe && RigVisual.samples==sample0) throw new IOException("No instance samples for "+mode);
                if (probe && tree && (RigVisual.legChecks<10 || RigVisual.vertices==0 ||
                        !(RigVisual.vertexError<0.0001f) || !(RigVisual.normalError<0.0001f)))
                    throw new IOException("Rig parity check failed");
                probe=false;
                ready=true;
                if (RigVisual.samples>sample0) {
                    var data=mode+" sampled="+(RigVisual.samples-sample0)+" dirty="+(RigVisual.dirty-dirty0)
                            +" spans="+(RigVisual.spans-spans0)+" legs="+RigVisual.legChecks+" matrix="+RigVisual.matrixError
                            +" parts="+RigVisual.validated+" vertices="+RigVisual.vertices
                            +" position="+RigVisual.vertexError+" normal="+RigVisual.normalError
                            +" matrixPart="+RigVisual.matrixPart+" "+RigVisual.matrixSample
                            +" slots="+java.util.Arrays.toString(RigVisual.slotErrors);
                    Files.writeString(dir.resolve(mode+".txt"),data);
                    System.out.println("[RIG] "+data);
                }
                return false;
            }
            if (!audit.contains("|move=VAULT|age=5/")) return false;
            var rt=mc.getMainRenderTarget();
            boolean instanced=tree || mode.equals("flat");
            if (rt.width!=1920 || rt.height!=1080 || !RenderPolicy.current().shaderPack()
                    || RenderBackend.golemActive(mc.level)!=instanced
                    || !"irisflw:iris_instancing".equals(String.valueOf(Backend.REGISTRY.getId(BackendManager.currentBackend()))))
                throw new IOException("Unexpected backend "+audit);
            last=now;
            startTick=tick;
            startFrame=RigVisual.frames;
            System.out.println("[RIG] sampling "+mode+" "+audit);
            return false;
        }
        rows.append(pass).append(',').append(mode).append(',').append(now-last).append(',').append(tick).append('\n');
        last=now;
        if (tick-startTick<2*BossScene.PERIOD) return false;
        if (RigVisual.frames==startFrame) throw new IOException("Visual did not execute");
        Files.writeString(dir.resolve("rig.csv"),rows);
        if (++pass<order.length) { select(); return false; }
        return true;
    }
}
