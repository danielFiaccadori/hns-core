package net.dndats.hnscript.scripting.reflection;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.ast.HnsLibraryCallable;
import net.dndats.hnscript.scripting.ast.NativeLibraryFunction;
import net.dndats.hnscript.scripting.ast.ScriptBuiltins;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.components.ScriptComponentRegistry;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventParameterSpec;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.ScriptEventRegistry;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry.ActionMetadata;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry.ActionParamSpec;
import net.dndats.hnscript.scripting.loaders.AnnotatedScriptObjectLoader;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.reflection.HnsPropertyBinder.ComponentFieldBinding;
import net.dndats.hnscript.scripting.reflection.HnsPropertyBinder.PropertyBinding;
import net.dndats.hnscript.scripting.registry.HnsObjectRegistry;
import net.dndats.hnscript.scripting.registry.ScriptDomainDescriptor;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.helper.HnsTypeCoercionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Exports all registered HnScript domains, components, properties, enums, event triggers,
 * procedural actions, Java libraries, and built-ins into a JSON schema consumed by IDE tooling
 * (such as the HnScript VS Code extension).
 */
public final class HnsSchemaExporter {

    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final List<String> LANGUAGE_KEYWORDS = List.of(
            "setup", "events", "var", "static", "local", "persistent", "param",
            "public", "private", "if", "else", "switch", "default", "return",
            "afterTicks", "repeatWhile", "onEveryInteraction", "stopWhen",
            "at", "for", "optional", "true", "false", "null"
    );

    private static final List<String> AUDIENCES = List.of("self", "all");
    private static final List<String> SPATIAL_SELECTORS = List.of(
            "entitiesInRadius", "hostilesInRadius", "alliesInRadius"
    );

    private HnsSchemaExporter() {
    }

    /**
     * CLI entrypoint invoked by Gradle (`exportHnsSchema`) to emit {@code hnscript-schema.json}.
     */
    public static void main(String[] args) throws IOException {
        Path outputPath = args.length > 0 && args[0] != null && !args[0].isBlank()
                ? Path.of(args[0])
                : Path.of("build", "hnscript-schema.json");
        exportToFile(outputPath);
        System.out.println("Exported HnScript schema to: " + outputPath.toAbsolutePath());
    }

    /**
     * Writes the compiled schema JSON to {@code outputPath}, creating parent directories if needed.
     */
    public static void exportToFile(Path outputPath) throws IOException {
        JsonObject schema = buildSchemaJson();
        Path parent = outputPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(outputPath, PRETTY_GSON.toJson(schema), StandardCharsets.UTF_8);
    }

    /**
     * Attempts to write {@code .hnscript/hnscript-schema.json} inside the active NeoForge game directory
     * so IDEs pick up schemas from all installed HnScript-based mods automatically at runtime.
     */
    public static boolean exportRuntimeSchemaSafely() {
        try {
            Path gameDir = FMLPaths.GAMEDIR.get();
            if (gameDir == null) {
                return false;
            }
            exportToFile(gameDir.resolve(".hnscript").resolve("hnscript-schema.json"));
            return true;
        } catch (Throwable ignored) {
            HnScriptMod.LOGGER.debug("Skipping runtime HnScript schema export in non-FML environment.");
            return false;
        }
    }

    /**
     * Builds the complete IDE schema JSON from live bootstrapped HnScript registries.
     */
    public static JsonObject buildSchemaJson() {
        HnsBootstrapManager.ensureBootstrapped();

        JsonObject root = new JsonObject();
        root.addProperty("version", "1.0");
        root.add("keywords", toStringArray(LANGUAGE_KEYWORDS));
        root.add("audiences", toStringArray(AUDIENCES));
        root.add("spatialSelectors", toStringArray(SPATIAL_SELECTORS));
        root.add("objects", buildObjectsJson());
        root.add("events", buildEventsJson());
        root.add("actions", buildActionsJson());
        root.add("libraries", buildLibrariesJson());
        root.add("builtins", buildBuiltinsJson());
        return root;
    }

    private static JsonObject buildObjectsJson() {
        Map<String, JsonObject> sorted = new TreeMap<>();

        // 1. Core event_emitter registered in ScriptDomainRegistry (unless also registered via HnsObjectRegistry)
        ScriptDomainDescriptor emitterDesc = ScriptDomainRegistry.getByRootType("event_emitter");
        if (emitterDesc != null && HnsObjectRegistry.getLoaderByRootType("event_emitter") == null) {
            sorted.put("event_emitter", serializeObjectSchema(HnsObjectSchema.of(EventEmitterDefinition.class)));
        }

        // 2. All @HnsObject classes registered in HnsObjectRegistry
        for (AnnotatedScriptObjectLoader<? extends ScriptableObject> loader : HnsObjectRegistry.getAllLoaders()) {
            HnsObjectSchema<? extends ScriptableObject> schema = loader.getSchema();
            sorted.put(schema.getCanonicalRootType(), serializeObjectSchema(schema));
        }

        JsonObject out = new JsonObject();
        sorted.forEach(out::add);
        return out;
    }

    private static <T extends ScriptableObject> JsonObject serializeObjectSchema(HnsObjectSchema<T> schema) {
        JsonObject obj = new JsonObject();
        obj.addProperty("rootType", schema.getCanonicalRootType());
        obj.addProperty("directory", schema.getDirectory());
        obj.addProperty("capability", schema.getCapability().name());
        obj.addProperty("supportsEvents", schema.getCapability().supportsEvents());
        obj.addProperty("requireSetupBlock", schema.isRequireSetupBlock());
        obj.addProperty("requireSetupId", schema.isRequireSetupId());
        obj.addProperty("allowDynamicKeys", schema.isAllowDynamicKeys());

        Map<String, JsonObject> setupProps = new TreeMap<>();
        Map<String, JsonObject> rootProps = new TreeMap<>();
        Map<String, JsonObject> setupComponents = new TreeMap<>();
        Map<String, JsonObject> rootComponents = new TreeMap<>();

        // Built-in setup.id descriptor (every ScriptableObject accepts setup.id)
        JsonObject idProp = new JsonObject();
        idProp.addProperty("name", "id");
        idProp.addProperty("type", "resourceLocation");
        idProp.addProperty("required", schema.isRequireSetupId());
        idProp.addProperty("scriptRef", false);
        idProp.addProperty("description", "Canonical ResourceLocation ID (defaults to file path if omitted when optional).");
        setupProps.put("id", idProp);

        // Direct @HnsProperty fields
        for (PropertyBinding binding : schema.getPropertyBindings()) {
            if ("id".equals(binding.primaryKey()) && binding.field().getDeclaringClass() == ScriptableObject.class) {
                continue;
            }
            JsonObject propJson = serializePropertyBinding(binding, new HashSet<>());
            if (binding.annotation().scope() == PropertyScope.SETUP_ONLY) {
                setupProps.put(binding.primaryKey(), propJson);
            } else {
                rootProps.put(binding.primaryKey(), propJson);
            }
        }

        // Direct @HnsComponent fields
        for (ComponentFieldBinding compBinding : schema.getComponentBindings()) {
            JsonObject compJson = serializeComponentSchema(
                    compBinding.primaryKey(),
                    compBinding.componentSchema(),
                    compBinding.annotation().required(),
                    compBinding.annotation().scope(),
                    compBinding.annotation().rootLevel(),
                    new HashSet<>()
            );
            if (compBinding.annotation().scope() == PropertyScope.SETUP_ONLY) {
                setupComponents.put(compBinding.primaryKey(), compJson);
            } else {
                rootComponents.put(compBinding.primaryKey(), compJson);
            }
        }

        // Global loose ScriptComponents eligible for this object class
        T probeInstance = createProbeInstance(schema);
        for (HnsComponentSchema<? extends ScriptComponent> compSchema : ScriptComponentRegistry.getRegisteredSchemas()) {
            boolean accepts = probeInstance != null
                    ? compSchema.acceptsOwner(probeInstance)
                    : acceptsByType(compSchema, schema.getObjectClass());
            if (!accepts) {
                continue;
            }
            PropertyScope scope = compSchema.getScope();
            String compKey = compSchema.getPrimaryKey();
            JsonObject compJson = serializeComponentSchema(
                    compKey,
                    compSchema,
                    compSchema.isRequired(),
                    scope,
                    compSchema.isRootLevel(),
                    new HashSet<>()
            );
            if (scope == PropertyScope.SETUP_ONLY) {
                setupComponents.putIfAbsent(compKey, compJson);
            } else {
                rootComponents.putIfAbsent(compKey, compJson);
            }
            if (compSchema.isRootLevel()) {
                for (PropertyBinding prop : compSchema.getPropertyBindings()) {
                    JsonObject flatProp = serializePropertyBinding(prop, new HashSet<>());
                    if (prop.annotation().scope() == PropertyScope.SETUP_ONLY) {
                        setupProps.putIfAbsent(prop.primaryKey(), flatProp);
                    } else {
                        rootProps.putIfAbsent(prop.primaryKey(), flatProp);
                    }
                }
            }
        }

        obj.add("setupProperties", mapToJson(setupProps));
        obj.add("rootProperties", mapToJson(rootProps));
        obj.add("setupComponents", mapToJson(setupComponents));
        obj.add("rootComponents", mapToJson(rootComponents));
        return obj;
    }

    @Nullable
    private static <T extends ScriptableObject> T createProbeInstance(HnsObjectSchema<T> schema) {
        try {
            var ctor = schema.getObjectClass().getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean acceptsByType(HnsComponentSchema<?> compSchema, Class<? extends ScriptableObject> ownerClass) {
        Set<Class<? extends ScriptableObject>> targets = compSchema.getTargetTypes();
        if (targets.isEmpty()) {
            return true;
        }
        for (Class<? extends ScriptableObject> target : targets) {
            if (target.isAssignableFrom(ownerClass)) {
                return true;
            }
        }
        return false;
    }

    private static JsonObject serializeComponentSchema(
            String key,
            HnsComponentSchema<?> compSchema,
            boolean required,
            PropertyScope scope,
            boolean rootLevel,
            Set<Class<?>> visiting
    ) {
        JsonObject obj = new JsonObject();
        obj.addProperty("name", key);
        obj.addProperty("required", required);
        obj.addProperty("scope", scope.name());
        obj.addProperty("rootLevel", rootLevel);
        obj.addProperty("allowDynamicKeys", compSchema.isAllowDynamicKeys());

        String[] presenceKeys = compSchema.getPresenceKeys();
        if (presenceKeys.length > 0) {
            obj.add("presenceKeys", toStringArray(List.of(presenceKeys)));
        }

        if (visiting.add(compSchema.getComponentClass())) {
            try {
                Map<String, JsonObject> props = new TreeMap<>();
                for (PropertyBinding binding : compSchema.getPropertyBindings()) {
                    props.put(binding.primaryKey(), serializePropertyBinding(binding, visiting));
                }
                for (ComponentFieldBinding nested : compSchema.getNestedComponentBindings()) {
                    props.put(nested.primaryKey(), serializeComponentAsProperty(nested, visiting));
                }
                if (props.isEmpty()) {
                    Class<?> delegateClass = findDelegateDataClass(compSchema.getComponentClass());
                    if (delegateClass != null) {
                        JsonObject delegated = collectNestedClassProperties(delegateClass, visiting);
                        for (String k : delegated.keySet()) {
                            props.put(k, delegated.getAsJsonObject(k));
                        }
                    }
                }
                obj.add("properties", mapToJson(props));
            } finally {
                visiting.remove(compSchema.getComponentClass());
            }
        } else {
            obj.add("properties", new JsonObject());
        }
        return obj;
    }

    @Nullable
    private static Class<?> findDelegateDataClass(Class<?> cls) {
        for (Class<?> cur = cls; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            for (Field f : cur.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && hasAnnotatedProperties(f.getType())) {
                    return f.getType();
                }
            }
        }
        return null;
    }

    private static JsonObject serializeComponentAsProperty(ComponentFieldBinding nested, Set<Class<?>> visiting) {
        JsonObject obj = new JsonObject();
        obj.addProperty("name", nested.primaryKey());
        obj.addProperty("type", "object");
        obj.addProperty("required", nested.annotation().required());
        obj.addProperty("scriptRef", false);
        HnsComponentSchema<?> sub = nested.componentSchema();
        obj.addProperty("allowDynamicKeys", sub.isAllowDynamicKeys());
        obj.add("children", collectNestedClassProperties(sub.getComponentClass(), visiting));
        return obj;
    }

    private static JsonObject serializePropertyBinding(PropertyBinding binding, Set<Class<?>> visiting) {
        JsonObject prop = new JsonObject();
        prop.addProperty("name", binding.primaryKey());
        prop.addProperty("required", binding.annotation().required());
        prop.addProperty("scriptRef", binding.annotation().scriptRef());
        prop.addProperty("assetRef", binding.annotation().assetRef());

        Class<?> rawType = binding.rawType();
        Type genericType = binding.genericType();
        describeType(prop, rawType, genericType, visiting);

        String[] allowed = binding.annotation().allowedValues();
        if (allowed != null && allowed.length > 0 && !rawType.isEnum()) {
            prop.add("suggestedValues", toStringArray(List.of(allowed)));
        }

        String defaultStr = describePropertyDefault(rawType, binding);
        if (defaultStr != null) {
            prop.addProperty("defaultValue", defaultStr);
        }
        return prop;
    }

    private static void describeType(
            JsonObject target,
            Class<?> rawType,
            @Nullable Type genericType,
            Set<Class<?>> visiting
    ) {
        if (rawType == String.class) {
            target.addProperty("type", "string");
            return;
        }
        if (rawType == boolean.class || rawType == Boolean.class) {
            target.addProperty("type", "boolean");
            return;
        }
        if (rawType == int.class || rawType == Integer.class || rawType == long.class || rawType == Long.class) {
            target.addProperty("type", "integer");
            return;
        }
        if (rawType == float.class || rawType == Float.class || rawType == double.class || rawType == Double.class) {
            target.addProperty("type", "number");
            return;
        }
        if (rawType == ResourceLocation.class) {
            target.addProperty("type", "resourceLocation");
            return;
        }
        if (rawType == Vec3.class) {
            target.addProperty("type", "vec3");
            return;
        }
        if (rawType.isEnum()) {
            target.addProperty("type", "enum");
            JsonArray values = new JsonArray();
            for (Object constant : rawType.getEnumConstants()) {
                values.add(String.valueOf(constant));
            }
            target.add("enumValues", values);
            return;
        }
        if (rawType.isArray()) {
            target.addProperty("type", "array");
            return;
        }
        if (Collection.class.isAssignableFrom(rawType)) {
            target.addProperty("type", "array");
            Class<?> elemCls = extractTypeArgClass(genericType, 0);
            if (elemCls != null) {
                JsonObject elemMeta = new JsonObject();
                describeType(elemMeta, elemCls, null, visiting);
                target.add("element", elemMeta);
            }
            return;
        }
        if (Map.class.isAssignableFrom(rawType)) {
            target.addProperty("type", "object");
            target.addProperty("allowDynamicKeys", true);
            Class<?> valCls = extractTypeArgClass(genericType, 1);
            if (valCls != null && hasAnnotatedProperties(valCls)) {
                target.add("valueChildren", collectNestedClassProperties(valCls, visiting));
                try {
                    if (HnsComponentSchema.of(valCls).supportsRawElementPostLoad()) {
                        target.addProperty("mapValueAcceptsPrimitive", true);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
            return;
        }
        if (JsonElement.class.isAssignableFrom(rawType)) {
            target.addProperty("type", "json");
            return;
        }

        // Structured nested POJO / component class
        target.addProperty("type", "object");
        if (rawType.isAnnotationPresent(net.dndats.hnscript.api.annotations.HnsComponent.class)) {
            var compAnn = rawType.getAnnotation(net.dndats.hnscript.api.annotations.HnsComponent.class);
            target.addProperty("allowDynamicKeys", compAnn.allowDynamicKeys());
        }
        if (hasAnnotatedProperties(rawType)) {
            target.add("children", collectNestedClassProperties(rawType, visiting));
        } else {
            target.addProperty("allowDynamicKeys", true);
            Class<?> dynamicMapValueClass = findDynamicMapValueClass(rawType);
            if (dynamicMapValueClass != null && hasAnnotatedProperties(dynamicMapValueClass)) {
                target.add("valueChildren", collectNestedClassProperties(dynamicMapValueClass, visiting));
            }
        }
    }

    @Nullable
    private static Class<?> findDynamicMapValueClass(Class<?> cls) {
        for (Class<?> cur = cls; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            for (Field f : cur.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && Map.class.isAssignableFrom(f.getType())) {
                    Class<?> valCls = extractTypeArgClass(f.getGenericType(), 1);
                    if (valCls != null) {
                        return valCls;
                    }
                }
            }
        }
        return null;
    }

    private static JsonObject collectNestedClassProperties(Class<?> cls, Set<Class<?>> visiting) {
        if (!visiting.add(cls)) {
            return new JsonObject();
        }
        try {
            Map<String, JsonObject> props = new TreeMap<>();
            for (PropertyBinding binding : HnsPropertyBinder.collectPropertyBindings(cls)) {
                props.put(binding.primaryKey(), serializePropertyBinding(binding, visiting));
            }
            for (ComponentFieldBinding nested : HnsPropertyBinder.collectComponentFieldBindings(cls)) {
                props.put(nested.primaryKey(), serializeComponentAsProperty(nested, visiting));
            }
            return mapToJson(props);
        } finally {
            visiting.remove(cls);
        }
    }

    private static boolean hasAnnotatedProperties(Class<?> cls) {
        for (Class<?> cur = cls; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            for (Field f : cur.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers())
                        && (f.isAnnotationPresent(net.dndats.hnscript.api.annotations.HnsProperty.class)
                        || f.isAnnotationPresent(net.dndats.hnscript.api.annotations.HnsComponent.class))) {
                    return true;
                }
            }
        }
        return false;
    }

    @Nullable
    private static Class<?> extractTypeArgClass(@Nullable Type genericType, int index) {
        if (!(genericType instanceof ParameterizedType pt)) {
            return null;
        }
        Type[] args = pt.getActualTypeArguments();
        if (index < 0 || index >= args.length) {
            return null;
        }
        Type arg = args[index];
        if (arg instanceof Class<?> cls) {
            return cls;
        }
        if (arg instanceof ParameterizedType nestedPt && nestedPt.getRawType() instanceof Class<?> raw) {
            return raw;
        }
        return null;
    }

    @Nullable
    private static String describePropertyDefault(Class<?> rawType, PropertyBinding binding) {
        var meta = binding.annotation();
        if ((rawType == double.class || rawType == Double.class || rawType == float.class || rawType == Float.class)
                && !Double.isNaN(meta.defaultDouble())) {
            return String.valueOf(meta.defaultDouble());
        }
        if ((rawType == int.class || rawType == Integer.class || rawType == long.class || rawType == Long.class)
                && meta.defaultInt() != Integer.MIN_VALUE) {
            return String.valueOf(meta.defaultInt());
        }
        if (!HnsTypeCoercionHelper.UNSET_STRING_SENTINEL.equals(meta.defaultString())) {
            return meta.defaultString();
        }
        return null;
    }

    private static JsonObject buildEventsJson() {
        Map<String, JsonObject> sorted = new TreeMap<>();
        for (EventDomain domain : ScriptEventRegistry.getAllDomains()) {
            // Canonical JPA-style triggers (on<Domain><Phase>)
            for (EventPhase phase : domain.getSupportedPhases()) {
                String canonicalTrigger = formatCanonicalTrigger(domain.getName(), phase);
                if (!hasMatchingAlias(domain, phase, canonicalTrigger)) {
                    sorted.putIfAbsent(canonicalTrigger, serializeEventPhase(domain, phase));
                }
            }
            // Explicit canonical event trigger names registered on the domain (e.g. onAttackHit, onChargeStart)
            for (Map.Entry<String, EventPhase> aliasEntry : domain.getDisplayAliases().entrySet()) {
                EventPhase phase = aliasEntry.getValue();
                sorted.put(aliasEntry.getKey(), serializeEventPhase(domain, phase));
            }
        }
        JsonObject out = new JsonObject();
        sorted.forEach(out::add);
        return out;
    }

    private static boolean hasMatchingAlias(EventDomain domain, EventPhase phase, String canonicalTrigger) {
        for (Map.Entry<String, EventPhase> entry : domain.getDisplayAliases().entrySet()) {
            if (entry.getValue() == phase && entry.getKey().equalsIgnoreCase(canonicalTrigger)) {
                return true;
            }
        }
        return false;
    }

    private static String formatCanonicalTrigger(String domainName, EventPhase phase) {
        String phaseSuffix = switch (phase) {
            case INSTANT -> "";
            case INPUT -> "Input";
            case PRE -> "Start";
            case DURING -> "During";
            case POST -> "End";
            case HIT -> "Hit";
            case CRIT -> "Crit";
            case BREAK -> "Break";
            case PULL -> "Pull";
            case RECOVER -> "Recover";
            case SUCCESS -> "Success";
            case FAIL -> "Fail";
        };
        return "on" + domainName + phaseSuffix;
    }

    private static JsonObject serializeEventPhase(EventDomain domain, EventPhase phase) {
        JsonObject obj = new JsonObject();
        obj.addProperty("domain", domain.getName());
        obj.addProperty("phase", phase.name());
        obj.addProperty("visualEvent", domain.isVisualEvent());
        obj.addProperty("executionSide", domain.getExecutionSide(phase).name());
        obj.addProperty("defaultSubject", domain.getDefaultSubject(phase));

        JsonObject params = new JsonObject();
        for (Map.Entry<String, EventParameterSpec> entry : domain.getParameters(phase).entrySet()) {
            EventParameterSpec spec = entry.getValue();
            JsonObject pJson = new JsonObject();
            pJson.addProperty("type", spec.type() != null ? spec.type().getSimpleName() : "Object");
            pJson.addProperty("entityTarget", spec.entityTarget());
            pJson.addProperty("description", spec.description() != null ? spec.description() : "");
            params.add(entry.getKey(), pJson);
        }
        obj.add("parameters", params);
        return obj;
    }

    private static JsonObject buildActionsJson() {
        Map<String, JsonObject> sorted = new TreeMap<>();
        for (Map.Entry<String, ActionMetadata> entry : ScriptActionRegistry.getAllActionMetadata().entrySet()) {
            ActionMetadata meta = entry.getValue();
            JsonObject act = new JsonObject();
            act.addProperty("name", meta.name());
            act.addProperty("supportsAudience", meta.supportsAudience());
            act.addProperty("visualSafe", meta.visualSafe());

            JsonArray paramsArr = new JsonArray();
            for (ActionParamSpec p : meta.params()) {
                JsonObject pObj = new JsonObject();
                pObj.addProperty("name", p.name());
                if (p.nestedSchemaClass() != null) {
                    describeType(pObj, p.nestedSchemaClass(), null, new HashSet<>());
                } else {
                    pObj.addProperty("type", p.type());
                }
                if (p.defaultValue() != null) {
                    pObj.addProperty("defaultValue", p.defaultValue());
                }
                if (p.contextFallback() != null) {
                    pObj.addProperty("contextFallback", p.contextFallback());
                }
                paramsArr.add(pObj);
            }
            act.add("params", paramsArr);
            sorted.put(entry.getKey(), act);
        }
        JsonObject out = new JsonObject();
        sorted.forEach(out::add);
        return out;
    }

    private static JsonObject buildLibrariesJson() {
        Map<String, JsonObject> sorted = new TreeMap<>();
        for (ScriptLibrary lib : ScriptLibraryLoader.INSTANCE.getAllLibraries().values()) {
            String alias = lib.getCallAlias();
            JsonObject libObj = new JsonObject();
            libObj.addProperty("id", lib.getId() != null ? lib.getId().toString() : alias);
            libObj.addProperty("alias", alias);

            Map<String, JsonObject> fns = new TreeMap<>();
            for (Map.Entry<String, HnsLibraryCallable> fnEntry : lib.getCallables().entrySet()) {
                JsonObject fnObj = new JsonObject();
                JsonArray paramsArr = new JsonArray();
                if (fnEntry.getValue() instanceof NativeLibraryFunction nativeFn) {
                    for (String paramName : nativeFn.getPositionalParameterNames()) {
                        paramsArr.add(paramName);
                    }
                }
                fnObj.add("params", paramsArr);
                fns.put(fnEntry.getKey(), fnObj);
            }
            libObj.add("functions", mapToJson(fns));
            sorted.put(alias, libObj);
        }
        JsonObject out = new JsonObject();
        sorted.forEach(out::add);
        return out;
    }

    private static JsonObject buildBuiltinsJson() {
        Map<String, JsonObject> sorted = new TreeMap<>();
        for (ScriptBuiltins.BuiltinSpec spec : ScriptBuiltins.getAllSpecs().values()) {
            JsonObject bObj = new JsonObject();
            bObj.addProperty("name", spec.name());
            bObj.addProperty("minArgs", spec.minArgs());
            bObj.addProperty("maxArgs", spec.maxArgs());
            if (spec.paramNames() != null && !spec.paramNames().isEmpty()) {
                bObj.add("params", toStringArray(spec.paramNames()));
            }
            sorted.put(spec.name(), bObj);
        }
        JsonObject out = new JsonObject();
        sorted.forEach(out::add);
        return out;
    }

    private static JsonArray toStringArray(Collection<String> values) {
        JsonArray arr = new JsonArray();
        for (String v : values) {
            arr.add(v);
        }
        return arr;
    }

    private static JsonObject mapToJson(Map<String, JsonObject> entries) {
        JsonObject obj = new JsonObject();
        entries.forEach(obj::add);
        return obj;
    }
}
