package net.dndats.hnscript.scripting.reflection;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.components.ScriptComponentRegistry;
import net.dndats.hnscript.scripting.components.SetupValidator;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsPropertyBinder.ComponentFieldBinding;
import net.dndats.hnscript.scripting.reflection.HnsPropertyBinder.PropertyBinding;
import net.dndats.hnscript.scripting.registry.ScriptDomainDescriptor;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.FancyPathParser;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class HnsObjectSchema<T extends ScriptableObject> {

    private static final ConcurrentHashMap<Class<? extends ScriptableObject>, HnsObjectSchema<?>> CACHE = new ConcurrentHashMap<>();

    private final Class<T> objectClass;
    private final HnsObject annotation;
    private final String canonicalRootType;
    private final String directory;
    private final ScriptEventCapability capability;
    private final int syncOrder;
    private final String requiredMod;
    private final boolean requireSetupBlock;
    private final boolean requireSetupId;
    private final Constructor<T> constructor;
    private final List<PropertyBinding> propertyBindings;
    private final List<ComponentFieldBinding> componentBindings;
    private final List<Method> postLoadMethods;

    private HnsObjectSchema(Class<T> objectClass) {
        if (objectClass == null) {
            throw new IllegalArgumentException("ScriptableObject class cannot be null.");
        }
        if (!ScriptableObject.class.isAssignableFrom(objectClass)) {
            throw new IllegalArgumentException(
                    "Class '" + objectClass.getName() + "' must extend ScriptableObject to use @HnsObject."
            );
        }
        HnsObject meta = objectClass.getAnnotation(HnsObject.class);
        if (meta == null) {
            throw new IllegalArgumentException(
                    "Class '" + objectClass.getName() + "' is missing required @HnsObject annotation."
            );
        }
        String rawType = meta.value().trim();
        if (rawType.isEmpty()) {
            throw new IllegalArgumentException(
                    "@HnsObject on '" + objectClass.getName() + "' cannot have a blank value()."
            );
        }

        this.objectClass = objectClass;
        this.annotation = meta;
        this.canonicalRootType = rawType;

        String explicitDir = meta.directory().trim();
        this.directory = explicitDir.isEmpty()
                ? HnsPropertyBinder.defaultDirectoryForRootType(rawType)
                : explicitDir;
        this.capability = meta.capability();
        this.syncOrder = meta.syncOrder();
        this.requiredMod = meta.requiredMod().trim();
        this.requireSetupBlock = meta.requireSetupBlock();
        this.requireSetupId = meta.requireSetupId();

        try {
            this.constructor = objectClass.getDeclaredConstructor();
            this.constructor.setAccessible(true);
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException(
                    "@HnsObject class '" + objectClass.getName() + "' must declare an accessible no-arg constructor.", e
            );
        }

        this.propertyBindings = HnsPropertyBinder.collectPropertyBindings(objectClass);
        this.componentBindings = HnsPropertyBinder.collectComponentFieldBindings(objectClass);
        this.postLoadMethods = HnsPropertyBinder.collectPostLoadMethods(objectClass);

        if (ScriptDomainRegistry.getByRootType(this.canonicalRootType) == null) {
            ScriptDomainRegistry.register(new ScriptDomainDescriptor(
                    this.canonicalRootType,
                    this.directory,
                    this.capability,
                    () -> null,
                    data -> {
                    },
                    this.syncOrder
            ));
        }
    }

    /**
     * Resolves or compiles the cached {@link HnsObjectSchema} for {@code objectClass}.
     */
    @SuppressWarnings("unchecked")
    public static <T extends ScriptableObject> HnsObjectSchema<T> of(Class<T> objectClass) {
        if (objectClass == null) {
            throw new IllegalArgumentException("Object class cannot be null.");
        }
        HnsBootstrapManager.ensureBootstrapped();
        return (HnsObjectSchema<T>) CACHE.computeIfAbsent(objectClass, cls -> new HnsObjectSchema<>(objectClass));
    }

    public Class<T> getObjectClass() {
        return this.objectClass;
    }

    public HnsObject getAnnotation() {
        return this.annotation;
    }

    public String getCanonicalRootType() {
        return this.canonicalRootType;
    }

    public String getDirectory() {
        return this.directory;
    }

    public ScriptEventCapability getCapability() {
        return this.capability;
    }

    public int getSyncOrder() {
        return this.syncOrder;
    }

    public String getRequiredMod() {
        return this.requiredMod;
    }

    public boolean isRequireSetupBlock() {
        return this.requireSetupBlock;
    }

    public boolean isRequireSetupId() {
        return this.requireSetupId;
    }

    public boolean isAllowDynamicKeys() {
        return this.annotation.allowDynamicKeys();
    }

    public List<PropertyBinding> getPropertyBindings() {
        return this.propertyBindings;
    }

    public List<ComponentFieldBinding> getComponentBindings() {
        return this.componentBindings;
    }

    public Map<String, Object> extractPropertyValues(ScriptableObject instance) {
        if (instance == null || this.propertyBindings.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Object> values = new LinkedHashMap<>();
        for (PropertyBinding binding : this.propertyBindings) {
            try {
                Object value = binding.field().get(instance);
                if (value != null) {
                    values.put(binding.primaryKey(), value);
                }
            } catch (IllegalAccessException ignored) {
            }
        }
        return values;
    }

    /**
     * Instantiates and populates a {@link ScriptableObject} of type {@code T} from a compiled {@link ParsedHnsScript}.
     */
    @Nullable
    public T fromParsedScript(@Nullable ParsedHnsScript parsed) {
        return fromParsedScript(parsed, null);
    }

    /**
     * Instantiates and populates a {@link ScriptableObject} of type {@code T} from a compiled {@link ParsedHnsScript}.
     */
    @Nullable
    public T fromParsedScript(@Nullable ParsedHnsScript parsed, @Nullable ResourceLocation fallbackId) {
        if (parsed == null) {
            return null;
        }
        return fromJson(parsed.rootObject(), parsed, fallbackId);
    }

    /**
     * Instantiates and populates a {@link ScriptableObject} of type {@code T} from a raw {@link JsonObject}.
     */
    public T fromJson(JsonObject rootJson) {
        return fromJson(rootJson, null, null);
    }

    /**
     * Instantiates and populates a {@link ScriptableObject} of type {@code T} from a raw {@link JsonObject}.
     */
    public T fromJson(JsonObject rootJson, @Nullable ResourceLocation fallbackId) {
        return fromJson(rootJson, null, fallbackId);
    }

    /**
     * Full Cold-Path deserialization pipeline:
     * <ol>
     *     <li>Validates {@code setup} block and resolves canonical object {@link ResourceLocation} ID.</li>
     *     <li>Binds all {@link HnsProperty}-annotated fields from {@code setup} / root JSON.</li>
     *     <li>Instantiates and binds all {@link HnsComponent}-annotated fields, registering {@link ScriptComponent}s.</li>
     *     <li>Populates loose global components, legacy JSON events, and compiled {@link ParsedHnsScript} AST blocks.</li>
     *     <li>Invokes any {@link HnsPostLoad} lifecycle hooks.</li>
     * </ol>
     */
    public T fromJson(
            JsonObject rootJson,
            @Nullable ParsedHnsScript parsed,
            @Nullable ResourceLocation fallbackId
    ) {
        if (rootJson == null) {
            throw new IllegalArgumentException("Root JSON object cannot be null for " + this.canonicalRootType + ".");
        }

        JsonObject setupObj = null;
        if (this.requireSetupBlock) {
            setupObj = SetupValidator.requireSetupBlock(rootJson, this.canonicalRootType);
        } else if (rootJson.has("setup") && !rootJson.get("setup").isJsonNull()) {
            if (!rootJson.get("setup").isJsonObject()) {
                throw new IllegalArgumentException("'setup' in " + this.canonicalRootType + " must be a block '{ ... }'.");
            }
            setupObj = rootJson.getAsJsonObject("setup");
        }

        String defaultNs = (fallbackId != null && !fallbackId.getNamespace().isBlank())
                ? fallbackId.getNamespace()
                : HnScriptMod.defaultNamespace();

        ResourceLocation resolvedId = resolveObjectId(setupObj, rootJson, fallbackId, defaultNs);

        T instance = instantiate();
        if (resolvedId != null) {
            instance.setId(resolvedId);
        }

        String effectiveNs = (resolvedId != null && !resolvedId.getNamespace().isBlank())
                ? resolvedId.getNamespace()
                : defaultNs;

        ResourceLocation scriptSource = FancyPathParser.parseSourceLocation(
                parsed != null ? parsed.sourceName() : null,
                resolvedId != null ? resolvedId : fallbackId
        );

        final JsonObject resolvedSetupObj = setupObj;
        if (!this.annotation.allowDynamicKeys()) {
            validateStrictKeys(instance, resolvedSetupObj, rootJson);
        }

        HnsSoundHelper.init();
        return FancyPathParser.withContext(scriptSource, FancyPathParser.currentResourceManager(), () -> {
            // 1. Bind @HnsProperty fields
            for (PropertyBinding binding : this.propertyBindings) {
                // Skip re-binding 'id' if it maps directly to ScriptableObject.id and was already resolved
                if ("id".equals(binding.primaryKey()) && binding.field().getDeclaringClass() == ScriptableObject.class) {
                    continue;
                }
                HnsPropertyBinder.bindProperty(
                        instance, binding, resolvedSetupObj, rootJson, this.canonicalRootType, effectiveNs
                );
            }

            // 2. Bind @HnsComponent fields and register ScriptComponents on the owner
            for (ComponentFieldBinding compBinding : this.componentBindings) {
                JsonElement found = HnsPropertyBinder.findElement(
                        compBinding.primaryKey(), compBinding.annotation().scope(), resolvedSetupObj, rootJson
                );
                Object componentInstance = null;
                if (found == null || found.isJsonNull()) {
                    if (compBinding.annotation().rootLevel() || compBinding.componentSchema().isRootLevel()) {
                        componentInstance = compBinding.componentSchema().extractFromOwnerJson(instance, rootJson);
                        if (componentInstance != null) {
                            HnsPropertyBinder.setFieldValue(
                                    instance, compBinding.field(), componentInstance, this.canonicalRootType
                            );
                        }
                    }
                    if (componentInstance == null) {
                        if (compBinding.annotation().required()) {
                            throw new IllegalArgumentException(
                                    "Missing required component block '" + compBinding.primaryKey()
                                            + "' in " + this.canonicalRootType + "."
                            );
                        }
                        try {
                            componentInstance = compBinding.field().get(instance);
                        } catch (IllegalAccessException ignored) {
                        }
                    }
                } else {
                    componentInstance = compBinding.componentSchema().instantiateFromElement(
                            found, instance, effectiveNs
                    );
                    HnsPropertyBinder.setFieldValue(
                            instance, compBinding.field(), componentInstance, this.canonicalRootType
                    );
                }

                if (componentInstance instanceof ScriptComponent scriptComponent) {
                    instance.addComponent(scriptComponent);
                }
            }

            // 3. Populate loose components, event blocks, and script-relative playSound parameters
            instance.populateLooseComponents(rootJson);
            instance.parseEventsFromJson(rootJson);
            if (parsed != null) {
                FancyPathParser.resolveEventBlockPaths(parsed, scriptSource, FancyPathParser.currentResourceManager());
                instance.populateFromParsedScript(parsed);
            }

            // 4. Invoke @HnsPostLoad callbacks
            if (!this.postLoadMethods.isEmpty()) {
                HnsPropertyBinder.invokePostLoadMethods(
                        instance, this.postLoadMethods, rootJson, parsed, this.canonicalRootType
                );
            }

            return instance;
        });
    }

    private void validateStrictKeys(T instance, @Nullable JsonObject setupObj, JsonObject rootJson) {
        Set<String> allowedSetupKeys = new LinkedHashSet<>();
        Set<String> allowedRootKeys = new LinkedHashSet<>();

        allowedSetupKeys.add("id");
        allowedRootKeys.add("setup");
        if (this.capability.supportsEvents()) {
            allowedRootKeys.add("events");
        }

        for (PropertyBinding binding : this.propertyBindings) {
            if (binding.annotation().scope() == PropertyScope.SETUP_ONLY) {
                allowedSetupKeys.add(binding.primaryKey());
            } else {
                allowedRootKeys.add(binding.primaryKey());
            }
        }
        for (ComponentFieldBinding compBinding : this.componentBindings) {
            compBinding.componentSchema().collectAllowedFieldComponentKeys(
                    PropertyScope.SETUP_ONLY, compBinding.annotation(), allowedSetupKeys
            );
            compBinding.componentSchema().collectAllowedFieldComponentKeys(
                    PropertyScope.ROOT_ONLY, compBinding.annotation(), allowedRootKeys
            );
        }

        ScriptComponentRegistry.collectAllowedOwnerKeys(instance, PropertyScope.SETUP_ONLY, allowedSetupKeys);
        ScriptComponentRegistry.collectAllowedOwnerKeys(instance, PropertyScope.ROOT_ONLY, allowedRootKeys);

        if (setupObj != null) {
            for (String key : setupObj.keySet()) {
                if (!allowedSetupKeys.contains(key)) {
                    if (allowedRootKeys.contains(key)) {
                        throw new IllegalArgumentException(
                                "Property or block '" + key + "' in " + this.canonicalRootType
                                        + " must be declared at the object root, not inside 'setup { ... }'."
                        );
                    }
                    throw new IllegalArgumentException(
                            "Unknown property or block '" + key + "' inside 'setup' of " + this.canonicalRootType + "."
                    );
                }
            }
        }

        for (String key : rootJson.keySet()) {
            if (!allowedRootKeys.contains(key)) {
                if (allowedSetupKeys.contains(key)) {
                    throw new IllegalArgumentException(
                            "Property or block '" + key + "' in " + this.canonicalRootType
                                    + " must be declared inside 'setup { ... }', not at object root."
                    );
                }
                throw new IllegalArgumentException(
                        "Unknown property or block '" + key + "' at root of " + this.canonicalRootType + "."
                );
            }
        }
    }

    @Nullable
    private ResourceLocation resolveObjectId(
            @Nullable JsonObject setupObj,
            JsonObject rootJson,
            @Nullable ResourceLocation fallbackId,
            String defaultNs
    ) {
        if (this.requireSetupId) {
            JsonObject targetSetup = setupObj != null
                    ? setupObj
                    : SetupValidator.requireSetupBlock(rootJson, this.canonicalRootType);
            String rawId = SetupValidator.requireNonBlankString(targetSetup, "id", this.canonicalRootType);
            ResourceLocation parsedId = ScriptIdHelper.resolveScriptId(rawId, defaultNs);
            if (parsedId == null) {
                throw new IllegalArgumentException(
                        "Invalid setup 'id' value '" + rawId + "' in " + this.canonicalRootType + "."
                );
            }
            return parsedId;
        }

        String rawId = (setupObj != null && setupObj.has("id") && !setupObj.get("id").isJsonNull())
                ? setupObj.get("id").getAsString()
                : null;

        if (rawId != null && !rawId.isBlank()) {
            ResourceLocation parsedId = ScriptIdHelper.resolveScriptId(rawId.trim(), defaultNs);
            if (parsedId != null) {
                return parsedId;
            }
        }
        return fallbackId;
    }

    private T instantiate() {
        try {
            return this.constructor.newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            Throwable cause = e instanceof InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : e;
            throw new IllegalStateException(
                    "Failed to instantiate @HnsObject class '" + this.objectClass.getName() + "': " + cause.getMessage(),
                    cause
            );
        }
    }
}
