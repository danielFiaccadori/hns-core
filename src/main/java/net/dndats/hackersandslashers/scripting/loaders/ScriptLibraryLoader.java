package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.HnsStandardLibraries;
import net.dndats.hackersandslashers.scripting.ast.HnsLibraryCallable;
import net.dndats.hackersandslashers.scripting.ast.NativeLibraryFunction;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Reload listener loading reusable {@link ScriptLibrary} definitions from datapacks
 * under {@code data/<namespace>/libraries/*.hns} (as well as {@code script_libraries/} and {@code utils/}).
 * Supports lookups by canonical {@link ResourceLocation} or by exact/case-insensitive {@code setup.id} alias.
 */
public class ScriptLibraryLoader extends HnsScriptReloadListener {

    public static final ScriptLibraryLoader INSTANCE = new ScriptLibraryLoader();

    public final Map<ResourceLocation, ScriptLibrary> libraries = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, ScriptLibrary> coreLibraries = new ConcurrentHashMap<>();
    private final Set<String> protectedCoreAliases = ConcurrentHashMap.newKeySet();
    private final Map<ResourceLocation, ScriptLibrary> nativeLibraries = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, ScriptLibrary> datapackLibraries = new ConcurrentHashMap<>();
    private final Map<String, ScriptLibrary> aliasIndex = new ConcurrentHashMap<>();

    public ScriptLibraryLoader() {
        super("libraries", "library", "script_libraries", "utils");
        HnsStandardLibraries.registerCoreLibraries(this);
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
     * Checks whether the given library ID or alias belongs to an immutable built-in core standard library.
     *
     * @param idOrAlias Library call alias or resource location string.
     * @return {@code true} if the identifier is protected as a core standard library.
     */
    public boolean isProtectedCoreLibrary(@Nullable String idOrAlias) {
        if (idOrAlias == null || idOrAlias.isBlank()) {
            return false;
        }
        String normalized = idOrAlias.trim().toLowerCase(Locale.ROOT);
        if (this.protectedCoreAliases.contains(normalized)) {
            return true;
        }
        int colon = normalized.indexOf(':');
        if (colon > 0) {
            String ns = normalized.substring(0, colon);
            String path = normalized.substring(colon + 1);
            if (HackersAndSlashers.MODID.equals(ns) && this.protectedCoreAliases.contains(path)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether the given {@link ResourceLocation} belongs to an immutable built-in core standard library.
     *
     * @param id Library resource location.
     * @return {@code true} if protected.
     */
    public boolean isProtectedCoreLibrary(@Nullable ResourceLocation id) {
        return id != null && isProtectedCoreLibrary(id.toString());
    }

    /**
     * Registers a protected built-in core standard library function that survives reloads,
     * multiplayer syncs, and {@link #clearNativeLibraries()}, and cannot be overridden by datapacks or external mods.
     *
     * @param libraryAlias         Core library call alias (e.g. {@code "entity"}, {@code "time"}, {@code "combat"}).
     * @param functionName         Exported function name inside the library.
     * @param positionalParamNames Optional ordered parameter names mapped from positional call arguments.
     * @param callback             Native Java implementation.
     */
    public synchronized void registerCoreFunction(
            String libraryAlias,
            String functionName,
            @Nullable List<String> positionalParamNames,
            Function<Map<String, Object>, Object> callback
    ) {
        if (libraryAlias == null || libraryAlias.isBlank()
                || functionName == null || functionName.isBlank()
                || callback == null) {
            return;
        }
        String alias = libraryAlias.trim();
        if (ScriptLibrary.RESERVED_EVENT_NAMESPACE.equalsIgnoreCase(alias)) {
            return;
        }
        this.protectedCoreAliases.add(alias.toLowerCase(Locale.ROOT));
        ResourceLocation canonicalId = ScriptLibrary.resolveCanonicalResourceId(alias, HackersAndSlashers.MODID);
        ScriptLibrary coreLib = this.coreLibraries.computeIfAbsent(canonicalId, id -> new ScriptLibrary(id, alias));
        coreLib.registerCallable(new NativeLibraryFunction(functionName.trim(), positionalParamNames, callback));
        reconcileWithNativeLibraries();
    }

    /**
     * Registers or replaces a single {@link ScriptLibrary} in memory along with its lookup aliases,
     * preserving overlaid native Java/IMC functions. Protected core standard libraries cannot be replaced.
     *
     * @param library The library instance to register.
     */
    public synchronized void registerLibrary(ScriptLibrary library) {
        if (library == null || library.getId() == null) {
            return;
        }
        if (isProtectedCoreLibrary(library.getCallAlias()) || isProtectedCoreLibrary(library.getId())) {
            FancyLogger.recordDatapackError(
                    "CORE_LIBRARY_PROTECTED",
                    library.getId().toString(),
                    "Cannot override protected core standard library '" + library.getCallAlias() + "'.",
                    "Use a unique library setup.id instead of reserved core libraries."
            );
            return;
        }
        this.datapackLibraries.put(library.getId(), library);
        reconcileWithNativeLibraries();
    }

    /**
     * Registers a native Java callback onto a persistent library entry preserved across datapack reloads
     * and multiplayer sync updates. Merges seamlessly onto any datapack library sharing the ID or call alias.
     * Protected core standard libraries cannot be modified by external mods or IMC.
     *
     * @param libraryIdOrAlias     Library call alias or resource identifier (e.g. {@code "mod_x"} or {@code "tools"}).
     * @param defaultNamespace     Fallback namespace when {@code libraryIdOrAlias} has no {@code namespace:}.
     * @param functionName         Exported callable name inside the library.
     * @param positionalParamNames Optional parameter names mapped from positional call arguments.
     * @param callback             Java implementation returning an optional script value.
     */
    public synchronized void registerNativeFunction(
            String libraryIdOrAlias,
            @Nullable String defaultNamespace,
            String functionName,
            @Nullable List<String> positionalParamNames,
            Function<Map<String, Object>, Object> callback
    ) {
        if (libraryIdOrAlias == null || libraryIdOrAlias.isBlank()
                || functionName == null || functionName.isBlank()
                || callback == null) {
            return;
        }
        String alias = libraryIdOrAlias.trim();
        if (ScriptLibrary.RESERVED_EVENT_NAMESPACE.equalsIgnoreCase(alias)) {
            return;
        }
        if (isProtectedCoreLibrary(alias)) {
            FancyLogger.recordDatapackError(
                    "CORE_LIBRARY_PROTECTED",
                    alias + "." + functionName,
                    "External mods cannot register or override functions inside protected core library '" + alias + "'.",
                    "Register functions under your own mod library namespace."
            );
            return;
        }
        String ns = (defaultNamespace != null && !defaultNamespace.isBlank())
                ? defaultNamespace.trim()
                : HackersAndSlashers.MODID;
        ResourceLocation canonicalId = ScriptLibrary.resolveCanonicalResourceId(alias, ns);
        if (isProtectedCoreLibrary(canonicalId)) {
            return;
        }
        ScriptLibrary nativeLib = this.nativeLibraries.computeIfAbsent(canonicalId, id -> new ScriptLibrary(id, alias));
        nativeLib.registerCallable(new NativeLibraryFunction(functionName.trim(), positionalParamNames, callback));
        reconcileWithNativeLibraries();
    }

    /**
     * Clears Java/IMC native library registrations (intended for test isolation).
     */
    public synchronized void clearNativeLibraries() {
        this.nativeLibraries.clear();
        reconcileWithNativeLibraries();
    }

    /**
     * Atomically replaces all loaded datapack libraries, preserving and overlaying any
     * protected core and native Java/IMC library registrations, and rebuilds the alias index.
     *
     * @param loaded New library map to apply.
     */
    public synchronized void replaceAll(Map<ResourceLocation, ScriptLibrary> loaded) {
        this.datapackLibraries.clear();
        if (loaded != null) {
            for (Map.Entry<ResourceLocation, ScriptLibrary> entry : loaded.entrySet()) {
                ScriptLibrary lib = entry.getValue();
                if (lib == null) {
                    continue;
                }
                if (isProtectedCoreLibrary(entry.getKey()) || isProtectedCoreLibrary(lib.getCallAlias())) {
                    continue;
                }
                this.datapackLibraries.put(entry.getKey(), lib);
            }
        }
        reconcileWithNativeLibraries();
    }

    private void reconcileWithNativeLibraries() {
        Map<ResourceLocation, ScriptLibrary> merged = new HashMap<>();
        for (Map.Entry<ResourceLocation, ScriptLibrary> entry : this.datapackLibraries.entrySet()) {
            ScriptLibrary lib = entry.getValue();
            if (isProtectedCoreLibrary(entry.getKey()) || isProtectedCoreLibrary(lib.getCallAlias())) {
                continue;
            }
            merged.put(entry.getKey(), copyLibrary(lib));
        }

        for (ScriptLibrary nativeLib : this.nativeLibraries.values()) {
            if (isProtectedCoreLibrary(nativeLib.getId()) || isProtectedCoreLibrary(nativeLib.getCallAlias())) {
                continue;
            }
            ScriptLibrary target = findMergeTarget(merged, nativeLib);
            if (target == null) {
                target = copyLibrary(nativeLib);
                merged.put(target.getId(), target);
            } else {
                for (HnsLibraryCallable callable : nativeLib.getCallables().values()) {
                    target.registerCallable(callable);
                }
            }
        }

        for (ScriptLibrary coreLib : this.coreLibraries.values()) {
            merged.put(coreLib.getId(), copyLibrary(coreLib));
        }

        Map<String, ScriptLibrary> nextAliases = new HashMap<>();
        for (ScriptLibrary library : merged.values()) {
            indexAliases(nextAliases, library);
        }
        replaceMapContents(this.libraries, merged);
        replaceMapContents(this.aliasIndex, nextAliases);
    }

    @Nullable
    private static ScriptLibrary findMergeTarget(Map<ResourceLocation, ScriptLibrary> merged, ScriptLibrary nativeLib) {
        ScriptLibrary byId = merged.get(nativeLib.getId());
        if (byId != null) {
            return byId;
        }
        String alias = nativeLib.getCallAlias();
        if (alias == null || alias.isBlank()) {
            return null;
        }
        for (ScriptLibrary candidate : merged.values()) {
            if (alias.equalsIgnoreCase(candidate.getCallAlias())) {
                return candidate;
            }
        }
        return null;
    }

    private static ScriptLibrary copyLibrary(ScriptLibrary source) {
        ScriptLibrary copy = new ScriptLibrary(source.getId(), source.getCallAlias());
        if (!source.getStaticVariables().isEmpty()) {
            copy.getStaticVariables().putAll(source.getStaticVariables());
        }
        if (!source.getInitialLocalVariables().isEmpty()) {
            copy.getInitialLocalVariables().putAll(source.getInitialLocalVariables());
        }
        if (!source.getPersistentVariables().isEmpty()) {
            copy.getPersistentVariables().putAll(source.getPersistentVariables());
        }
        for (HnsLibraryCallable callable : source.getCallables().values()) {
            copy.registerCallable(callable);
        }
        return copy;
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

                if (isProtectedCoreLibrary(library.getCallAlias()) || isProtectedCoreLibrary(library.getId())) {
                    FancyLogger.recordDatapackError(
                            "CORE_LIBRARY_PROTECTED",
                            rawId.toString(),
                            "Datapacks cannot override protected core library '" + library.getCallAlias() + "'.",
                            "Rename setup.id in your library script."
                    );
                    return;
                }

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

