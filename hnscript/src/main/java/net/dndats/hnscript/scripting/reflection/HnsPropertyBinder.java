package net.dndats.hnscript.scripting.reflection;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.FancyPathParser;
import net.dndats.hnscript.utils.helper.HnsTypeCoercionHelper;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Stateless Cold-Path reflection helper for discovering and binding {@link HnsProperty},
 * {@link HnsComponent}, and {@link HnsPostLoad} members on {@link ScriptableObject} and component classes.
 */
public final class HnsPropertyBinder {

    /**
     * Pre-resolved reflection metadata for a single {@link HnsProperty}-annotated field.
     */
    public record PropertyBinding(
            Field field,
            HnsProperty annotation,
            String primaryKey,
            Class<?> rawType,
            Type genericType
    ) {
    }

    /**
     * Pre-resolved reflection metadata for a single {@link HnsComponent}-annotated field.
     */
    public record ComponentFieldBinding(
            Field field,
            HnsComponent annotation,
            String primaryKey,
            HnsComponentSchema<?> componentSchema
    ) {
    }

    private HnsPropertyBinder() {
    }

    /**
     * Collects all non-static {@link HnsProperty} fields across the class hierarchy of {@code targetClass}
     * in parent-first declaration order.
     */
    public static List<PropertyBinding> collectPropertyBindings(Class<?> targetClass) {
        List<Class<?>> lineage = collectLineage(targetClass);
        List<PropertyBinding> bindings = new ArrayList<>();
        for (Class<?> current : lineage) {
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                HnsProperty prop = field.getAnnotation(HnsProperty.class);
                if (prop == null) {
                    continue;
                }
                field.setAccessible(true);
                String primary = prop.value().trim().isEmpty() ? field.getName() : prop.value().trim();
                bindings.add(new PropertyBinding(field, prop, primary, field.getType(), field.getGenericType()));
            }
        }
        return List.copyOf(bindings);
    }

    /**
     * Collects all non-static {@link HnsComponent} fields across the class hierarchy of {@code targetClass}
     * in parent-first declaration order.
     */
    public static List<ComponentFieldBinding> collectComponentFieldBindings(Class<?> targetClass) {
        List<Class<?>> lineage = collectLineage(targetClass);
        List<ComponentFieldBinding> bindings = new ArrayList<>();
        for (Class<?> current : lineage) {
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                HnsComponent comp = field.getAnnotation(HnsComponent.class);
                if (comp == null) {
                    continue;
                }
                field.setAccessible(true);
                String primary = comp.value().trim().isEmpty() ? field.getName() : comp.value().trim();
                HnsComponentSchema<?> schema = HnsComponentSchema.of(field.getType());
                bindings.add(new ComponentFieldBinding(field, comp, primary, schema));
            }
        }
        return List.copyOf(bindings);
    }

    /**
     * Collects all non-static {@link HnsPostLoad} methods across the class hierarchy of {@code targetClass}
     * in parent-first declaration order.
     */
    public static List<Method> collectPostLoadMethods(Class<?> targetClass) {
        List<Class<?>> lineage = collectLineage(targetClass);
        List<Method> methods = new ArrayList<>();
        for (Class<?> current : lineage) {
            for (Method method : current.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers()) || !method.isAnnotationPresent(HnsPostLoad.class)) {
                    continue;
                }
                method.setAccessible(true);
                methods.add(method);
            }
        }
        return List.copyOf(methods);
    }

    /**
     * Applies a single {@link PropertyBinding} onto {@code instance} from {@code setupObj} and/or {@code rootObj}.
     */
    public static void bindProperty(
            Object instance,
            PropertyBinding binding,
            @Nullable JsonObject setupObj,
            @Nullable JsonObject rootObj,
            String ownerName,
            @Nullable String defaultNamespace
    ) {
        bindProperty(instance, binding, null, setupObj, rootObj, ownerName, defaultNamespace);
    }

    /**
     * Applies a single {@link PropertyBinding} onto {@code instance} searching an optional dedicated sub-block
     * first (when present), then {@code setupObj} and/or {@code rootObj} according to scope.
     */
    public static void bindProperty(
            Object instance,
            PropertyBinding binding,
            @Nullable JsonObject primaryBlock,
            @Nullable JsonObject setupObj,
            @Nullable JsonObject rootObj,
            String ownerName,
            @Nullable String defaultNamespace
    ) {
        HnsProperty meta = binding.annotation();
        JsonElement found = primaryBlock != null ? findInObject(primaryBlock, binding.primaryKey()) : null;
        if (found == null || found.isJsonNull()) {
            found = findElement(binding.primaryKey(), meta.scope(), setupObj, rootObj);
        }

        if (found == null || found.isJsonNull()) {
            if (meta.required()) {
                throw new IllegalArgumentException(
                        "Missing required property '" + binding.primaryKey() + "' in " + ownerName + "."
                );
            }
            Object explicitDefault = resolveExplicitAnnotationDefault(meta, binding.rawType(), defaultNamespace);
            if (explicitDefault != null) {
                setFieldValue(instance, binding.field(), explicitDefault, ownerName);
            }
            return;
        }

        Object coerced = coerceJsonElement(
                found,
                binding.rawType(),
                binding.genericType(),
                meta.scriptRef(),
                meta.assetRef(),
                defaultNamespace,
                ownerName + "." + binding.primaryKey()
        );
        if (coerced != null || !binding.rawType().isPrimitive()) {
            setFieldValue(instance, binding.field(), coerced, ownerName);
        }
    }

    /**
     * Finds the non-null {@link JsonElement} for {@code key} in {@code setupObj} or {@code rootObj}
     * according strictly to {@code scope}.
     */
    @Nullable
    public static JsonElement findElement(
            String key,
            PropertyScope scope,
            @Nullable JsonObject setupObj,
            @Nullable JsonObject rootObj
    ) {
        return switch (scope) {
            case SETUP_ONLY -> findInObject(setupObj, key);
            case ROOT_ONLY -> findInObject(rootObj, key);
        };
    }

    /**
     * Assigns {@code value} to {@code field} on {@code instance}, wrapping reflection errors cleanly.
     */
    public static void setFieldValue(Object instance, Field field, @Nullable Object value, String ownerName) {
        try {
            field.set(instance, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(
                    "Failed to bind field '" + field.getName() + "' on " + ownerName + ": " + e.getMessage(), e
            );
        }
    }

    /**
     * Invokes all cached {@link HnsPostLoad} methods on {@code instance}, injecting {@link JsonObject},
     * {@link JsonElement}, {@link ParsedHnsScript}, or owning {@link ScriptableObject} parameters when requested.
     */
    public static void invokePostLoadMethods(
            Object instance,
            List<Method> methods,
            @Nullable JsonObject rootJson,
            @Nullable ParsedHnsScript parsed,
            String ownerName
    ) {
        invokePostLoadMethods(instance, methods, rootJson, rootJson, null, parsed, ownerName);
    }

    /**
     * Invokes all cached {@link HnsPostLoad} methods on {@code instance}, injecting {@link JsonElement},
     * {@link JsonObject}, {@link ParsedHnsScript}, and/or owning {@link ScriptableObject} when requested.
     */
    public static void invokePostLoadMethods(
            Object instance,
            List<Method> methods,
            @Nullable JsonObject rootJson,
            @Nullable JsonElement rawElement,
            @Nullable ScriptableObject owner,
            @Nullable ParsedHnsScript parsed,
            String ownerName
    ) {
        for (Method method : methods) {
            Class<?>[] paramTypes = method.getParameterTypes();
            Object[] args = new Object[paramTypes.length];
            for (int i = 0; i < paramTypes.length; i++) {
                Class<?> pt = paramTypes[i];
                if (pt == JsonObject.class) {
                    args[i] = rootJson;
                } else if (pt == JsonElement.class) {
                    args[i] = rawElement != null ? rawElement : rootJson;
                } else if (pt == ParsedHnsScript.class) {
                    args[i] = parsed;
                } else if (ScriptableObject.class.isAssignableFrom(pt)) {
                    args[i] = (owner != null && pt.isInstance(owner)) ? owner : null;
                } else {
                    args[i] = null;
                }
            }
            try {
                method.invoke(instance, args);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                if (cause instanceof RuntimeException re) {
                    throw re;
                }
                throw new IllegalStateException(
                        "@HnsPostLoad method '" + method.getName() + "' failed on " + ownerName + ": " + cause.getMessage(),
                        cause
                );
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(
                        "Cannot access @HnsPostLoad method '" + method.getName() + "' on " + ownerName, e
                );
            }
        }
    }

    /**
     * Converts a {@link JsonElement} into an instance of {@code targetType} (supporting primitives,
     * strings, enums, {@link ResourceLocation}, {@link Vec3}, {@link List}, {@link Set}, {@link Map},
     * raw Gson types, and nested component classes).
     */
    @Nullable
    public static Object coerceJsonElement(
            @Nullable JsonElement element,
            Class<?> targetType,
            @Nullable Type genericType,
            boolean scriptRef,
            @Nullable String defaultNamespace,
            String diagnosticPath
    ) {
        return coerceJsonElement(element, targetType, genericType, scriptRef, false, defaultNamespace, diagnosticPath);
    }

    /**
     * Converts a {@link JsonElement} into an instance of {@code targetType} with optional
     * {@code scriptRef} (logical script ID) or {@code assetRef} ({@link FancyPathParser}) coercion.
     */
    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object coerceJsonElement(
            @Nullable JsonElement element,
            Class<?> targetType,
            @Nullable Type genericType,
            boolean scriptRef,
            boolean assetRef,
            @Nullable String defaultNamespace,
            String diagnosticPath
    ) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        String ns = (defaultNamespace != null && !defaultNamespace.isBlank())
                ? defaultNamespace.trim()
                : HnScriptMod.defaultNamespace();

        if (targetType == JsonElement.class) {
            return element.deepCopy();
        }
        if (targetType == JsonObject.class) {
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("Expected JSON object block for '" + diagnosticPath + "'.");
            }
            return element.getAsJsonObject().deepCopy();
        }
        if (targetType == JsonArray.class) {
            if (!element.isJsonArray()) {
                throw new IllegalArgumentException("Expected JSON array for '" + diagnosticPath + "'.");
            }
            return element.getAsJsonArray().deepCopy();
        }

        if (targetType == String.class) {
            String str = extractAsString(element);
            if (str == null) {
                return null;
            }
            if (assetRef) {
                return FancyPathParser.parseString(str, resolveAssetContext(ns));
            }
            if (scriptRef) {
                ResourceLocation resolved = ScriptIdHelper.resolveScriptId(str, ns);
                return resolved != null ? resolved.toString() : null;
            }
            return str;
        }

        if (targetType == ResourceLocation.class) {
            String str = extractAsString(element);
            if (str == null || str.isBlank()) {
                return null;
            }
            if (assetRef) {
                return FancyPathParser.parseLocation(str, resolveAssetContext(ns));
            }
            if (scriptRef || !str.contains(":")) {
                return ScriptIdHelper.resolveScriptId(str, ns);
            }
            return ResourceLocation.tryParse(str.trim());
        }

        if (targetType == double.class || targetType == Double.class) {
            return HnsTypeCoercionHelper.toDouble(extractPrimitiveObject(element), 0.0);
        }
        if (targetType == float.class || targetType == Float.class) {
            return (float) HnsTypeCoercionHelper.toDouble(extractPrimitiveObject(element), 0.0);
        }
        if (targetType == int.class || targetType == Integer.class) {
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                Integer hexColor = tryParseHexColor(element.getAsString());
                if (hexColor != null) {
                    return hexColor;
                }
            }
            return (int) Math.round(HnsTypeCoercionHelper.toDouble(extractPrimitiveObject(element), 0.0));
        }
        if (targetType == long.class || targetType == Long.class) {
            return Math.round(HnsTypeCoercionHelper.toDouble(extractPrimitiveObject(element), 0.0));
        }
        if (targetType == short.class || targetType == Short.class) {
            return (short) Math.round(HnsTypeCoercionHelper.toDouble(extractPrimitiveObject(element), 0.0));
        }
        if (targetType == byte.class || targetType == Byte.class) {
            return (byte) Math.round(HnsTypeCoercionHelper.toDouble(extractPrimitiveObject(element), 0.0));
        }
        if (targetType == boolean.class || targetType == Boolean.class) {
            return HnsTypeCoercionHelper.toBoolean(extractPrimitiveObject(element), false);
        }

        if (targetType.isEnum()) {
            String str = extractAsString(element);
            if (str == null || str.isBlank()) {
                return null;
            }
            return parseEnumConstant((Class<? extends Enum>) targetType, str.trim(), diagnosticPath);
        }

        if (targetType == Vec3.class) {
            if (element.isJsonArray()) {
                JsonArray arr = element.getAsJsonArray();
                if (arr.size() >= 3) {
                    return new Vec3(
                            HnsTypeCoercionHelper.toDouble(extractPrimitiveObject(arr.get(0)), 0.0),
                            HnsTypeCoercionHelper.toDouble(extractPrimitiveObject(arr.get(1)), 0.0),
                            HnsTypeCoercionHelper.toDouble(extractPrimitiveObject(arr.get(2)), 0.0)
                    );
                }
            }
            return null;
        }

        if (List.class.isAssignableFrom(targetType) || Set.class.isAssignableFrom(targetType)) {
            Type elemGeneric = extractTypeArgument(genericType, 0);
            Class<?> elemClass = resolveRawClass(elemGeneric);
            List<Object> converted = new ArrayList<>();
            if (element.isJsonArray()) {
                JsonArray arr = element.getAsJsonArray();
                for (int i = 0; i < arr.size(); i++) {
                    Object item = coerceJsonElement(
                            arr.get(i), elemClass, elemGeneric, scriptRef, assetRef, ns, diagnosticPath + "[" + i + "]"
                    );
                    if (item != null) {
                        converted.add(item);
                    }
                }
            } else {
                Object single = coerceJsonElement(element, elemClass, elemGeneric, scriptRef, assetRef, ns, diagnosticPath);
                if (single != null) {
                    converted.add(single);
                }
            }
            if (Set.class.isAssignableFrom(targetType)) {
                return new LinkedHashSet<>(converted);
            }
            return new ArrayList<>(converted);
        }

        if (Map.class.isAssignableFrom(targetType)) {
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("Expected JSON object for map property '" + diagnosticPath + "'.");
            }
            Type keyGeneric = extractTypeArgument(genericType, 0);
            Type valGeneric = extractTypeArgument(genericType, 1);
            Class<?> keyClass = resolveRawClass(keyGeneric);
            Class<?> valClass = resolveRawClass(valGeneric);
            JsonObject obj = element.getAsJsonObject();
            Map<Object, Object> result = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                Object key = coerceMapKey(entry.getKey(), keyClass, scriptRef, ns, diagnosticPath);
                Object val = coerceJsonElement(
                        entry.getValue(), valClass, valGeneric, scriptRef, assetRef, ns, diagnosticPath + "." + entry.getKey()
                );
                if (key != null && val != null) {
                    result.put(key, val);
                }
            }
            return new LinkedHashMap<>(result);
        }

        if (targetType == Object.class) {
            return jsonElementToJavaObject(element);
        }

        if (element.isJsonObject()) {
            return HnsComponentSchema.of(targetType).instantiateAndPopulate(element.getAsJsonObject(), ns);
        }

        if (HnsComponentSchema.supportsElementInstantiation(targetType)) {
            return HnsComponentSchema.of(targetType).instantiateFromElement(element, null, ns);
        }

        return null;
    }

    private static Object coerceMapKey(
            String rawKey,
            Class<?> keyClass,
            boolean scriptRef,
            String defaultNamespace,
            String diagnosticPath
    ) {
        if (keyClass == ResourceLocation.class) {
            return scriptRef || !rawKey.contains(":")
                    ? ScriptIdHelper.resolveScriptId(rawKey, defaultNamespace)
                    : ResourceLocation.tryParse(rawKey.trim());
        }
        if (keyClass.isEnum()) {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object enumKey = parseEnumConstant((Class<? extends Enum>) keyClass, rawKey.trim(), diagnosticPath);
            return enumKey;
        }
        return rawKey;
    }

    private static <E extends Enum<E>> E parseEnumConstant(Class<E> enumClass, String rawValue, String diagnosticPath) {
        for (E constant : enumClass.getEnumConstants()) {
            if (constant.name().equalsIgnoreCase(rawValue)) {
                return constant;
            }
        }
        throw new IllegalArgumentException(
                "Invalid value '" + rawValue + "' for enum " + enumClass.getSimpleName() + " at '" + diagnosticPath + "'."
        );
    }

    @Nullable
    private static Object resolveExplicitAnnotationDefault(
            HnsProperty meta,
            Class<?> rawType,
            @Nullable String defaultNamespace
    ) {
        String ns = (defaultNamespace != null && !defaultNamespace.isBlank())
                ? defaultNamespace.trim()
                : HnScriptMod.defaultNamespace();

        if (rawType == double.class || rawType == Double.class) {
            if (!Double.isNaN(meta.defaultDouble())) {
                return meta.defaultDouble();
            }
            if (meta.defaultInt() != Integer.MIN_VALUE) {
                return (double) meta.defaultInt();
            }
            return null;
        }
        if (rawType == float.class || rawType == Float.class) {
            if (!Double.isNaN(meta.defaultDouble())) {
                return (float) meta.defaultDouble();
            }
            if (meta.defaultInt() != Integer.MIN_VALUE) {
                return (float) meta.defaultInt();
            }
            return null;
        }
        if (rawType == int.class || rawType == Integer.class) {
            if (meta.defaultInt() != Integer.MIN_VALUE) {
                return meta.defaultInt();
            }
            if (!Double.isNaN(meta.defaultDouble())) {
                return (int) Math.round(meta.defaultDouble());
            }
            return null;
        }
        if (rawType == long.class || rawType == Long.class) {
            if (meta.defaultInt() != Integer.MIN_VALUE) {
                return (long) meta.defaultInt();
            }
            if (!Double.isNaN(meta.defaultDouble())) {
                return Math.round(meta.defaultDouble());
            }
            return null;
        }
        if (!HnsTypeCoercionHelper.UNSET_STRING_SENTINEL.equals(meta.defaultString())) {
            String defStr = meta.defaultString();
            if (rawType == String.class) {
                if (meta.assetRef()) {
                    return FancyPathParser.parseString(defStr, resolveAssetContext(ns));
                }
                if (meta.scriptRef()) {
                    ResourceLocation loc = ScriptIdHelper.resolveScriptId(defStr, ns);
                    return loc != null ? loc.toString() : null;
                }
                return defStr;
            }
            if (rawType == ResourceLocation.class) {
                if (meta.assetRef()) {
                    return FancyPathParser.parseLocation(defStr, resolveAssetContext(ns));
                }
                return meta.scriptRef() || !defStr.contains(":")
                        ? ScriptIdHelper.resolveScriptId(defStr, ns)
                        : ResourceLocation.tryParse(defStr.trim());
            }
            if (rawType.isEnum()) {
                @SuppressWarnings({"unchecked", "rawtypes"})
                Object enumVal = parseEnumConstant((Class<? extends Enum>) rawType, defStr.trim(), meta.value());
                return enumVal;
            }
        }
        return null;
    }

    /**
     * Parses a hexadecimal color literal ({@code #RRGGBB}, {@code #AARRGGBB}, {@code 0xRRGGBB}, or {@code 0xAARRGGBB})
     * into an ARGB 32-bit integer, returning {@code null} when {@code raw} is not a hex color prefix.
     */
    @Nullable
    public static Integer tryParseHexColor(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String clean = raw.trim();
        String digits;
        if (clean.startsWith("#")) {
            digits = clean.substring(1).trim();
        } else if (clean.startsWith("0x") || clean.startsWith("0X")) {
            digits = clean.substring(2).trim();
        } else {
            return null;
        }
        if (digits.isEmpty() || digits.length() > 8) {
            return null;
        }
        try {
            long val = Long.parseLong(digits, 16);
            if (digits.length() <= 6) {
                return (int) (0xFF000000L | val);
            }
            return (int) val;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    @Nullable
    public static JsonElement findInObject(@Nullable JsonObject obj, @Nullable String key) {
        if (obj == null || key == null || key.isBlank()) {
            return null;
        }
        if (obj.has(key) && !obj.get(key).isJsonNull()) {
            return obj.get(key);
        }
        return null;
    }

    private static List<Class<?>> collectLineage(Class<?> leafClass) {
        List<Class<?>> lineage = new ArrayList<>();
        Class<?> cursor = leafClass;
        while (cursor != null && cursor != Object.class && cursor != ScriptableObject.class) {
            lineage.add(0, cursor);
            cursor = cursor.getSuperclass();
        }
        return lineage;
    }

    @Nullable
    private static String extractAsString(JsonElement element) {
        if (element.isJsonPrimitive()) {
            return element.getAsString();
        }
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("id") && obj.get("id").isJsonPrimitive()) {
                return obj.get("id").getAsString();
            }
        }
        return null;
    }

    @Nullable
    private static Object extractPrimitiveObject(JsonElement element) {
        if (!element.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive prim = element.getAsJsonPrimitive();
        if (prim.isBoolean()) {
            return prim.getAsBoolean();
        }
        if (prim.isNumber()) {
            return prim.getAsDouble();
        }
        return prim.getAsString();
    }

    @Nullable
    private static Object jsonElementToJavaObject(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (element.isJsonPrimitive()) {
            return extractPrimitiveObject(element);
        }
        if (element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            List<Object> list = new ArrayList<>(arr.size());
            for (JsonElement item : arr) {
                list.add(jsonElementToJavaObject(item));
            }
            return Collections.unmodifiableList(list);
        }
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            Map<String, Object> map = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                map.put(entry.getKey(), jsonElementToJavaObject(entry.getValue()));
            }
            return Collections.unmodifiableMap(map);
        }
        return null;
    }

    @Nullable
    private static Type extractTypeArgument(@Nullable Type genericType, int index) {
        if (genericType instanceof ParameterizedType pt) {
            Type[] args = pt.getActualTypeArguments();
            if (index >= 0 && index < args.length) {
                return args[index];
            }
        }
        return Object.class;
    }

    private static Class<?> resolveRawClass(@Nullable Type type) {
        if (type instanceof Class<?> clazz) {
            return clazz;
        }
        if (type instanceof ParameterizedType pt && pt.getRawType() instanceof Class<?> raw) {
            return raw;
        }
        return Object.class;
    }

    public static String defaultDirectoryForRootType(String canonicalRootType) {
        String clean = canonicalRootType.trim().toLowerCase(Locale.ROOT);
        String plural;
        if (clean.endsWith("y") && clean.length() > 1 && !isVowel(clean.charAt(clean.length() - 2))) {
            plural = clean.substring(0, clean.length() - 1) + "ies";
        } else if (clean.endsWith("s")) {
            plural = clean;
        } else {
            plural = clean + "s";
        }
        return "scripts/" + plural;
    }

    private static boolean isVowel(char c) {
        return c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u';
    }

    @Nullable
    private static ResourceLocation resolveAssetContext(String defaultNs) {
        ResourceLocation active = FancyPathParser.currentScriptSource();
        if (active != null) {
            return active;
        }
        String safeNs = (defaultNs != null && !defaultNs.isBlank())
                ? defaultNs.trim()
                : HnScriptMod.defaultNamespace();
        return ResourceLocation.tryBuild(safeNs, "__property__");
    }
}
