package dev.kansamu.pyrion.protection;

import com.mojang.logging.LogUtils;
import dev.kansamu.pyrion.Pyrion;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Keep the ordinary file/ selection ID so the native pack screen controls the soundtrack. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class SoundtrackPack extends FilePackResources {
    private static final PackType CLIENT = PackType.CLIENT_RESOURCES;
    private static final String MUSIC = "assets/pyrion/sounds/album/music/";
    private volatile ProtectedArt.Resources tracks;

    private SoundtrackPack(PackLocationInfo location, Path path) {
        super(location, new SharedZipFileAccess(path.toFile()), "");
    }

    @SubscribeEvent
    public static void find(AddPackFindersEvent event) {
        if (event.getPackType() != CLIENT) return;
        event.addRepositorySource(output -> {
            Path dir = Minecraft.getInstance().getResourcePackDirectory();
            if (!Files.isDirectory(dir)) return;
            try (var files = Files.newDirectoryStream(dir, "pyrion-soundtrack-*.zip")) {
                for (Path file : files) {
                    if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue;
                    var location = new PackLocationInfo("file/" + file.getFileName(),
                            Component.literal("Pyrion Soundtrack"), PackSource.DEFAULT, Optional.empty());
                    var supplier = new FileResourcesSupplier(file) {
                        @Override public PackResources openFull(PackLocationInfo info, Pack.Metadata metadata) {
                            return new SoundtrackPack(info, file);
                        }
                    };
                    var pack = Pack.readMetaAndCreate(location, supplier, CLIENT,
                            new PackSelectionConfig(false, Pack.Position.TOP, false));
                    if (pack != null) output.accept(pack);
                }
            } catch (IOException ex) {
                LogUtils.getLogger().warn("Cannot list Pyrion soundtrack packs", ex);
            }
        });
    }

    // Metadata and icon lookups never load the tracks. A resource reload closes the old pack.
    private ProtectedArt.Resources tracks() {
        var ready = tracks;
        if (ready != null) return ready;
        synchronized (this) {
            if (tracks != null) return tracks;
            try {
                var supplier = getRootResource(AssetArchive.FILE);
                if (supplier == null) throw new IOException("Missing soundtrack archive");
                try (var in = supplier.get()) {
                    var archive = new AssetArchive(in.readNBytes((64 << 20) + 1));
                    if (!archive.names().contains("assets/pyrion/sounds.json") || archive.names().size() < 2
                            || archive.names().stream().anyMatch(name -> !name.equals("assets/pyrion/sounds.json")
                            && !(name.startsWith(MUSIC) && name.endsWith(".ogg"))))
                        throw new IOException("Invalid soundtrack contents");
                    tracks = new ProtectedArt.Resources(location(), archive, CLIENT);
                    return tracks;
                }
            } catch (Exception ex) {
                throw new IllegalStateException("Cannot load " + location().id(), ex);
            }
        }
    }

    @Override public Set<String> getNamespaces(PackType type) {
        return type == CLIENT ? Set.of(Pyrion.ID) : Set.of();
    }
    @Override public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
        return type == CLIENT && id.getNamespace().equals(Pyrion.ID) ? tracks().getResource(type, id) : null;
    }
    @Override public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
        if (type == CLIENT && namespace.equals(Pyrion.ID)) tracks().listResources(type, namespace, directory, output);
    }
}
