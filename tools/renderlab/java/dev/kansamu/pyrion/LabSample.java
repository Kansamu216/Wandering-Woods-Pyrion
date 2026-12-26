package dev.kansamu.pyrion;

import dev.engine_room.flywheel.api.backend.Backend;
import dev.engine_room.flywheel.api.backend.BackendManager;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.util.ShadersModHelper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** Post-frame wall times, with all disk I/O and image readback outside the measured interval. */
final class LabSample {
    private final Path dir;
    private final String name;
    private final StringBuilder rows = new StringBuilder("frame_ns,tick,backend,pack,active,blocks,entities\n");
    private final HashSet<String> captured = new HashSet<>();
    private long warmup, start, last, end;
    private FlywheelProbe probe;

    LabSample(Path dir, String name) {
        this.dir = dir;
        this.name = name;
    }

    boolean frame(Minecraft mc, long now) throws IOException {
        if (warmup == 0) {
            warmup = now;
            if (name.equals("workshop") && RenderBackend.active(mc.level)) probe = new FlywheelProbe(mc.level);
        }
        if (now - warmup < 12_000_000_000L) return false;
        if (start == 0) {
            if (probe != null) probe.verify();
            var rt = mc.getMainRenderTarget();
            if (rt.width != 1920 || rt.height != 1080) throw new IOException("Resolution "+rt.width+"x"+rt.height);
            System.out.println("[LAB] sampling "+name+" "+rt.width+"x"+rt.height);
            last = start = now;
            return false;
        }
        if (end == 0) {
            var manager = VisualizationManager.get(mc.level);
            rows.append(now-last).append(',').append(mc.level.getGameTime()).append(',')
                    .append(Backend.REGISTRY.getId(BackendManager.currentBackend())).append(',')
                    .append(ShadersModHelper.isShaderPackInUse()).append(',').append(RenderBackend.active(mc.level))
                    .append(',').append(manager == null ? 0 : manager.blockEntities().visualCount())
                    .append(',').append(manager == null ? 0 : manager.entities().visualCount()).append('\n');
            last = now;
            if (now-start < 17_700_000_000L) return false;
            end = now;
            Files.writeString(dir.resolve(name+".csv"),rows);
            System.out.println("[LAB] "+name+" frames complete");
        }
        if (name.equals("workshop")) {
            capture(mc, name);
            return true;
        }
        String audit = BossScene.audit(mc.level);
        if (audit == null || now-end > 15_000_000_000L) throw new IOException("Incomplete captures "+captured);
        for (int delta : new int[]{-5, 0, 4}) {
            if (audit.contains("|hitDelta="+delta+"|")) {
                String shot = audit.split("[|]")[1].substring(5)+"_"+delta;
                if (captured.add(shot)) {
                    capture(mc, shot);
                    Files.writeString(dir.resolve(shot+".txt"),audit);
                }
            }
        }
        return captured.size()==9;
    }

    private void capture(Minecraft mc, String file) throws IOException {
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(dir.resolve(file+".png"));
        }
    }
}
