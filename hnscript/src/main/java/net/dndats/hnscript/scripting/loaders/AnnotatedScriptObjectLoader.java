package net.dndats.hnscript.scripting.loaders;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.scripting.execution.PublicScriptRegistry;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generic datapack reload listener and in-memory store for any {@link ScriptableObject} subclass
 * annotated with {@link net.dndats.hnscript.api.annotations.HnsObject}.
 *
 * @param <T> Concrete {@link ScriptableObject} type managed by this loader.
 */
public class AnnotatedScriptObjectLoader<T extends ScriptableObject> extends HnsScriptReloadListener {

    private final HnsObjectSchema<T> schema;
    private final Map<ResourceLocation, T> objects = new ConcurrentHashMap<>();

    public AnnotatedScriptObjectLoader(HnsObjectSchema<T> schema) {
        super(
                schema.getDirectory(),
                schema.getCanonicalRootType(),
                schema.getAlternateDirectories().toArray(new String[0])
        );
        this.schema = schema;
    }

    public AnnotatedScriptObjectLoader(Class<T> objectClass) {
        this(HnsObjectSchema.of(objectClass));
    }

    public HnsObjectSchema<T> getSchema() {
        return this.schema;
    }

    public Class<T> getObjectClass() {
        return this.schema.getObjectClass();
    }

    @Override
    protected void apply(
            @NotNull Map<ResourceLocation, JsonElement> object,
            @NotNull ResourceManager resourceManager,
            @NotNull ProfilerFiller profiler
    ) {
        Map<ResourceLocation, T> loaded = new HashMap<>();
        String errorCategory = this.schema.getCanonicalRootType().toUpperCase(Locale.ROOT) + "_LOAD_ERROR";

        HnsSoundHelper.withResourceManager(resourceManager, () -> {
            for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
                ResourceLocation fileId = entry.getKey();
                JsonElement element = entry.getValue();
                if (element == null || !element.isJsonObject()) {
                    continue;
                }
                try {
                    ParsedHnsScript parsed = getParsedScript(fileId);
                    T instance = parsed != null
                            ? this.schema.fromParsedScript(parsed, fileId)
                            : this.schema.fromJson(element.getAsJsonObject(), fileId);

                    if (instance != null) {
                        ResourceLocation canonicalId = instance.getId() != null ? instance.getId() : fileId;
                        if (instance.getId() == null) {
                            instance.setId(canonicalId);
                        }
                        loaded.put(canonicalId, instance);
                    }
                } catch (Exception e) {
                    FancyLogger.recordDatapackError(
                            errorCategory,
                            fileId.toString(),
                            e.getMessage(),
                            "Verify " + this.schema.getCanonicalRootType() + " script syntax and required properties."
                    );
                    HnScriptMod.LOGGER.error(
                            "Failed to load {} script {}:",
                            this.schema.getCanonicalRootType(),
                            fileId,
                            e
                    );
                }
            }
        });

        replaceAll(loaded);
        HnScriptMod.LOGGER.info(
                "Loaded {} '{}' script objects from datapacks",
                this.objects.size(),
                this.schema.getCanonicalRootType()
        );
    }

    /**
     * Recompiles and applies client-side synchronized script sources for this domain.
     */
    public void applySyncData(@Nullable ScriptSyncHelper.CategorySyncData data) {
        Map<ResourceLocation, T> loaded = new HashMap<>();
        if (data != null) {
            ScriptSyncHelper.forEachEntry(data, (id, parsed) -> {
                T instance = this.schema.fromParsedScript(parsed, id);
                if (instance != null) {
                    ResourceLocation key = instance.getId() != null ? instance.getId() : id;
                    if (instance.getId() == null) {
                        instance.setId(key);
                    }
                    loaded.put(key, instance);
                }
            }, (id, json) -> {
                T instance = this.schema.fromJson(json, id);
                if (instance != null) {
                    ResourceLocation key = instance.getId() != null ? instance.getId() : id;
                    if (instance.getId() == null) {
                        instance.setId(key);
                    }
                    loaded.put(key, instance);
                }
            });
        }
        replaceAll(loaded);
    }

    /**
     * Parses, registers, and stages a raw {@code .hns} script source into this loader
     * (useful for dynamic registration and test harnesses).
     */
    @Nullable
    public T registerFromHnsSource(String rawHnsSource, ResourceLocation fileId) {
        if (rawHnsSource == null || fileId == null) {
            return null;
        }
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(rawHnsSource, fileId.toString());
        if (parsed == null || !parsed.isType(this.schema.getCanonicalRootType())) {
            return null;
        }
        T instance = this.schema.fromParsedScript(parsed, fileId);
        if (instance != null) {
            ResourceLocation canonicalId = instance.getId() != null ? instance.getId() : fileId;
            if (instance.getId() == null) {
                instance.setId(canonicalId);
            }
            this.parsedScripts.put(canonicalId, parsed);
            this.rawHnsSources.put(canonicalId, rawHnsSource);
            this.objects.put(canonicalId, instance);
            PublicScriptRegistry.replaceCategory("annotated_" + this.schema.getCanonicalRootType(), this.objects.values());
        }
        return instance;
    }

    /**
     * Parses, registers, and stages a raw {@code .json} script source into this loader.
     */
    @Nullable
    public T registerFromJsonSource(String rawJsonSource, ResourceLocation fileId) {
        if (rawJsonSource == null || fileId == null) {
            return null;
        }
        JsonObject json = HnsExtensionInterpreter.interpret(rawJsonSource, fileId.toString());
        if (json == null) {
            return null;
        }
        T instance = this.schema.fromJson(json, fileId);
        if (instance != null) {
            ResourceLocation canonicalId = instance.getId() != null ? instance.getId() : fileId;
            if (instance.getId() == null) {
                instance.setId(canonicalId);
            }
            this.rawJsonSources.put(canonicalId, rawJsonSource);
            this.objects.put(canonicalId, instance);
            PublicScriptRegistry.replaceCategory("annotated_" + this.schema.getCanonicalRootType(), this.objects.values());
        }
        return instance;
    }

    /**
     * Atomically replaces all loaded script objects in this loader.
     */
    public void replaceAll(@Nullable Map<ResourceLocation, T> incoming) {
        replaceMapContents(this.objects, incoming != null ? incoming : Map.of());
        PublicScriptRegistry.replaceCategory("annotated_" + this.schema.getCanonicalRootType(), this.objects.values());
    }

    /**
     * Registers or updates a single script object instance by its canonical {@link ScriptableObject#getId()}.
     */
    public void register(@Nullable T instance) {
        if (instance != null && instance.getId() != null) {
            this.objects.put(instance.getId(), instance);
            PublicScriptRegistry.replaceCategory("annotated_" + this.schema.getCanonicalRootType(), this.objects.values());
        }
    }

    /**
     * Clears all loaded objects and cached raw sources from this loader.
     */
    public void clear() {
        this.objects.clear();
        this.parsedScripts.clear();
        this.rawHnsSources.clear();
        this.rawJsonSources.clear();
        PublicScriptRegistry.replaceCategory("annotated_" + this.schema.getCanonicalRootType(), Collections.emptyList());
    }

    /**
     * Retrieves a loaded script object by its canonical {@link ResourceLocation} ID.
     */
    @Nullable
    public T get(@Nullable ResourceLocation id) {
        return id != null ? this.objects.get(id) : null;
    }

    /**
     * Returns an unmodifiable view of all loaded script objects keyed by canonical ID.
     */
    public Map<ResourceLocation, T> getAll() {
        return Collections.unmodifiableMap(this.objects);
    }

    /**
     * Returns an unmodifiable collection of all loaded script objects.
     */
    public Collection<T> values() {
        return Collections.unmodifiableCollection(this.objects.values());
    }
}
