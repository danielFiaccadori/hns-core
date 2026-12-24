package net.dndats.hnscript.utils.helper;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HnsParserHelper {

    public static final String HNS_EXTENSION = ".hns";

    private HnsParserHelper() {
        // Private constructor for stateless utility class
    }

    public static boolean isHnsFile(String path) {
        return path != null && path.toLowerCase().endsWith(HNS_EXTENSION);
    }

    public static boolean isHnsFile(ResourceLocation location) {
        return location != null && isHnsFile(location.getPath());
    }

    public static boolean isBedrockAssetFile(String path) {
        if (path == null) {
            return false;
        }
        String lower = path.toLowerCase();
        return lower.endsWith(".geo.json") || lower.endsWith(".animation.json");
    }

    public static boolean isSupportedScript(String path) {
        return isHnsFile(path);
    }

    public static boolean isSupportedScript(ResourceLocation location) {
        return location != null && isSupportedScript(location.getPath());
    }

    public static String stripScriptExtension(String path) {
        if (path == null) {
            return "";
        }
        if (isHnsFile(path)) {
            return path.substring(0, path.length() - HNS_EXTENSION.length());
        }
        return path;
    }

    public static String extractSimpleFileName(String path) {
        if (path == null) {
            return "";
        }
        String stripped = stripScriptExtension(path);
        int lastSlash = stripped.lastIndexOf('/');
        if (lastSlash != -1) {
            return stripped.substring(lastSlash + 1);
        }
        return stripped;
    }

    public static JsonElement parsePrimitiveValue(String rawToken) {
        if (rawToken == null) {
            return JsonNull.INSTANCE;
        }
        String trimmed = rawToken.trim();
        if (trimmed.isEmpty() || "null".equalsIgnoreCase(trimmed)) {
            return JsonNull.INSTANCE;
        }
        if ("true".equalsIgnoreCase(trimmed)) {
            return new JsonPrimitive(true);
        }
        if ("false".equalsIgnoreCase(trimmed)) {
            return new JsonPrimitive(false);
        }

        // Check if token looks like a valid integer or decimal number
        char first = trimmed.charAt(0);
        if ((first >= '0' && first <= '9') || first == '-' || first == '+') {
            try {
                if (!trimmed.contains(".") && !trimmed.contains("e") && !trimmed.contains("E")) {
                    long longVal = Long.parseLong(trimmed);
                    if (longVal >= Integer.MIN_VALUE && longVal <= Integer.MAX_VALUE) {
                        return new JsonPrimitive((int) longVal);
                    }
                    return new JsonPrimitive(longVal);
                } else {
                    double doubleVal = Double.parseDouble(trimmed);
                    if (!Double.isNaN(doubleVal) && !Double.isInfinite(doubleVal)) {
                        return new JsonPrimitive(doubleVal);
                    }
                }
            } catch (NumberFormatException ignored) {
                // Not a valid number; treat as unquoted string identifier
            }
        }

        return new JsonPrimitive(trimmed);
    }

    public static void putValueWithDotPath(JsonObject target, String key, boolean isQuotedKey, JsonElement value) {
        if (isQuotedKey || !key.contains(".")) {
            putOrMerge(target, key, value);
            return;
        }

        String[] segments = key.split("\\.");
        JsonObject current = target;
        for (int i = 0; i < segments.length - 1; i++) {
            String segment = segments[i].trim();
            if (segment.isEmpty()) {
                continue;
            }
            JsonElement existing = current.get(segment);
            if (existing != null && existing.isJsonObject()) {
                current = existing.getAsJsonObject();
            } else {
                JsonObject nextObj = new JsonObject();
                current.add(segment, nextObj);
                current = nextObj;
            }
        }

        String leafKey = segments[segments.length - 1].trim();
        if (!leafKey.isEmpty()) {
            putOrMerge(current, leafKey, value);
        }
    }

    public static void putOrMerge(JsonObject target, String key, JsonElement value) {
        JsonElement existing = target.get(key);
        if (existing != null && existing.isJsonObject() && value != null && value.isJsonObject()) {
            deepMergeObjects(existing.getAsJsonObject(), value.getAsJsonObject());
        } else {
            target.add(key, value);
        }
    }

    public static void deepMergeObjects(JsonObject target, JsonObject source) {
        for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
            putOrMerge(target, entry.getKey(), entry.getValue());
        }
    }

    public static String formatParseError(String sourceName, int line, int column, String detail) {
        if (line > 0 && column > 0) {
            return String.format("[%s at line %d, col %d]: %s", sourceName, line, column, detail);
        }
        if (line > 0) {
            return String.format("[%s at line %d]: %s", sourceName, line, detail);
        }
        return String.format("[%s]: %s", sourceName, detail);
    }

    public static Object jsonElementToJavaObject(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (element.isJsonPrimitive()) {
            JsonPrimitive prim = element.getAsJsonPrimitive();
            if (prim.isBoolean()) return prim.getAsBoolean();
            if (prim.isNumber()) return prim.getAsNumber();
            return prim.getAsString();
        }
        if (element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            List<Object> list = new ArrayList<>(arr.size());
            for (JsonElement item : arr) {
                list.add(jsonElementToJavaObject(item));
            }
            return list;
        }
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            Map<String, Object> map = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                map.put(entry.getKey(), jsonElementToJavaObject(entry.getValue()));
            }
            return map;
        }
        return null;
    }

    public static JsonElement javaObjectToJsonElement(Object value) {
        if (value == null) {
            return JsonNull.INSTANCE;
        }
        if (value instanceof JsonElement element) {
            return element;
        }
        if (value instanceof Boolean b) {
            return new JsonPrimitive(b);
        }
        if (value instanceof Number n) {
            return new JsonPrimitive(n);
        }
        if (value instanceof List<?> list) {
            JsonArray arr = new JsonArray();
            for (Object item : list) {
                arr.add(javaObjectToJsonElement(item));
            }
            return arr;
        }
        if (value instanceof Map<?, ?> map) {
            JsonObject obj = new JsonObject();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null) {
                    obj.add(String.valueOf(entry.getKey()), javaObjectToJsonElement(entry.getValue()));
                }
            }
            return obj;
        }
        return new JsonPrimitive(String.valueOf(value));
    }
}
