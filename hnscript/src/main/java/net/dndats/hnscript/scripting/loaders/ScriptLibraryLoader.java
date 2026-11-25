package net.dndats.hnscript.scripting.loaders;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.ast.HnsLibraryCallable;
import net.dndats.hnscript.scripting.ast.NativeLibraryFunction;
import net.dndats.hnscript.scripting.execution.HnsCoreLibraries;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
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
 * Central registry managing Java-annotated ({@code @HnsLibrary}) and programmatically registered
 * script libraries invoked via {@code <libraryId>.<functionName>(...)}.
 */
public class ScriptLibraryLoader {

    public static final ScriptLibraryLoader INSTANCE = new ScriptLibraryLoader();

    public final Map<ResourceLocation, ScriptLibrary> libraries = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, ScriptLibrary> coreLibraries = new ConcurrentHashMap<>();
    private final Set<String> protectedCoreAliases = ConcurrentHashMap.newKeySet();
    private final Map<ResourceLocation, ScriptLibrary> nativeLibraries = new ConcurrentHashMap<>();
    private final Map<String, ScriptLibrary> aliasIndex = new ConcurrentHashMap<>();

    public ScriptLibraryLoader() {
        HnsCoreLibraries.registerCoreLibraries(this);
        HnsBootstrapManager.ensureBootstrapped();
    }

    @Nullable
    public ScriptLibrary getLibrary(@Nullable String idOrAlias) {
        HnsBootstrapManager.ensureBootstrapped();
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
        String qualified = clean.contains(":")
                ? clean
                : HnScriptMod.defaultNamespace() + ":" + clean.toLowerCase(Locale.ROOT);
        ResourceLocation loc = ResourceLocation.tryParse(qualified);
        return loc != null ? this.libraries.get(loc) : null;
    }

    @Nullable
    public ScriptLibrary getLibrary(@Nullable ResourceLocation id) {
        HnsBootstrapManager.ensureBootstrapped();
        return id != null ? this.libraries.get(id) : null;
    }

    public Map<ResourceLocation, ScriptLibrary> getAllLibraries() {
        HnsBootstrapManager.ensureBootstrapped();
        return Collections.unmodifiableMap(this.libraries);
    }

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
            if ((HnScriptMod.MODID.equals(ns) || HnScriptMod.defaultNamespace().equals(ns))
                    && this.protectedCoreAliases.contains(path)) {
                return true;
            }
        }
        return false;
    }

    public boolean isProtectedCoreLibrary(@Nullable ResourceLocation id) {
        return id != null && isProtectedCoreLibrary(id.toString());
    }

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
        ResourceLocation canonicalId = ScriptLibrary.resolveCanonicalResourceId(alias, HnScriptMod.defaultNamespace());
        ScriptLibrary coreLib = this.coreLibraries.computeIfAbsent(canonicalId, id -> new ScriptLibrary(id, alias));
        coreLib.registerCallable(new NativeLibraryFunction(functionName.trim(), positionalParamNames, callback));
        rebuildLibraryIndex();
    }

    public synchronized void registerLibrary(ScriptLibrary library) {
        if (library == null || library.getId() == null) {
            return;
        }
        if (isProtectedCoreLibrary(library.getCallAlias()) || isProtectedCoreLibrary(library.getId())) {
            FancyLogger.recordDatapackError(
                    "CORE_LIBRARY_PROTECTED",
                    library.getId().toString(),
                    "Cannot override protected core standard library '" + library.getCallAlias() + "'.",
                    "Use a unique library id instead of reserved core libraries."
            );
            return;
        }
        this.nativeLibraries.put(library.getId(), copyLibrary(library));
        rebuildLibraryIndex();
    }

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
                : HnScriptMod.defaultNamespace();
        ResourceLocation canonicalId = ScriptLibrary.resolveCanonicalResourceId(alias, ns);
        if (isProtectedCoreLibrary(canonicalId)) {
            return;
        }
        ScriptLibrary nativeLib = this.nativeLibraries.computeIfAbsent(canonicalId, id -> new ScriptLibrary(id, alias));
        nativeLib.registerCallable(new NativeLibraryFunction(functionName.trim(), positionalParamNames, callback));
        rebuildLibraryIndex();
    }

    public synchronized void clearNativeLibraries() {
        this.nativeLibraries.clear();
        rebuildLibraryIndex();
    }

    /**
     * Replaces all non-core libraries in memory (primarily used by test fixtures to save/restore snapshots).
     */
    public synchronized void replaceAll(@Nullable Map<ResourceLocation, ScriptLibrary> replacement) {
        this.nativeLibraries.clear();
        if (replacement != null) {
            for (Map.Entry<ResourceLocation, ScriptLibrary> entry : replacement.entrySet()) {
                ScriptLibrary lib = entry.getValue();
                if (lib == null || isProtectedCoreLibrary(entry.getKey()) || isProtectedCoreLibrary(lib.getCallAlias())) {
                    continue;
                }
                this.nativeLibraries.put(entry.getKey(), copyLibrary(lib));
            }
        }
        rebuildLibraryIndex();
    }

    private void rebuildLibraryIndex() {
        Map<ResourceLocation, ScriptLibrary> merged = new HashMap<>();
        for (ScriptLibrary nativeLib : this.nativeLibraries.values()) {
            if (isProtectedCoreLibrary(nativeLib.getId()) || isProtectedCoreLibrary(nativeLib.getCallAlias())) {
                continue;
            }
            merged.put(nativeLib.getId(), copyLibrary(nativeLib));
        }

        for (ScriptLibrary coreLib : this.coreLibraries.values()) {
            merged.put(coreLib.getId(), copyLibrary(coreLib));
        }

        Map<String, ScriptLibrary> nextAliases = new HashMap<>();
        for (ScriptLibrary library : merged.values()) {
            indexAliases(nextAliases, library);
        }
        HnsScriptReloadListener.replaceMapContents(this.libraries, merged);
        HnsScriptReloadListener.replaceMapContents(this.aliasIndex, nextAliases);
    }

    private static ScriptLibrary copyLibrary(ScriptLibrary source) {
        ScriptLibrary copy = new ScriptLibrary(source.getId(), source.getCallAlias());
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
}
