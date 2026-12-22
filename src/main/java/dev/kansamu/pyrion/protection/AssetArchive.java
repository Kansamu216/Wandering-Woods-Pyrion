package dev.kansamu.pyrion.protection;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.InflaterInputStream;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Offline extraction deterrent. The client necessarily holds the decoding key.
 * Authenticate the whole index and payload before exposing any resource. */
public final class AssetArchive {
    public static final String FILE = "META-INF/pyrion/resources.pya";
    private static final byte[] FORMAT = "pyrion/resources/v3".getBytes(StandardCharsets.US_ASCII);
    static final int SEED_SIZE = 32, NONCE_SIZE = 12;
    private static final int HEADER = SEED_SIZE + NONCE_SIZE;
    static final int LIMIT = 256 << 20;
    private record Slice(int offset, int length) {}
    private final byte[] data;
    private final NavigableMap<String, Slice> entries = new TreeMap<>();

    static Cipher cipher(int mode, byte[] seed, byte[] nonce) throws GeneralSecurityException {
        // The per-pack seed is public so the mod can run offline. Never use a private build key here.
        var digest = MessageDigest.getInstance("SHA-256");
        digest.update(FORMAT);
        byte[] key = digest.digest(seed);
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD(FORMAT);
        return cipher;
    }

    public AssetArchive(byte[] blob) throws IOException, GeneralSecurityException {
        if (blob.length < HEADER + 16 || blob.length > LIMIT)
            throw new IOException("Invalid protected resource header");
        data = cipher(Cipher.DECRYPT_MODE, Arrays.copyOf(blob, SEED_SIZE),
                Arrays.copyOfRange(blob, SEED_SIZE, HEADER)).doFinal(blob, HEADER, blob.length - HEADER);
        try (var in = new DataInputStream(new ByteArrayInputStream(data))) {
            int count = in.readInt();
            if (count < 1 || count > 100000) throw new IOException("Invalid resource count");
            for (int i = 0; i < count; ++i) {
                String name = in.readUTF();
                int size = in.readInt();
                if (!validName(name) || size <= 0 || size > in.available()
                        || entries.put(name, new Slice(data.length - in.available(), size)) != null)
                    throw new IOException("Invalid resource entry " + name);
                in.skipNBytes(size);
            }
            if (in.available() != 0) throw new IOException("Unexpected trailing data");
        }
    }

    static boolean validName(String name) {
        return name.matches("(?:assets|data)/[a-z0-9_.-]+/[a-z0-9_.-]+(?:/[a-z0-9_.-]+)*")
                && !name.contains("..") && !name.contains("/.") && !name.endsWith("_test.nbt")
                && !name.equals("data/minecraft/worldgen/world_preset/flat.json");
    }

    public NavigableSet<String> names() {
        return Collections.unmodifiableNavigableSet(entries.navigableKeySet());
    }

    // Reload workers get independent streams. Only the compressed backing array is shared.
    public InputStream open(String path) throws IOException {
        Slice s = entries.get(path);
        if (s == null) throw new FileNotFoundException(path);
        return new InflaterInputStream(new ByteArrayInputStream(data, s.offset(), s.length()));
    }
}
