package dev.kansamu.pyrion;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;

/** Tests the resources actually visible to the game. Never packaged. */
final class ArtTrial {
    private static final String mode = System.getProperty("pyrion.artTrial");
    private static String first;
    private static long reload;
    static void mark(String stage) {
        if (mode == null) return;
        var runtime = ManagementFactory.getRuntimeMXBean();
        long now = runtime.getUptime();
        if ("reload".equals(stage)) reload = now;
        System.out.println("[ART] " + mode + " " + stage + " uptime=" + now
            + " heap=" + ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed()
            + " pid=" + ProcessHandle.current().pid() + " reload_ms=" + (reload == 0 ? 0 : now - reload));
    }

    static void validate(Minecraft client) throws IOException {
        if (mode == null) return;
        var manager = client.getResourceManager();
        MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (java.security.NoSuchAlgorithmException ex) { throw new AssertionError(ex); }
        int count = 0, protectedCount = 0;
        for (String folder : new String[]{"models","textures"}) {
            var contents = new TreeMap<>(manager.listResources(folder, id -> id.getNamespace().equals(Pyrion.ID)));
            for (var entry : contents.entrySet()) {
                var resource = entry.getValue();
                if (resource.sourcePackId().equals("pyrion:protected_resources")) protectedCount++;
                digest.update(entry.getKey().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                try (var stream = resource.open()) { digest.update(stream.readAllBytes()); }
                count++;
            }
        }
        // The resource manager folds .mcmeta into the texture instead of enumerating it.
        for (String name : new String[]{"pyrion_flow", "pyrion_still"}) {
            var texture = manager.getResourceOrThrow(Pyrion.id("textures/block/" + name + ".png"));
            if (texture.metadata().getSection(net.minecraft.client.resources.metadata.animation.AnimationMetadataSection.SERIALIZER).isEmpty())
                throw new IOException("Missing animation metadata " + name);
        }
        var hash = HexFormat.of().formatHex(digest.digest());
        System.out.println("[ART] visible=" + count + " protected=" + protectedCount + " sha256=" + hash);
        if (count == 0 || (mode.equals("sealed") ? count != protectedCount : protectedCount != 0)
                || first != null && !first.equals(hash)) throw new IOException("Unexpected art resources");
        first = hash;
    }
}
