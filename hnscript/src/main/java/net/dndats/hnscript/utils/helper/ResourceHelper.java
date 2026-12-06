package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.VanillaPackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.locating.IModFile;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Common utility helper for resolving relative resource paths, detecting and cleaning
 * Base64 image payloads, and safely loading raw byte streams from ResourceManagers.
 */
public class ResourceHelper {

    private static final String DATA_IMAGE_PREFIX = "data:image/";
    private static final String BASE64_MARKER = ";base64,";
    private static final List<Function<ResourceLocation, byte[]>> FALLBACK_BYTE_RESOLVERS = new CopyOnWriteArrayList<>();

    /**
     * Registers a fallback byte resolver (e.g., client-synchronized datapack asset caches)
     * queried by {@link #readBytes(ResourceManager, ResourceLocation)} when the active
     * {@link ResourceManager} does not contain the requested location.
     *
     * @param resolver Resolver function returning raw bytes or {@code null} when absent.
     */
    public static void registerFallbackByteResolver(Function<ResourceLocation, byte[]> resolver) {
        if (resolver != null && !FALLBACK_BYTE_RESOLVERS.contains(resolver)) {
            FALLBACK_BYTE_RESOLVERS.add(resolver);
        }
    }

    /**
     * Unregisters a previously registered fallback byte resolver.
     *
     * @param resolver Resolver function to remove.
     */
    public static void unregisterFallbackByteResolver(Function<ResourceLocation, byte[]> resolver) {
        if (resolver != null) {
            FALLBACK_BYTE_RESOLVERS.remove(resolver);
        }
    }

    /**
     * Checks if a string represents an embedded Base64 image.
     *
     * @param input Raw input string.
     * @return True if input starts with data URI or appears to be a Base64 image string.
     */
    public static boolean isBase64Image(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        String trimmed = input.trim();
        if (trimmed.startsWith(DATA_IMAGE_PREFIX) || trimmed.startsWith("iVBORw0K")) {
            return true;
        }

        String lower = trimmed.toLowerCase();
        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".json") || lower.endsWith(".ogg")) {
            return false;
        }

        // If string is long enough and contains no spaces, test if it decodes as valid Base64
        if (trimmed.length() > 32 && !trimmed.contains(" ") && !trimmed.contains("\n")) {
            try {
                Base64.getDecoder().decode(cleanBase64(trimmed));
                return true;
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        }

        return false;
    }

    /**
     * Strips data URI metadata from a Base64 string if present, returning pure Base64 content.
     *
     * @param input Raw Base64 or Data URI string.
     * @return Cleaned Base64 string ready for decoding.
     */
    public static String cleanBase64(String input) {
        if (input == null) {
            return "";
        }
        String trimmed = input.trim();
        int base64Index = trimmed.indexOf(BASE64_MARKER);
        if (base64Index != -1) {
            return trimmed.substring(base64Index + BASE64_MARKER.length()).trim();
        }
        return trimmed;
    }

    /**
     * Resolves a path relative to a context ResourceLocation, or parses an absolute ResourceLocation.
     *
     * <p>Examples:
     * <ul>
     *   <li>Context: any, Path: "data/hackersandslashers/icons/rune_flourish.png"
     *       -&gt; "hackersandslashers:icons/rune_flourish.png"</li>
     *   <li>Context: "hackersandslashers:augments/runes/fire_rune", Path: "flourish.png"
     *       -&gt; "hackersandslashers:augments/runes/flourish.png"</li>
     *   <li>Context: any, Path: "irons_spellbooks:textures/gui/icon.png"
     *       -&gt; "irons_spellbooks:textures/gui/icon.png"</li>
     * </ul>
     *
     * @param contextLocation The base ResourceLocation providing namespace and directory folder context.
     * @param pathString      The path string to resolve.
     * @return Resolved ResourceLocation or null if invalid.
     */
    public static ResourceLocation resolvePath(ResourceLocation contextLocation, String pathString) {
        if (pathString == null || pathString.isBlank()) {
            return null;
        }

        // If input is Base64 data, it is not a ResourceLocation path
        if (isBase64Image(pathString)) {
            return null;
        }

        String trimmed = pathString.trim().replace('\\', '/');

        // 1. If explicit data/ or assets/ prefix exists
        if (trimmed.startsWith("data/")) {
            String withoutData = trimmed.substring("data/".length());
            int slashIndex = withoutData.indexOf('/');
            if (slashIndex != -1) {
                String namespace = withoutData.substring(0, slashIndex);
                String path = withoutData.substring(slashIndex + 1);
                return ResourceLocation.tryBuild(namespace, path);
            }
        } else if (trimmed.startsWith("assets/")) {
            String withoutAssets = trimmed.substring("assets/".length());
            int slashIndex = withoutAssets.indexOf('/');
            if (slashIndex != -1) {
                String namespace = withoutAssets.substring(0, slashIndex);
                String path = withoutAssets.substring(slashIndex + 1);
                return ResourceLocation.tryBuild(namespace, path);
            }
        }

        // 2. If explicit namespace exists (e.g. "modid:path/image.png")
        if (trimmed.contains(":")) {
            return ResourceLocation.tryParse(trimmed);
        }

        // 3. Relative resolution based on context location
        String cleanRelative = trimmed.startsWith("./") ? trimmed.substring(2) : trimmed;
        if (cleanRelative.startsWith("/")) {
            cleanRelative = cleanRelative.substring(1);
        }

        if (contextLocation != null) {
            String parentPath = contextLocation.getPath();
            int lastSlash = parentPath.lastIndexOf('/');
            String folder = lastSlash != -1 ? parentPath.substring(0, lastSlash + 1) : "";
            return ResourceLocation.tryBuild(contextLocation.getNamespace(), folder + cleanRelative);
        }

        // 4. Fallback to default modid
        return ResourceLocation.tryBuild(HnScriptMod.defaultNamespace(), cleanRelative);
    }

    /**
     * Safely reads all bytes of a resource from the active ResourceManager, registered fallback
     * byte resolvers (such as synced datapack asset caches), loaded NeoForge mod files, or classpath.
     *
     * @param resourceManager The active ResourceManager.
     * @param location        The target ResourceLocation.
     * @return Byte array of the resource, or null if not found or read error.
     */
    public static byte[] readBytes(ResourceManager resourceManager, ResourceLocation location) {
        if (location == null) {
            return null;
        }

        if (resourceManager != null) {
            try {
                Optional<Resource> resourceOpt = resourceManager.getResource(location);
                if (resourceOpt.isPresent()) {
                    try (InputStream is = resourceOpt.get().open()) {
                        return is.readAllBytes();
                    }
                }
            } catch (Exception e) {
                HnScriptMod.LOGGER.warn("Failed to read resource bytes from '{}': {}", location, e.getMessage());
            }
        }

        // Fallback 1: External byte resolvers (e.g. client AssetCache holding datapack overrides)
        for (Function<ResourceLocation, byte[]> resolver : FALLBACK_BYTE_RESOLVERS) {
            try {
                byte[] resolved = resolver.apply(location);
                if (resolved != null && resolved.length > 0) {
                    return resolved;
                }
            } catch (Exception e) {
                HnScriptMod.LOGGER.warn("Fallback byte resolver failed for '{}': {}", location, e.getMessage());
            }
        }

        // Fallback 2: Query NeoForge ModList files directly so cross-module /data & /assets reads work under JPMS
        byte[] modFileBytes = readBytesFromModFiles(location);
        if (modFileBytes != null) {
            return modFileBytes;
        }

        // Fallback 3: ClassLoader / classpath lookup for plain JVM/test environments
        return readBytesFromClasspath(location);
    }

    private static byte[] readBytesFromModFiles(ResourceLocation location) {
        ModList modList;
        try {
            modList = ModList.get();
        } catch (Throwable ignored) {
            return null;
        }
        if (modList == null) {
            return null;
        }

        String dataRelPath = "data/" + location.getNamespace() + "/" + location.getPath();
        String assetsRelPath = "assets/" + location.getNamespace() + "/" + location.getPath();

        IModFileInfo primaryInfo = modList.getModFileById(location.getNamespace());
        IModFile primaryFile = primaryInfo != null ? primaryInfo.getFile() : null;
        if (primaryFile != null) {
            byte[] primaryBytes = readFromModFile(primaryFile, dataRelPath, assetsRelPath);
            if (primaryBytes != null) {
                return primaryBytes;
            }
        }

        for (IModFileInfo info : modList.getModFiles()) {
            IModFile modFile = info.getFile();
            if (modFile == null || modFile == primaryFile) {
                continue;
            }
            byte[] bytes = readFromModFile(modFile, dataRelPath, assetsRelPath);
            if (bytes != null) {
                return bytes;
            }
        }
        return null;
    }

    private static byte[] readFromModFile(IModFile modFile, String... candidatePaths) {
        for (String candidate : candidatePaths) {
            String[] segments = Arrays.stream(candidate.split("/"))
                    .filter(segment -> !segment.isEmpty())
                    .toArray(String[]::new);
            if (segments.length == 0) {
                continue;
            }
            try {
                Path resourcePath = modFile.findResource(segments);
                if (resourcePath != null && Files.isRegularFile(resourcePath)) {
                    return Files.readAllBytes(resourcePath);
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static byte[] readBytesFromClasspath(ResourceLocation location) {
        String[] candidates = {
                "data/" + location.getNamespace() + "/" + location.getPath(),
                "assets/" + location.getNamespace() + "/" + location.getPath()
        };
        ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
        for (String candidate : candidates) {
            if (contextLoader != null) {
                try (InputStream is = contextLoader.getResourceAsStream(candidate)) {
                    if (is != null) {
                        return is.readAllBytes();
                    }
                } catch (Exception ignored) {
                }
            }
            try (InputStream is = ResourceHelper.class.getResourceAsStream("/" + candidate)) {
                if (is != null) {
                    return is.readAllBytes();
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    /**
     * Safely reads a resource from the ResourceManager and encodes it to a Base64 string.
     *
     * @param resourceManager The active ResourceManager.
     * @param location        The target ResourceLocation.
     * @return Base64 encoded string, or null if not found.
     */
    public static String readAsBase64(ResourceManager resourceManager, ResourceLocation location) {
        byte[] bytes = readBytes(resourceManager, location);
        if (bytes != null && bytes.length > 0) {
            return Base64.getEncoder().encodeToString(bytes);
        }
        return null;
    }

    /**
     * Resolves a sound identifier string into a SoundEvent ResourceLocation, supporting
     * datapack paths (e.g. "data/modid/folder/sound.ogg") as well as canonical IDs
     * (e.g. "modid:sound" or "modid:folder/sound").
     *
     * @param soundId Raw sound identifier or datapack path.
     * @return Resolved ResourceLocation or null if invalid.
     */
    public static ResourceLocation resolveSoundLocation(String soundId) {
        if (soundId == null || soundId.isBlank()) {
            return null;
        }
        String trimmed = soundId.trim().replace('\\', '/');
        if (trimmed.startsWith("data/") || trimmed.startsWith("assets/")) {
            ResourceLocation resolved = resolvePath(null, trimmed);
            if (resolved == null) {
                return null;
            }
            String normalized = normalizeAssetPath(resolved.getPath(), ".ogg", "sounds/");
            return ResourceLocation.tryBuild(resolved.getNamespace(), normalized);
        }
        if (trimmed.endsWith(".ogg")) {
            trimmed = trimmed.substring(0, trimmed.length() - ".ogg".length());
        }
        return ResourceLocation.tryParse(trimmed);
    }

    /**
     * Normalizes a raw asset path by stripping an optional trailing extension and any leading folder prefixes.
     *
     * @param path      Raw resource path.
     * @param extension File extension to strip (e.g. ".ogg" or ".png").
     * @param prefixes  Leading directory prefixes to strip repeatedly (e.g. "assets/sounds/", "assets/", "sounds/").
     * @return Normalized canonical path.
     */
    public static String normalizeAssetPath(String path, String extension, String... prefixes) {
        if (path == null) {
            return "";
        }
        String normalized = path;
        boolean stripped;
        do {
            stripped = false;
            for (String prefix : prefixes) {
                if (normalized.startsWith(prefix)) {
                    normalized = normalized.substring(prefix.length());
                    stripped = true;
                    break;
                }
            }
        } while (stripped);

        if (extension != null && !extension.isEmpty() && normalized.endsWith(extension)) {
            normalized = normalized.substring(0, normalized.length() - extension.length());
        }
        return normalized;
    }

    /**
     * Extracts the simple filename without parent directories or extension from an asset path.
     *
     * @param normalizedPath Canonical asset path (extension already stripped).
     * @return Simple name if the path contains a subdirectory, otherwise the input itself.
     */
    public static String extractSimpleAssetName(String normalizedPath) {
        if (normalizedPath == null) {
            return "";
        }
        int lastSlash = normalizedPath.lastIndexOf('/');
        if (lastSlash >= 0 && lastSlash + 1 < normalizedPath.length()) {
            return normalizedPath.substring(lastSlash + 1);
        }
        return normalizedPath;
    }

    /**
     * Resolves asset bytes from a ResourceLocation-keyed map using direct match, extension/prefix
     * stripping (handling nested prefixes such as "sounds/sounds/"), and same-namespace simple-name fallback.
     *
     * @param cache     Map of canonical ResourceLocation keys to raw bytes.
     * @param location  Requested resource location.
     * @param prefix    Directory prefix associated with this asset type (e.g. "sounds/" or "textures/").
     * @param extension File extension associated with this asset type (e.g. ".ogg" or ".png").
     * @return Asset byte array or null if not found.
     */
    public static byte[] lookupAssetBytes(Map<ResourceLocation, byte[]> cache,
                                          ResourceLocation location,
                                          String prefix,
                                          String extension) {
        if (cache == null || location == null) {
            return null;
        }

        byte[] direct = cache.get(location);
        if (direct != null) {
            return direct;
        }

        String namespace = location.getNamespace();
        String candidate = location.getPath();
        if (extension != null && candidate.endsWith(extension)) {
            candidate = candidate.substring(0, candidate.length() - extension.length());
            byte[] withoutExt = cache.get(ResourceLocation.fromNamespaceAndPath(namespace, candidate));
            if (withoutExt != null) {
                return withoutExt;
            }
        }

        // Repeatedly strip prefix (e.g. "sounds/sounds/<name>" -> "sounds/<name>" -> "<name>")
        String stripped = candidate;
        while (prefix != null && !prefix.isEmpty() && stripped.startsWith(prefix)) {
            stripped = stripped.substring(prefix.length());
            byte[] match = cache.get(ResourceLocation.fromNamespaceAndPath(namespace, stripped));
            if (match != null) {
                return match;
            }
            byte[] prefixedMatch = cache.get(ResourceLocation.fromNamespaceAndPath(namespace, prefix + stripped));
            if (prefixedMatch != null) {
                return prefixedMatch;
            }
        }

        // Same-namespace simple filename fallback (e.g. "ns:katana_ultimate" -> "ns:ultimates/katana_ultimate")
        if (!stripped.contains("/")) {
            for (Map.Entry<ResourceLocation, byte[]> entry : cache.entrySet()) {
                ResourceLocation key = entry.getKey();
                if (!key.getNamespace().equals(namespace)) {
                    continue;
                }
                String keyNormalized = normalizeAssetPath(key.getPath(), extension, prefix);
                if (extractSimpleAssetName(keyNormalized).equals(stripped)) {
                    return entry.getValue();
                }
            }
        }

        return null;
    }

    private static final List<String> DEFAULT_DATAPACK_SCAN_DIRS = List.of(
            "assets", "sounds", "textures", "audio", "scripts", "vfx", "icons"
    );
    private static final Set<String> REGISTERED_DATAPACK_SCAN_DIRS = ConcurrentHashMap.newKeySet();

    /**
     * Registers extra top-level datapack directories to seed {@link #listResourcesAcrossAllFolders}
     * when scanning custom or mocked resource managers.
     */
    public static void registerDatapackScanDirs(String... dirs) {
        if (dirs == null) {
            return;
        }
        for (String dir : dirs) {
            if (isValidDirectorySegment(dir)) {
                REGISTERED_DATAPACK_SCAN_DIRS.add(dir.trim());
            }
        }
    }

    /**
     * Lists resources across all datapack directories without invoking {@code ResourceManager.listResources("", ...)},
     * which vanilla {@code PathPackResources}/{@code VanillaPackResources} reject via {@code FileUtil.decomposePath("")}.
     * Discovers top-level directories and root files dynamically from all loaded packs, then delegates to
     * {@link ResourceManager#listResources(String, Predicate)}.
     *
     * @param resourceManager Active server ResourceManager.
     * @param filter          Predicate matching target resource locations.
     * @return Aggregated map of discovered ResourceLocations to Resources.
     */
    public static Map<ResourceLocation, Resource> listResourcesAcrossAllFolders(
            ResourceManager resourceManager,
            Predicate<ResourceLocation> filter
    ) {
        Map<ResourceLocation, Resource> collected = new LinkedHashMap<>();
        if (resourceManager == null || filter == null) {
            return collected;
        }
        HnsBootstrapManager.ensureBootstrapped();

        Set<String> directories = new LinkedHashSet<>(DEFAULT_DATAPACK_SCAN_DIRS);
        directories.addAll(REGISTERED_DATAPACK_SCAN_DIRS);
        Set<ResourceLocation> rootCandidateFiles = new LinkedHashSet<>();

        Set<PackResources> visitedPacks = Collections.newSetFromMap(new IdentityHashMap<>());
        try (Stream<PackResources> packStream = resourceManager.listPacks()) {
            packStream.forEach(pack -> collectTopLevelEntries(pack, filter, directories, rootCandidateFiles, visitedPacks));
        }

        for (String dir : directories) {
            if (isValidDirectorySegment(dir)) {
                collected.putAll(resourceManager.listResources(dir, filter));
            }
        }

        for (ResourceLocation rootLoc : rootCandidateFiles) {
            if (!collected.containsKey(rootLoc)) {
                resourceManager.getResource(rootLoc).ifPresent(res -> collected.put(rootLoc, res));
            }
        }

        return collected;
    }

    private static void collectTopLevelEntries(
            PackResources pack,
            Predicate<ResourceLocation> filter,
            Set<String> directories,
            Set<ResourceLocation> rootCandidateFiles,
            Set<PackResources> visitedPacks
    ) {
        if (pack == null || !visitedPacks.add(pack)) {
            return;
        }

        if (pack instanceof PathPackResources pathPack) {
            Path root = readFieldValue(pathPack, PathPackResources.class, "root", Path.class);
            if (root != null) {
                scanNioRoot(root, pack.getNamespaces(PackType.SERVER_DATA), filter, directories, rootCandidateFiles);
            }
            return;
        }

        if (pack instanceof VanillaPackResources vanillaPack) {
            @SuppressWarnings("unchecked")
            Map<PackType, List<Path>> pathsMap = readFieldValue(vanillaPack, VanillaPackResources.class, "pathsForType", Map.class);
            if (pathsMap != null) {
                List<Path> serverPaths = pathsMap.get(PackType.SERVER_DATA);
                if (serverPaths != null) {
                    for (Path serverPath : serverPaths) {
                        scanDataFolderDirectories(serverPath, vanillaPack.getNamespaces(PackType.SERVER_DATA), filter, directories, rootCandidateFiles);
                    }
                }
            }
            return;
        }

        if (pack instanceof FilePackResources filePack) {
            scanZipPack(filePack, filter, directories, rootCandidateFiles);
            return;
        }

        // Unwrap composite or delegating packs (e.g. CompositePackResources, NeoForge DelegatingPackResources)
        for (Class<?> clazz = pack.getClass(); clazz != null && clazz != Object.class; clazz = clazz.getSuperclass()) {
            for (Field field : clazz.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    Object value = field.get(pack);
                    if (value instanceof PackResources childPack) {
                        collectTopLevelEntries(childPack, filter, directories, rootCandidateFiles, visitedPacks);
                    } else if (value instanceof Collection<?> collection) {
                        for (Object element : collection) {
                            if (element instanceof PackResources childPack) {
                                collectTopLevelEntries(childPack, filter, directories, rootCandidateFiles, visitedPacks);
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static void scanNioRoot(
            Path root,
            Set<String> namespaces,
            Predicate<ResourceLocation> filter,
            Set<String> directories,
            Set<ResourceLocation> rootCandidateFiles
    ) {
        Path dataDir = root.resolve(PackType.SERVER_DATA.getDirectory());
        scanDataFolderDirectories(dataDir, namespaces, filter, directories, rootCandidateFiles);
    }

    private static void scanDataFolderDirectories(
            Path dataDir,
            Set<String> namespaces,
            Predicate<ResourceLocation> filter,
            Set<String> directories,
            Set<ResourceLocation> rootCandidateFiles
    ) {
        if (dataDir == null || !Files.isDirectory(dataDir) || namespaces == null) {
            return;
        }

        for (String namespace : namespaces) {
            Path nsDir = dataDir.resolve(namespace);
            if (!Files.isDirectory(nsDir)) {
                continue;
            }
            try (Stream<Path> children = Files.list(nsDir)) {
                children.forEach(child -> {
                    String name = child.getFileName().toString();
                    if (Files.isDirectory(child)) {
                        if (isValidDirectorySegment(name)) {
                            directories.add(name);
                        }
                    } else if (Files.isRegularFile(child)) {
                        ResourceLocation loc = ResourceLocation.tryBuild(namespace, name);
                        if (loc != null && filter.test(loc)) {
                            rootCandidateFiles.add(loc);
                        }
                    }
                });
            } catch (Exception ignored) {
            }
        }
    }

    private static void scanZipPack(
            FilePackResources filePack,
            Predicate<ResourceLocation> filter,
            Set<String> directories,
            Set<ResourceLocation> rootCandidateFiles
    ) {
        try {
            Object zipAccess = readFieldValue(filePack, FilePackResources.class, "zipFileAccess", Object.class);
            if (zipAccess == null) {
                return;
            }
            Method getZipMethod = zipAccess.getClass().getDeclaredMethod("getOrCreateZipFile");
            getZipMethod.setAccessible(true);
            ZipFile zipFile = (ZipFile) getZipMethod.invoke(zipAccess);
            if (zipFile == null) {
                return;
            }

            String prefix = readFieldValue(filePack, FilePackResources.class, "prefix", String.class);
            String basePrefix = (prefix == null || prefix.isEmpty()) ? "data/" : (prefix.endsWith("/") ? prefix + "data/" : prefix + "/data/");

            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String entryName = entry.getName();
                if (!entryName.startsWith(basePrefix)) {
                    continue;
                }
                String afterData = entryName.substring(basePrefix.length());
                int nsSlash = afterData.indexOf('/');
                if (nsSlash <= 0) {
                    continue;
                }
                String namespace = afterData.substring(0, nsSlash);
                String remainder = afterData.substring(nsSlash + 1);
                if (remainder.isEmpty()) {
                    continue;
                }
                int dirSlash = remainder.indexOf('/');
                if (dirSlash > 0) {
                    String topDir = remainder.substring(0, dirSlash);
                    if (isValidDirectorySegment(topDir)) {
                        directories.add(topDir);
                    }
                } else if (!entry.isDirectory()) {
                    ResourceLocation loc = ResourceLocation.tryBuild(namespace, remainder);
                    if (loc != null && filter.test(loc)) {
                        rootCandidateFiles.add(loc);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static <T> T readFieldValue(Object target, Class<?> owner, String fieldName, Class<T> expectedType) {
        try {
            Field field = owner.getDeclaredField(fieldName);
            field.setAccessible(true);
            Object val = field.get(target);
            return expectedType.isInstance(val) ? expectedType.cast(val) : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static boolean isValidDirectorySegment(String dir) {
        return dir != null
                && !dir.isEmpty()
                && !".".equals(dir)
                && !"..".equals(dir)
                && !dir.endsWith("/")
                && ResourceLocation.isValidPath(dir);
    }
}
