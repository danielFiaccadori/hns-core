package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener loading reusable {@link ScriptLibrary} definitions from datapacks
 * under {@code data/<namespace>/libraries/*.hns} (as well as {@code script_libraries/} and {@code utils/}).
 * Supports lookups by canonical {@link ResourceLocation} or by exact/case-insensitive {@code setup.id} alias.
 */
public class ScriptLibraryLoader extends HnsScriptReloadListener {

    public static final ScriptLibraryLoader INSTANCE = new ScriptLibraryLoader();

    public final Map<ResourceLocation, ScriptLibrary> libraries = new ConcurrentHashMap<>();
    private final Map<String, ScriptLibrary> aliasIndex = new ConcurrentHashMap<>();

    public ScriptLibraryLoader() {
        super("libraries", "library", "script_libraries", "utils");
    }

    /**
     * Resolves a registered library by exact alias ({@code combatUtils}), full ID
     * ({@code hackersandslashers:combat_utils}), or normalized path.
     *
     * @param idOrAlias Library identifier or alias.
     * @return The matching {@link ScriptLibrary}, or {@code null} if not registered.
     */
    @Nullable
    public ScriptLibrary getLibrary(@Nullable String idOrAlias) {
        if (idOrAlias == null || idOrAlias.isBlank()) {
            return null;
        }
        String clean = idOrAlias.trim();
        ScriptLibrary exact = this.aliasIndex.get(clean);
        if (exact != null) {
            return exact;
        }
        ScriptLibrary lowerMatch = this.aliasIndex.get(clean.toLowerCase(Locale.ROOT));
        if (lowerMatch != null) {
            return lowerMatch;
        }
        String qualified = clean.contains(":") ? clean : HackersAndSlashers.MODID + ":" + clean.toLowerCase(Locale.ROOT);
        ResourceLocation loc = ResourceLocation.tryParse(qualified);
        return loc != null ? this.libraries.get(loc) : null;
    }

    @Nullable
    public ScriptLibrary getLibrary(@Nullable ResourceLocation id) {
        return id != null ? this.libraries.get(id) : null;
    }

    public Map<ResourceLocation, ScriptLibrary> getAllLibraries() {
        return Collections.unmodifiableMap(this.libraries);
    }

    /**
     * Registers or replaces a single {@link ScriptLibrary} in memory along with its lookup aliases.
     *
     * @param library The library instance to register.
     */
    public void registerLibrary(ScriptLibrary library) {
        if (library == null || library.getId() == null) {
            return;
        }
        this.libraries.put(library.getId(), library);
        indexAliases(this.aliasIndex, library);
    }

    /**
     * Atomically replaces all loaded libraries and rebuilds the alias index.
     *
     * @param loaded New library map to apply.
     */
    public void replaceAll(Map<ResourceLocation, ScriptLibrary> loaded) {
        Map<String, ScriptLibrary> nextAliases = new HashMap<>();
        if (loaded != null) {
            for (ScriptLibrary library : loaded.values()) {
                indexAliases(nextAliases, library);
            }
        }
        replaceMapContents(this.libraries, loaded != null ? loaded : Collections.emptyMap());
        replaceMapContents(this.aliasIndex, nextAliases);
    }

    private static void indexAliases(Map<String, ScriptLibrary> targetIndex, ScriptLibrary library) {
        if (library == null) {
            return;
        }
        String alias = library.getCallAlias();
        if (alias != null && !alias.isBlank()) {
            targetIndex.put(alias, library);
            targetIndex.putIfAbsent(alias.toLowerCase(Locale.ROOT), library);
        }
        if (library.getId() != null) {
            targetIndex.put(library.getId().toString(), library);
            targetIndex.putIfAbsent(library.getId().getPath(), library);
        }
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, ScriptLibrary> loaded = new HashMap<>();

        map.forEach((rawId, json) -> {
            try {
                if (!json.isJsonObject()) {
                    return;
                }
                String path = rawId.getPath();
                if (path.contains("/")) {
                    path = path.substring(path.lastIndexOf('/') + 1);
                }
                ResourceLocation cleanId = ResourceLocation.fromNamespaceAndPath(rawId.getNamespace(), path);

                ParsedHnsScript parsed = getParsedScript(rawId);
                if (parsed == null) {
                    parsed = getParsedScript(cleanId);
                }

                ScriptLibrary library = parsed != null
                        ? ScriptLibrary.fromParsedScript(parsed, cleanId)
                        : ScriptLibrary.fromJson(json.getAsJsonObject(), cleanId);

                loaded.put(library.getId(), library);
            } catch (Exception e) {
                FancyLogger.recordDatapackError(
                        "LIBRARY_PARSE",
                        rawId.toString(),
                        "Library parsing error: " + e.getMessage(),
                        "Check library setup.id and action syntax."
                );
            }
        });

        replaceAll(loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} script libraries from datapacks", this.libraries.size());
    }
}

