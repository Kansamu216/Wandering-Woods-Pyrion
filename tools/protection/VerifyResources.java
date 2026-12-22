package dev.kansamu.pyrion.protection;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipFile;
import javax.crypto.AEADBadTagException;

/** Verifies the public mod against its pinned archive without writing loose assets. */
public final class VerifyResources {
    public static void main(String[] args) throws Exception {
        try (var jar = new ZipFile(args[0])) {
            if (jar.stream().anyMatch(e -> e.getName().startsWith("assets/") || e.getName().startsWith("data/")))
                throw new IOException("Unexpected loose resources in mod JAR");
            for (String path : List.of(AssetArchive.FILE, "dev/kansamu/pyrion/protection/ProtectedArt.class",
                    "dev/kansamu/pyrion/protection/AssetArchive.class"))
                if (jar.getEntry(path) == null) throw new IOException("Missing " + path);
            byte[] blob;
            try (var in = jar.getInputStream(jar.getEntry(AssetArchive.FILE))) {
                blob = in.readAllBytes();
            }
            if (!Arrays.equals(blob, Files.readAllBytes(Path.of(args[1]))))
                throw new IOException("Embedded archive differs from the checked-in archive");
            var archive = new AssetArchive(blob);
            for (String path : List.of("assets/pyrion/lang/en_us.json", "assets/pyrion/lang/zh_cn.json",
                    "assets/pyrion/sounds.json", "assets/pyrion/shaders/core/tide_field.fsh",
                    "data/pyrion/curios/entities/player.json", "data/curios/tags/item/belt.json",
                    "data/curios/tags/item/necklace.json", "data/curios/tags/item/bracelet.json",
                    "data/pyrion/curios/slots/belt.json", "data/pyrion/curios/slots/necklace.json",
                    "data/pyrion/curios/slots/bracelet.json"))
                if (!archive.names().contains(path)) throw new IOException("Missing " + path);
            for (String prefix : List.of("assets/pyrion/textures/", "assets/pyrion/models/",
                    "data/pyrion/recipe/", "data/pyrion/worldgen/"))
                if (archive.names().stream().noneMatch(path -> path.startsWith(prefix)))
                    throw new IOException("Missing " + prefix);
            for (String path : archive.names()) {
                try (var in = archive.open(path)) { in.transferTo(OutputStream.nullOutputStream()); }
            }
            blob[blob.length - 1] ^= 1;
            try {
                new AssetArchive(blob);
                throw new IOException("Damaged archive was accepted");
            } catch (AEADBadTagException expected) {
                System.out.println("Verified " + archive.names().size() + " encrypted resources and corruption rejection");
            }
        }
    }
}
