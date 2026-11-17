package net.dndats.hackersandslashers.utils.helper;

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

/**
 * Stateless utility helper for HnS script extension validation, primitive token conversion,
 * dot-path object merging, and formatting parser diagnostic errors.
 */
public final class HnsParserHelper {

    public static final String HNS_EXTENSION = ".hns";
    public static final String JSON_EXTENSION = ".json";

    private HnsParserHelper() {
        // Private constructor for stateless utility class
    }

    /**
     * Checks if the given path has the .hns extension.
     *
     * @param path The file path or resource path.
     * @return True if the path ends with .hns (case-insensitive).
     */
    public static boolean isHnsFile(String path) {
        return path != null && path.toLowerCase().endsWith(HNS_EXTENSION);
    }

    /**
     * Checks if the given ResourceLocation represents an .hns resource.
     *
     * @param location The ResourceLocation to inspect.
     * @return True if the path ends with .hns.
     */
    public static boolean isHnsFile(ResourceLocation location) {
        return location != null && isHnsFile(location.getPath());
    }

    /**
     * Checks if the given path has the .json extension.
     *
     * @param path The file path or resource path.
     * @return True if the path ends with .json (case-insensitive).
     */
    public static boolean isJsonFile(String path) {
        return path != null && path.toLowerCase().endsWith(JSON_EXTENSION);
    }

    /**
     * Checks if the given ResourceLocation represents a .json resource.
     *
     * @param location The ResourceLocation to inspect.
     * @return True if the path ends with .json.
     */
    public static boolean isJsonFile(ResourceLocation location) {
        return location != null && isJsonFile(location.getPath());
    }

    /**
     * Checks if the given path represents a Bedrock geometry or animation JSON asset
     * (.geo.json or .animation.json) that should not be parsed as an HnS domain script.
     *
     * @param path The file path or resource path.
     * @return True if the path ends with .geo.json or .animation.json (case-insensitive).
     */
    public static boolean isBedrockAssetFile(String path) {
        if (path == null) {
            return false;
        }
        String lower = path.toLowerCase();
        return lower.endsWith(".geo.json") || lower.endsWith(".animation.json");
    }

    /**
     * Checks if the given path is a supported HnS script file (.hns or .json).
     *
     * @param path The file path or resource path.
     * @return True if supported script format.
     */
    public static boolean isSupportedScript(String path) {
        return isHnsFile(path) || isJsonFile(path);
    }

    /**
     * Checks if the given ResourceLocation is a supported HnS script file (.hns or .json).
     *
     * @param location The ResourceLocation to inspect.
     * @return True if supported script format.
     */
    public static boolean isSupportedScript(ResourceLocation location) {
        return location != null && isSupportedScript(location.getPath());
    }

    /**
     * Strips either .hns or .json extension from the given path if present.
     *
     * @param path The resource path.
     * @return Cleaned path without extension.
     */
    public static String stripScriptExtension(String path) {
        if (path == null) {
            return "";
        }
        if (isHnsFile(path)) {
            return path.substring(0, path.length() - HNS_EXTENSION.length());
        }
        if (isJsonFile(path)) {
            return path.substring(0, path.length() - JSON_EXTENSION.length());
        }
        return path;
    }

    /**
     * Extracts the simple filename without extension and without leading directories.
     * For example, "weapons/fire_sword/katana.hns" -> "katana".
     *
     * @param path The resource path.
     * @return The simple filename without directories or script extension.
     */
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

    /**
     * Converts an unquoted raw token into its appropriate Gson JsonElement
     * (boolean, null, integer, floating-point number, or unquoted string).
     *
     * @param rawToken The trimmed unquoted token string.
     * @return The corresponding JsonElement.
     */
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

    /**
     * Inserts a value into a target JsonObject, expanding dot-notation paths for unquoted keys
     * and deep-merging nested JsonObjects if keys already exist.
     *
     * @param target      The target JsonObject.
     * @param key         The key or dot-separated key path.
     * @param isQuotedKey True if the key was enclosed in quotes (disables dot-splitting).
     * @param value       The JsonElement value to assign.
     */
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

    /**
     * Inserts a value into a JsonObject, deep-merging if both existing and new values are JsonObjects.
     *
     * @param target The target JsonObject.
     * @param key    The direct property key.
     * @param value  The JsonElement value to insert.
     */
    public static void putOrMerge(JsonObject target, String key, JsonElement value) {
        JsonElement existing = target.get(key);
        if (existing != null && existing.isJsonObject() && value != null && value.isJsonObject()) {
            deepMergeObjects(existing.getAsJsonObject(), value.getAsJsonObject());
        } else {
            target.add(key, value);
        }
    }

    /**
     * Recursively merges all entries from source into target.
     *
     * @param target The destination JsonObject.
     * @param source The source JsonObject whose entries will be merged.
     */
    public static void deepMergeObjects(JsonObject target, JsonObject source) {
        for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
            putOrMerge(target, entry.getKey(), entry.getValue());
        }
    }

    /**
     * Formats a syntax error with source file name, line number, and column number.
     *
     * @param sourceName Identifier or file name of the script.
     * @param line       1-based line number where the error occurred.
     * @param column     1-based column number where the error occurred.
     * @param detail     Detailed description of the syntax issue.
     * @return Formatted diagnostic string.
     */
    public static String formatParseError(String sourceName, int line, int column, String detail) {
        if (line > 0 && column > 0) {
            return String.format("[%s at line %d, col %d]: %s", sourceName, line, column, detail);
        }
        if (line > 0) {
            return String.format("[%s at line %d]: %s", sourceName, line, detail);
        }
        return String.format("[%s]: %s", sourceName, detail);
    }

    /**
     * Converts a {@link JsonElement} into a standard script runtime Java value
     * ({@code Boolean}, {@code Number}, {@code String}, {@code List}, {@code Map}, or {@code null}).
     */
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

    /**
     * Converts a standard Java value into a {@link JsonElement}.
     */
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
