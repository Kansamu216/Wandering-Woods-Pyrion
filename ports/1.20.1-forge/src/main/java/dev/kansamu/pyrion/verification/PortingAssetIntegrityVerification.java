package dev.kansamu.pyrion.verification;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/**
 * Source-driven resource verification for the current Forge 1.20.1 port.
 *
 * <p>The registry source is intentionally parsed through a small, fail-closed
 * declaration reader. It understands only the registration forms currently
 * used by {@code PyrionForgeRegistries}. This keeps the verification scope
 * local to the port and avoids copying an inventory from another game line.</p>
 */
public final class PortingAssetIntegrityVerification {
    private static final String MOD_ID = "pyrion";
    private static final Pattern ID_CONSTANT = Pattern.compile(
            "(?m)^\\s*public\\s+static\\s+final\\s+String\\s+(\\w+)\\s*=\\s*\"([^\"]+)\"\\s*;");
    private static final Pattern REGISTRY_DECLARATION = Pattern.compile(
            "(?s)public\\s+static\\s+final\\s+RegistryObject<(Item|Block)>\\s+"
                    + "(\\w+)\\s*=\\s*(.*?);");
    private static final Pattern PYRION_ID_REFERENCE =
            Pattern.compile("PyrionIds\\.(\\w+)");
    private static final Pattern BLOCK_ITEM_REFERENCE =
            Pattern.compile("registerBlockItem\\(\\s*(\\w+)\\s*\\)");
    private static final Pattern DIRECT_ID_REFERENCE =
            Pattern.compile(
                    "(?:simpleItem|simpleBlock|lightBlock|registerBlock|kineticBlock|ITEMS\\.register|BLOCKS\\.register)"
                            + "\\(\\s*\"([^\"]+)\"");
    private static final Pattern STATE_BLOCK_FACTORY = Pattern.compile(
            "(?:PlantBlocks|WorkshopStateBlocks)\\.register\\(\\s*BLOCKS,\\s*ITEMS,\\s*\"([^\"]+)\"");
    private static final Pattern DYNAMIC_REGISTRATION = Pattern.compile(
            "helper\\.register\\(\\s*id\\(\\s*\"([^\"]+)\"\\s*\\),\\s*(\\w+)\\s*\\)");

    public static void main(String[] args) {
        if (args.length != 5) {
            throw new IllegalArgumentException(
                    "Expected arguments: <registry-source> <ids-source> "
                            + "<resources-root> <jar> <report>");
        }

        VerificationResult result = verify(
                Path.of(args[0]),
                Path.of(args[1]),
                Path.of(args[2]),
                Path.of(args[3]));
        writeReport(Path.of(args[4]), result);

        if (!result.failures().isEmpty()) {
            throw new AssertionError(result.failureSummary());
        }

        System.out.println(
                "Pyrion asset integrity passed: "
                        + result.items().size() + " items, "
                        + result.blocks().size() + " blocks, "
                        + result.requiredResources().size() + " resources");
        System.out.println("Report: " + args[4]);
    }

    static VerificationResult verify(
            Path registrySource,
            Path idsSource,
            Path resourcesRoot,
            Path jarFile) {
        List<String> failures = new ArrayList<>();
        Set<String> requiredResources = new LinkedHashSet<>();
        RegistryInventory inventory = readRegistryInventory(registrySource, idsSource, failures);
        Set<String> jarEntries = readJarEntries(jarFile, failures);
        Map<String, JsonElement> parsedJson = new LinkedHashMap<>();
        Map<String, JsonObject> languageFiles = readLanguageFiles(
                resourcesRoot, requiredResources, parsedJson, failures);

        for (String itemId : inventory.items()) {
            String itemModel = "assets/" + MOD_ID + "/models/item/" + itemId + ".json";
            JsonElement model = readJsonResource(
                    itemModel, resourcesRoot, requiredResources, parsedJson, failures);
            if (model != null && model.isJsonObject()) {
                validateModel(itemModel, model.getAsJsonObject(), resourcesRoot,
                        requiredResources, parsedJson, failures);
            }
        }

        for (String blockId : inventory.blocks()) {
            String blockstate = "assets/" + MOD_ID + "/blockstates/" + blockId + ".json";
            JsonElement blockstateJson = readJsonResource(
                    blockstate, resourcesRoot, requiredResources, parsedJson, failures);
            Set<String> blockModels = new LinkedHashSet<>();
            if (blockstateJson != null) {
                collectStringValues(blockstateJson, "model", blockModels);
                if (blockModels.isEmpty()) {
                    addFailure(failures, blockstate + " contains no model reference");
                }
            }

            for (String modelReference : blockModels) {
                ResourceReference reference =
                        ResourceReference.parse(modelReference, MOD_ID);
                if (reference == null) {
                    addFailure(failures, blockstate
                            + " has an invalid model reference: " + modelReference);
                    continue;
                }
                if (!MOD_ID.equals(reference.namespace())) {
                    continue;
                }
                String modelPath = modelResourcePath(modelReference, "block");
                if (modelPath == null) {
                    addFailure(failures, blockstate
                            + " has an invalid port model reference: " + modelReference);
                    continue;
                }
                JsonElement model = readJsonResource(
                        modelPath, resourcesRoot, requiredResources, parsedJson, failures);
                if (model != null && model.isJsonObject()) {
                    validateModel(modelPath, model.getAsJsonObject(), resourcesRoot,
                            requiredResources, parsedJson, failures);
                }
            }

            String lootTable =
                    "data/" + MOD_ID + "/loot_tables/blocks/" + blockId + ".json";
            readJsonResource(
                    lootTable, resourcesRoot, requiredResources, parsedJson, failures);
        }

        validateLanguageKeys(inventory, languageFiles, failures);
        validateJarCoverage(requiredResources, jarEntries, jarFile, failures);

        return new VerificationResult(
                inventory.items(),
                inventory.blocks(),
                requiredResources,
                jarEntries,
                failures);
    }

    private static RegistryInventory readRegistryInventory(
            Path registrySource,
            Path idsSource,
            List<String> failures) {
        if (!Files.isRegularFile(registrySource)) {
            addFailure(failures, "Registry source is missing: " + registrySource);
            return new RegistryInventory(Set.of(), Set.of());
        }
        if (!Files.isRegularFile(idsSource)) {
            addFailure(failures, "ID source is missing: " + idsSource);
            return new RegistryInventory(Set.of(), Set.of());
        }

        String idsText = readText(idsSource, failures);
        Map<String, String> ids = new LinkedHashMap<>();
        Matcher idMatcher = ID_CONSTANT.matcher(idsText);
        while (idMatcher.find()) {
            ids.put(idMatcher.group(1), idMatcher.group(2));
        }

        Set<String> items = new LinkedHashSet<>();
        Set<String> blocks = new LinkedHashSet<>();
        List<String> unsupported = new ArrayList<>();

        List<Path> registrySources = new ArrayList<>();
        Path registryDirectory = registrySource.getParent();
        if (registryDirectory != null && Files.isDirectory(registryDirectory)) {
            try (var sources = Files.list(registryDirectory)) {
                sources.filter(path -> path.getFileName().toString().startsWith("PyrionForge")
                                && path.getFileName().toString().endsWith("Registries.java"))
                        .sorted()
                        .forEach(registrySources::add);
            } catch (IOException exception) {
                addFailure(failures,
                        "Could not enumerate registry sources: " + exception.getMessage());
            }
        }
        if (registrySources.isEmpty()) {
            registrySources.add(registrySource);
        }

        for (Path source : registrySources) {
            String registryText = readText(source, failures);
            Map<String, String> blockFields = new LinkedHashMap<>();
            Matcher declarationMatcher = REGISTRY_DECLARATION.matcher(registryText);
            while (declarationMatcher.find()) {
                String type = declarationMatcher.group(1);
                String field = declarationMatcher.group(2);
                String initializer = declarationMatcher.group(3);
                if ("Block".equals(type)) {
                    String id = resolvePyrionId(initializer, ids);
                    if (id == null) {
                        Matcher direct = DIRECT_ID_REFERENCE.matcher(initializer);
                        if (direct.find()) {
                            id = direct.group(1);
                        }
                    }
                    Matcher factory = STATE_BLOCK_FACTORY.matcher(initializer);
                    boolean factoryBlock = factory.find();
                    if (factoryBlock) id = factory.group(1);
                    boolean researchTable = initializer.endsWith("ResearchTableBlock.register(BLOCKS, ITEMS)");
                    if (researchTable) id = "research_table";
                    if (id == null || (!factoryBlock && !researchTable && !initializer.contains("BLOCKS.register")
                            && !initializer.contains("registerBlock(")
                            && !initializer.contains("simpleBlock(")
                            && !initializer.contains("lightBlock(")
                            && !initializer.contains("kineticBlock("))) {
                        unsupported.add(source.getFileName() + ":" + field
                                + " has an unsupported block declaration");
                        continue;
                    }
                    addRegistryId(blocks, id, "block", field, failures);
                    blockFields.put(field, id);
                    continue;
                }

                String id = resolvePyrionId(initializer, ids);
                if (id == null) {
                    Matcher direct = DIRECT_ID_REFERENCE.matcher(initializer);
                    if (direct.find()) {
                        id = direct.group(1);
                    }
                }
                if (id != null && (initializer.contains("ITEMS.register")
                        || initializer.contains("registerSimpleItem")
                        || initializer.contains("simpleItem("))) {
                    addRegistryId(items, id, "item", field, failures);
                    continue;
                }

                Matcher blockItemMatcher = BLOCK_ITEM_REFERENCE.matcher(initializer);
                if (blockItemMatcher.find()) {
                    String blockId = blockFields.get(blockItemMatcher.group(1));
                    if (blockId == null) {
                        unsupported.add(source.getFileName() + ":" + field
                                + " references an unknown block field "
                                + blockItemMatcher.group(1));
                    } else {
                        addRegistryId(items, blockId, "item", field, failures);
                    }
                    continue;
                }

                unsupported.add(source.getFileName() + ":" + field
                        + " has an unsupported item declaration");
            }

            if (source.getFileName().toString().equals("PyrionForgeMachineRegistries.java")) {
                Matcher dynamicMatcher = DYNAMIC_REGISTRATION.matcher(registryText);
                while (dynamicMatcher.find()) {
                    String id = dynamicMatcher.group(1);
                    String field = dynamicMatcher.group(2);
                    if (field.endsWith("_BLOCK_ENTITY") || field.endsWith("_MENU")) {
                        continue;
                    }
                    if (field.endsWith("_ITEM")) {
                        addRegistryId(items, id, "item", field, failures);
                    } else {
                        addRegistryId(blocks, id, "block", field, failures);
                    }
                }
            }
        }

        if (!unsupported.isEmpty()) {
            for (String declaration : unsupported) {
                addFailure(failures,
                        "Registry declaration could not be read safely: " + declaration);
            }
        }
        if (items.isEmpty()) {
            addFailure(failures, "No registered items were found in " + registrySource);
        }
        if (blocks.isEmpty()) {
            addFailure(failures, "No registered blocks were found in " + registrySource);
        }

        return new RegistryInventory(items, blocks);
    }

    private static String resolvePyrionId(String initializer, Map<String, String> ids) {
        Matcher matcher = PYRION_ID_REFERENCE.matcher(initializer);
        if (!matcher.find()) {
            return null;
        }
        return ids.get(matcher.group(1));
    }

    private static void addRegistryId(
            Set<String> ids,
            String id,
            String kind,
            String field,
            List<String> failures) {
        if (id == null || id.isBlank() || id.contains("/") || id.contains(":")) {
            addFailure(failures, "Invalid " + kind + " ID in " + field + ": " + id);
            return;
        }
        if (!ids.add(id)) {
            addFailure(failures, "Duplicate registered " + kind + " ID: " + id);
        }
    }

    private static Map<String, JsonObject> readLanguageFiles(
            Path resourcesRoot,
            Set<String> requiredResources,
            Map<String, JsonElement> parsedJson,
            List<String> failures) {
        Path langRoot = resourcesRoot.resolve("assets").resolve(MOD_ID).resolve("lang");
        Map<String, JsonObject> languages = new LinkedHashMap<>();
        if (!Files.isDirectory(langRoot)) {
            addFailure(failures, "Language directory is missing: " + langRoot);
            return languages;
        }
        try (var languageFilesStream = Files.list(langRoot)) {
            List<Path> files = languageFilesStream
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .toList();
            if (files.isEmpty()) {
                addFailure(failures, "No language JSON files found in " + langRoot);
            }
            for (Path file : files) {
                String relative = resourcesRoot.relativize(file).toString().replace('\\', '/');
                JsonElement json = readJsonResource(
                        relative, resourcesRoot, requiredResources, parsedJson, failures);
                if (json != null && json.isJsonObject()) {
                    languages.put(file.getFileName().toString(), json.getAsJsonObject());
                }
            }
        } catch (IOException exception) {
            addFailure(failures, "Could not enumerate language files: " + exception.getMessage());
        }
        return languages;
    }

    private static void validateLanguageKeys(
            RegistryInventory inventory,
            Map<String, JsonObject> languages,
            List<String> failures) {
        if (languages.isEmpty()) {
            return;
        }
        for (Map.Entry<String, JsonObject> language : languages.entrySet()) {
            String fileName = language.getKey();
            JsonObject entries = language.getValue();
            for (String itemId : inventory.items()) {
                String key = inventory.blocks().contains(itemId)
                        ? "block." + MOD_ID + "." + itemId
                        : "item." + MOD_ID + "." + itemId;
                if (!entries.has(key)) {
                    addFailure(failures,
                            fileName + " is missing language key " + key);
                }
            }
            for (String blockId : inventory.blocks()) {
                String key = "block." + MOD_ID + "." + blockId;
                if (!entries.has(key)) {
                    addFailure(failures,
                            fileName + " is missing language key " + key);
                }
            }
        }
    }

    private static void validateModel(
            String modelPath,
            JsonObject model,
            Path resourcesRoot,
            Set<String> requiredResources,
            Map<String, JsonElement> parsedJson,
            List<String> failures) {
        JsonElement parent = model.get("parent");
        if (parent != null && parent.isJsonPrimitive()) {
            String parentReference = parent.getAsString();
            String parentPath = modelResourcePath(parentReference, "block");
            if (parentPath != null && parentPath.startsWith("assets/" + MOD_ID + "/")) {
                readJsonResource(
                        parentPath, resourcesRoot, requiredResources, parsedJson, failures);
            }
        }

        collectTextureReferences(model, textureReference -> {
            if (textureReference.startsWith("#")) {
                return;
            }
            ResourceReference reference =
                    ResourceReference.parse(textureReference, MOD_ID);
            if (reference == null) {
                addFailure(failures,
                        modelPath + " has an invalid texture reference: "
                                + textureReference);
                return;
            }
            if (!MOD_ID.equals(reference.namespace())) {
                return;
            }
            String texturePath = textureResourcePath(textureReference);
            if (texturePath == null) {
                addFailure(failures,
                        modelPath + " has an invalid port texture reference: "
                                + textureReference);
                return;
            }
            requireSourceResource(texturePath, resourcesRoot, requiredResources, failures);
        });
    }

    private static void collectTextureReferences(
            JsonElement element,
            Consumer<String> textureReferenceConsumer) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry
                    : element.getAsJsonObject().entrySet()) {
                String key = entry.getKey();
                JsonElement value = entry.getValue();
                if ("textures".equals(key) && value.isJsonObject()) {
                    for (Map.Entry<String, JsonElement> texture
                            : value.getAsJsonObject().entrySet()) {
                        if (texture.getValue().isJsonPrimitive()) {
                            textureReferenceConsumer.accept(texture.getValue().getAsString());
                        }
                    }
                } else if ("texture".equals(key) && value.isJsonPrimitive()) {
                    textureReferenceConsumer.accept(value.getAsString());
                }
                collectTextureReferences(value, textureReferenceConsumer);
            }
        } else if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectTextureReferences(child, textureReferenceConsumer);
            }
        }
    }

    private static void collectStringValues(
            JsonElement element,
            String keyToCollect,
            Set<String> values) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry
                    : element.getAsJsonObject().entrySet()) {
                if (keyToCollect.equals(entry.getKey())
                        && entry.getValue().isJsonPrimitive()) {
                    values.add(entry.getValue().getAsString());
                }
                collectStringValues(entry.getValue(), keyToCollect, values);
            }
        } else if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectStringValues(child, keyToCollect, values);
            }
        }
    }

    private static String modelResourcePath(String reference, String defaultPathPrefix) {
        ResourceReference resource = ResourceReference.parse(reference, MOD_ID);
        if (resource == null || !MOD_ID.equals(resource.namespace())) {
            return null;
        }
        String path = resource.path();
        if (!path.contains("/")) {
            path = defaultPathPrefix + "/" + path;
        }
        if (path.endsWith(".json")) {
            return "assets/" + resource.namespace() + "/models/" + path;
        }
        return "assets/" + resource.namespace() + "/models/" + path + ".json";
    }

    private static String textureResourcePath(String reference) {
        ResourceReference resource = ResourceReference.parse(reference, MOD_ID);
        if (resource == null || !MOD_ID.equals(resource.namespace())) {
            return null;
        }
        String path = resource.path();
        if (!path.contains("/")) {
            path = "block/" + path;
        }
        if (!path.endsWith(".png")) {
            path += ".png";
        }
        return "assets/" + resource.namespace() + "/textures/" + path;
    }

    private static JsonElement readJsonResource(
            String resourcePath,
            Path resourcesRoot,
            Set<String> requiredResources,
            Map<String, JsonElement> parsedJson,
            List<String> failures) {
        requireSourceResource(resourcePath, resourcesRoot, requiredResources, failures);
        JsonElement cached = parsedJson.get(resourcePath);
        if (cached != null) {
            return cached;
        }
        Path file = resourcesRoot.resolve(resourcePath);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            JsonElement parsed =
                    JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            parsedJson.put(resourcePath, parsed);
            return parsed;
        } catch (IOException | JsonParseException exception) {
            addFailure(failures,
                    resourcePath + " is not valid JSON: " + exception.getMessage());
            return null;
        }
    }

    private static void requireSourceResource(
            String resourcePath,
            Path resourcesRoot,
            Set<String> requiredResources,
            List<String> failures) {
        requiredResources.add(resourcePath);
        Path file = resourcesRoot.resolve(resourcePath).normalize();
        if (!file.startsWith(resourcesRoot.normalize())) {
            addFailure(failures, "Resource path escapes the resources root: " + resourcePath);
        } else if (!Files.isRegularFile(file)) {
            addFailure(failures, "Source resource is missing: " + resourcePath);
        }
    }

    private static Set<String> readJarEntries(Path jarFile, List<String> failures) {
        Set<String> entries = new LinkedHashSet<>();
        if (!Files.isRegularFile(jarFile)) {
            addFailure(failures, "JAR is missing: " + jarFile);
            return entries;
        }
        try (ZipFile zip = new ZipFile(jarFile.toFile())) {
            zip.stream().map(entry -> entry.getName()).forEach(entries::add);
        } catch (IOException exception) {
            addFailure(failures, "Could not read JAR " + jarFile + ": " + exception.getMessage());
        }
        return entries;
    }

    private static void validateJarCoverage(
            Set<String> requiredResources,
            Set<String> jarEntries,
            Path jarFile,
            List<String> failures) {
        for (String resource : requiredResources) {
            if (!jarEntries.contains(resource)) {
                addFailure(failures,
                        "JAR " + jarFile.getFileName() + " is missing resource " + resource);
            }
        }
    }

    private static String readText(Path file, List<String> failures) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            addFailure(failures, "Could not read " + file + ": " + exception.getMessage());
            return "";
        }
    }

    private static void writeReport(Path report, VerificationResult result) {
        try {
            if (report.getParent() != null) {
                Files.createDirectories(report.getParent());
            }
            StringBuilder text = new StringBuilder();
            text.append("# Pyrion 1.20.1 Forge port asset integrity\n\n");
            text.append("Status: **")
                    .append(result.failures().isEmpty() ? "PASS" : "FAIL")
                    .append("**\n\n");
            text.append("- Registered items: ").append(result.items().size()).append('\n');
            text.append("- Registered blocks: ").append(result.blocks().size()).append('\n');
            text.append("- Required source/JAR resources: ")
                    .append(result.requiredResources().size()).append('\n');
            text.append("- JAR entries inspected: ")
                    .append(result.jarEntries().size()).append("\n\n");
            if (!result.failures().isEmpty()) {
                text.append("## Failures\n\n");
                for (String failure : result.failures()) {
                    text.append("- ").append(failure).append('\n');
                }
            } else {
                text.append("All registered items and blocks have the required models, "
                        + "blockstates, textures, language keys and block loot tables. "
                        + "All referenced port resources are present in the built JAR.\n");
            }
            Files.writeString(report, text, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not write verification report " + report, exception);
        }
    }

    private static void addFailure(List<String> failures, String message) {
        if (!failures.contains(message)) {
            failures.add(message);
        }
    }

    private record RegistryInventory(Set<String> items, Set<String> blocks) {
    }

    record VerificationResult(
            Set<String> items,
            Set<String> blocks,
            Set<String> requiredResources,
            Set<String> jarEntries,
            List<String> failures) {
        String failureSummary() {
            return "Pyrion asset integrity failed with "
                    + failures.size() + " issue(s):\n- "
                    + String.join("\n- ", failures);
        }
    }

    private record ResourceReference(String namespace, String path) {
        static ResourceReference parse(String reference, String defaultNamespace) {
            if (reference == null || reference.isBlank() || reference.startsWith("#")) {
                return null;
            }
            String namespace = defaultNamespace;
            String path = reference;
            int separator = reference.indexOf(':');
            if (separator >= 0) {
                if (separator == 0 || separator == reference.length() - 1) {
                    return null;
                }
                namespace = reference.substring(0, separator);
                path = reference.substring(separator + 1);
            }
            if (!namespace.matches("[a-z0-9_.-]+")
                    || !path.matches("[a-z0-9_./-]+")) {
                return null;
            }
            return new ResourceReference(namespace, path);
        }
    }

    private PortingAssetIntegrityVerification() {
    }
}
