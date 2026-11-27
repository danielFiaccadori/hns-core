package net.dndats.hnscript.scripting.loaders;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.HnsParserHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Abstract reload listener for Hackers 'n Slashers script systems.
 * Scans for {@code .hns} script files strictly inside {@code data/<namespace>/scripts/},
 * matching declared root object types and deriving the default resource identifier from the filename.
 * Falls back to scanning declared directories for legacy {@code .json} files when configured.
 */
public abstract class HnsScriptReloadListener extends SimplePreparableReloadListener<Map<ResourceLocation, JsonElement>> {

    public static final String SCRIPTS_ROOT_DIRECTORY = "scripts";

    private final String directory;
    private final String expectedRootType;
    private final List<String> alternateDirectories;
    protected final Map<ResourceLocation, ParsedHnsScript> parsedScripts = new ConcurrentHashMap<>();
    protected final Map<ResourceLocation, String> rawHnsSources = new ConcurrentHashMap<>();
    protected final Map<ResourceLocation, String> rawJsonSources = new ConcurrentHashMap<>();

    protected HnsScriptReloadListener(String directory, String expectedRootType, String... alternateDirectories) {
        this.directory = directory;
        this.expectedRootType = expectedRootType;
        this.alternateDirectories = alternateDirectories != null ? List.of(alternateDirectories) : List.of();
    }

    protected HnsScriptReloadListener(String directory, String expectedRootType) {
        this(directory, expectedRootType, new String[0]);
    }

    protected HnsScriptReloadListener(String directory) {
        this(directory, null);
    }

    public String getDirectory() {
        return directory;
    }

    public String getExpectedRootType() {
        return expectedRootType;
    }

    public ParsedHnsScript getParsedScript(ResourceLocation id) {
        if (id == null) return null;
        return this.parsedScripts.get(id);
    }

    /**
     * Returns an immutable snapshot of all raw {@code .hns} script sources loaded during the last prepare phase.
     *
     * @return Map of normalized script IDs to raw UTF-8 script source text.
     */
    public Map<ResourceLocation, String> getRawHnsSourcesSnapshot() {
        return Map.copyOf(this.rawHnsSources);
    }

    /**
     * Returns an immutable snapshot of all legacy {@code .json} script sources loaded during the last prepare phase.
     *
     * @return Map of normalized script IDs to raw UTF-8 JSON text.
     */
    public Map<ResourceLocation, String> getRawJsonSourcesSnapshot() {
        return Map.copyOf(this.rawJsonSources);
    }

    /**
     * Resolves the canonical {@link ResourceLocation} ID for a discovered script file.
     * Defaults to namespace + simple filename without extension, and can be overridden by loaders
     * that preserve relative subdirectories (e.g. {@code moves/mobs/zombie_attack}).
     *
     * @param fileLocation  Full resource path inside the datapack.
     * @param baseDirectory Directory prefix currently being scanned.
     * @return Normalized script identifier.
     */
    protected ResourceLocation resolveScriptId(ResourceLocation fileLocation, String baseDirectory) {
        String simpleName = HnsParserHelper.extractSimpleFileName(fileLocation.getPath());
        return ResourceLocation.fromNamespaceAndPath(fileLocation.getNamespace(), simpleName);
    }

    /**
     * Hook invoked when multiple {@code .hns} scripts resolve to the same {@link ResourceLocation} ID.
     * Loaders with priority-based overrides (such as {@link MobBehaviorOverrideLoader}) can override this
     * to keep whichever entry carries higher priority instead of emitting a duplicate warning.
     *
     * @param scriptId   Resolved target identifier.
     * @param existing   Already staged root JSON object.
     * @param candidate  Newly discovered root JSON object.
     * @return {@code true} to replace the existing entry with {@code candidate}.
     */
    protected boolean shouldReplaceDuplicateEntry(
            ResourceLocation scriptId,
            JsonObject existing,
            JsonObject candidate
    ) {
        return true;
    }

    /**
     * Whether duplicate script IDs resolving from multiple paths should emit a diagnostic warning.
     */
    protected boolean warnOnDuplicateScriptId() {
        return true;
    }

    /**
     * Resolves a script ID relative to the scanned directory, preserving nested subfolder paths
     * when the resource resides under any candidate prefix (including {@code scripts/<dir>})
     * and falling back to the simple filename otherwise.
     *
     * @param fileLocation  Full resource path inside the datapack.
     * @param baseDirectory Primary directory prefix to strip if present.
     * @return Subpath-preserving resource identifier.
     */
    protected static ResourceLocation resolveRelativeScriptId(ResourceLocation fileLocation, String baseDirectory) {
        return resolveRelativeScriptId(fileLocation, new String[]{baseDirectory});
    }

    /**
     * Resolves a script ID relative to the first matching prefix among {@code baseDirectories}
     * (checking both {@code scripts/<dir>} and {@code <dir>}), preserving nested subfolder paths.
     *
     * @param fileLocation    Full resource path inside the datapack.
     * @param baseDirectories Candidate directory prefixes to strip.
     * @return Subpath-preserving resource identifier.
     */
    protected static ResourceLocation resolveRelativeScriptId(ResourceLocation fileLocation, String... baseDirectories) {
        String stripped = HnsParserHelper.stripScriptExtension(fileLocation.getPath());
        if (baseDirectories != null) {
            for (String candidate : baseDirectories) {
                if (candidate == null || candidate.isEmpty()) {
                    continue;
                }
                String normalizedCandidate = candidate.endsWith("/") ? candidate : candidate + "/";
                if (stripped.startsWith(normalizedCandidate)) {
                    return ResourceLocation.fromNamespaceAndPath(
                            fileLocation.getNamespace(),
                            stripped.substring(normalizedCandidate.length())
                    );
                }
                if (!normalizedCandidate.startsWith(SCRIPTS_ROOT_DIRECTORY + "/")) {
                    String scriptsPrefixed = SCRIPTS_ROOT_DIRECTORY + "/" + normalizedCandidate;
                    if (stripped.startsWith(scriptsPrefixed)) {
                        return ResourceLocation.fromNamespaceAndPath(
                                fileLocation.getNamespace(),
                                stripped.substring(scriptsPrefixed.length())
                        );
                    }
                }
            }
        }
        String simpleName = HnsParserHelper.extractSimpleFileName(fileLocation.getPath());
        return ResourceLocation.fromNamespaceAndPath(fileLocation.getNamespace(), simpleName);
    }

    @Override
    protected @NotNull Map<ResourceLocation, JsonElement> prepare(@NotNull ResourceManager resourceManager,
                                                                   @NotNull ProfilerFiller profiler) {
        this.parsedScripts.clear();
        this.rawHnsSources.clear();
        this.rawJsonSources.clear();
        Map<ResourceLocation, JsonElement> result = new HashMap<>();
        Set<ResourceLocation> hnsLoadedIds = new HashSet<>();
        Set<ResourceLocation> seenFileLocations = new HashSet<>();

        // 1. Scan for .hns files strictly inside data/<namespace>/scripts/ when expectedRootType is declared
        if (this.expectedRootType != null) {
            Map<ResourceLocation, Resource> allHnsResources = resourceManager.listResources(
                    SCRIPTS_ROOT_DIRECTORY, path -> HnsParserHelper.isHnsFile(path.getPath()));

            for (Map.Entry<ResourceLocation, Resource> entry : allHnsResources.entrySet()) {
                ResourceLocation fileLocation = entry.getKey();
                if (!seenFileLocations.add(fileLocation)) {
                    continue;
                }
                ResourceLocation cleanId = resolveScriptId(fileLocation, this.directory);

                try (InputStream stream = entry.getValue().open()) {
                    String rawSource = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                    ParsedHnsScript script = HnsExtensionInterpreter.interpretScript(rawSource, fileLocation.toString());
                    if (script != null && script.isType(this.expectedRootType)) {
                        if (hnsLoadedIds.contains(cleanId)) {
                            if (warnOnDuplicateScriptId()) {
                                FancyLogger.recordDatapackError("HNS_DUPLICATE_ID", cleanId.toString(),
                                        "Multiple .hns files resolve to the same ID: " + fileLocation,
                                        "Rename one of the files to avoid identifier collision.");
                            }
                            JsonElement existingEl = result.get(cleanId);
                            if (existingEl != null && existingEl.isJsonObject()
                                    && !shouldReplaceDuplicateEntry(cleanId, existingEl.getAsJsonObject(), script.rootObject())) {
                                continue;
                            }
                        }
                        result.put(cleanId, script.rootObject());
                        this.parsedScripts.put(cleanId, script);
                        this.rawHnsSources.put(cleanId, rawSource);
                        hnsLoadedIds.add(cleanId);
                    }
                } catch (Exception e) {
                    FancyLogger.recordDatapackError("HNS_RELOAD_ERROR", fileLocation.toString(),
                            "Failed to load script: " + e.getMessage(), "Verify file accessibility and syntax.");
                    HnScriptMod.LOGGER.error("Failed to read script resource {}:", fileLocation, e);
                }
            }
        }

        // 2. Scan legacy directories for .json fallback
        Set<String> jsonDirectories = new LinkedHashSet<>();
        if (this.directory != null && !this.directory.isEmpty()) {
            jsonDirectories.add(this.directory);
        }
        jsonDirectories.addAll(this.alternateDirectories);

        for (String prefix : jsonDirectories) {
            Map<ResourceLocation, Resource> jsonResources = resourceManager.listResources(prefix,
                    path -> HnsParserHelper.isJsonFile(path.getPath())
                            && !HnsParserHelper.isBedrockAssetFile(path.getPath()));

            for (Map.Entry<ResourceLocation, Resource> entry : jsonResources.entrySet()) {
                ResourceLocation fileLocation = entry.getKey();
                ResourceLocation cleanId = resolveScriptId(fileLocation, prefix);

                if (hnsLoadedIds.contains(cleanId)) {
                    continue;
                }

                try (InputStream stream = entry.getValue().open()) {
                    String rawJson = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                    JsonObject json = HnsExtensionInterpreter.interpret(rawJson, fileLocation.toString());
                    if (json != null) {
                        result.put(cleanId, json);
                        this.rawJsonSources.put(cleanId, rawJson);
                    }
                } catch (Exception e) {
                    FancyLogger.recordDatapackError("HNS_RELOAD_ERROR", fileLocation.toString(),
                            "Failed to load legacy json script: " + e.getMessage(), "Verify JSON syntax.");
                    HnScriptMod.LOGGER.error("Failed to read legacy script resource {}:", fileLocation, e);
                }
            }
        }

        return result;
    }

    /**
     * Atomically reconciles a concurrent target map with newly loaded entries without clearing it first,
     * preventing readers on other threads from observing an empty window during datapack reloads.
     *
     * @param target   Concurrent map exposed to runtime/render callers.
     * @param incoming Newly prepared entries from the reload phase.
     */
    public static <K, V> void replaceMapContents(Map<K, V> target, Map<K, V> incoming) {
        target.putAll(incoming);
        target.keySet().retainAll(incoming.keySet());
    }
}
