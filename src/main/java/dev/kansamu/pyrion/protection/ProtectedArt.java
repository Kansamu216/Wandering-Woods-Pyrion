package dev.kansamu.pyrion.protection;

import com.mojang.logging.LogUtils;
import dev.kansamu.pyrion.Pyrion;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Immutable backing shared across client-resource and server-data reloads. */
@EventBusSubscriber(modid = Pyrion.ID)
public final class ProtectedArt {
    private static volatile AssetArchive archive;

    private ProtectedArt() {}

    @SubscribeEvent
    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES
                && event.getPackType() != PackType.SERVER_DATA) return;
        var mod = ModList.get().getModFileById(Pyrion.ID).getFile();
        Path path = mod.findResource(AssetArchive.FILE);
        if (Files.notExists(path)) return; // Loose development tree
        AssetArchive art = load(path);
        PackType type = event.getPackType();
        boolean client = type == PackType.CLIENT_RESOURCES;
        var title = Component.literal(client ? "Pyrion protected resources" : "Pyrion protected data");
        var location = new PackLocationInfo(
                "pyrion:protected_" + (client ? "resources" : "data"),
                title, PackSource.DEFAULT, Optional.empty());
        var metadata = new Pack.Metadata(title, PackCompatibility.COMPATIBLE,
                net.minecraft.world.flag.FeatureFlagSet.of(), List.of(), true);
        var config = new PackSelectionConfig(true, Pack.Position.BOTTOM, true);
        var supplier = new Pack.ResourcesSupplier() {
            public PackResources openPrimary(PackLocationInfo info) {
                return new Resources(info, art, type);
            }
            public PackResources openFull(PackLocationInfo info, Pack.Metadata ignored) {
                return openPrimary(info);
            }
        };
        event.addRepositorySource(output -> output.accept(new Pack(location, supplier, metadata, config)));
    }

    private static AssetArchive load(Path path) {
        AssetArchive ready = archive;
        if (ready != null) return ready;
        synchronized (ProtectedArt.class) {
            if (archive != null) return archive;
            long start = System.nanoTime();
            try {
                archive = new AssetArchive(Files.readAllBytes(path));
                LogUtils.getLogger().info("Pyrion resource archive authenticated with {} entries in {} ms",
                        archive.names().size(), (System.nanoTime() - start) / 1_000_000.0);
                return archive;
            } catch (Exception ex) {
                throw new IllegalStateException("Pyrion resource archive is incomplete or damaged", ex);
            }
        }
    }

    private record Resources(PackLocationInfo location, AssetArchive art, PackType packType)
            implements PackResources {
        public Set<String> getNamespaces(PackType type) {
            if (type != packType) return Set.of();
            String root = root(type);
            return art.names().stream().filter(name -> name.startsWith(root))
                    .map(name -> name.substring(root.length(), name.indexOf('/', root.length())))
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
        }

        public IoSupplier<InputStream> getRootResource(String... path) {
            return null;
        }

        public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) {
            return null;
        }

        public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
            if (type != packType) return null;
            String name = root(type) + id.getNamespace() + "/" + id.getPath();
            if (!art.names().contains(name)) return null;
            return () -> art.open(name);
        }

        public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
            if (type != packType) return;
            String root = root(type) + namespace + "/";
            String prefix = root + (directory.isEmpty() || directory.endsWith("/")
                    ? directory : directory + "/");
            for (String path : art.names().tailSet(prefix, true)) {
                if (!path.startsWith(prefix)) break;
                output.accept(ResourceLocation.fromNamespaceAndPath(namespace, path.substring(root.length())),
                        () -> art.open(path));
            }
        }

        private static String root(PackType type) {
            return type == PackType.CLIENT_RESOURCES ? "assets/" : "data/";
        }

        public void close() {}
    }
}
