package net.dndats.hackersandslashers.scripting.ast;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight runtime parameter container decoupling HnScript action execution from eager
 * Gson {@link JsonObject} serialization. Supports direct Java primitive reads and lazy JSON conversion.
 */
public final class ActionParams {

    public static final ActionParams EMPTY = new ActionParams(Collections.emptyMap(), new JsonObject());

    private final Map<String, Object> values;
    @Nullable
    private JsonObject cachedJson;

    private ActionParams(Map<String, Object> values, @Nullable JsonObject cachedJson) {
        this.values = values != null ? Collections.unmodifiableMap(values) : Collections.emptyMap();
        this.cachedJson = cachedJson;
    }

    /**
     * Wraps a map of already evaluated Java script values without allocating JSON elements.
     *
     * @param values Evaluated parameter map ({@code Number}, {@code Boolean}, {@code String}, {@code List}, {@code Map}).
     * @return Immutable {@link ActionParams} wrapper.
     */
    public static ActionParams of(@Nullable Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            return EMPTY;
        }
        return new ActionParams(new LinkedHashMap<>(values), null);
    }

    /**
     * Wraps a legacy or network-deserialized {@link JsonObject} while retaining it for zero-cost re-serialization.
     *
     * @param json Source {@link JsonObject}.
     * @return Populated {@link ActionParams} wrapper.
     */
    @SuppressWarnings("unchecked")
    public static ActionParams fromJson(@Nullable JsonObject json) {
        if (json == null || json.isEmpty()) {
            return EMPTY;
        }
        Object converted = HnsParserHelper.jsonElementToJavaObject(json);
        if (converted instanceof Map<?, ?> map) {
            return new ActionParams((Map<String, Object>) map, json);
        }
        return new ActionParams(Collections.emptyMap(), json);
    }

    /**
     * Checks whether a non-null parameter value exists under the given key.
     *
     * @param key Parameter identifier.
     * @return {@code true} if the parameter is present and non-null.
     */
    public boolean has(@Nullable String key) {
        return key != null && this.values.get(key) != null;
    }

    /**
     * Returns whether this parameter container holds no entries.
     *
     * @return {@code true} if empty.
     */
    public boolean isEmpty() {
        return this.values.isEmpty();
    }

    /**
     * Returns the raw Java value stored for {@code key}, or {@code null} if absent.
     *
     * @param key Parameter identifier.
     * @return Stored Java value or {@code null}.
     */
    @Nullable
    public Object getRaw(@Nullable String key) {
        return key != null ? this.values.get(key) : null;
    }

    /**
     * Returns an unmodifiable view of the underlying Java parameter map.
     *
     * @return Read-only parameter map.
     */
    public Map<String, Object> asMap() {
        return this.values;
    }

    /**
     * Reads an integer parameter value, returning {@code defaultValue} when absent or non-numeric.
     */
    public int getInt(String key, int defaultValue) {
        Object val = getRaw(key);
        if (val instanceof Number n) {
            return n.intValue();
        }
        if (val instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return defaultValue;
    }

    /**
     * Reads a floating-point parameter value as {@code float}.
     */
    public float getFloat(String key, float defaultValue) {
        return (float) getDouble(key, defaultValue);
    }

    /**
     * Reads a numeric parameter value as {@code double}.
     */
    public double getDouble(String key, double defaultValue) {
        Object val = getRaw(key);
        if (val instanceof Number n) {
            return n.doubleValue();
        }
        if (val instanceof Boolean b) {
            return b ? 1.0 : 0.0;
        }
        if (val instanceof String s) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return defaultValue;
    }

    /**
     * Reads a boolean parameter value.
     */
    public boolean getBoolean(String key, boolean defaultValue) {
        Object val = getRaw(key);
        if (val == null) {
            return defaultValue;
        }
        return ScriptExecutionContext.toBoolean(val);
    }

    /**
     * Reads a string parameter value, returning {@code defaultValue} if missing.
     */
    @Nullable
    public String getString(String key, @Nullable String defaultValue) {
        Object val = getRaw(key);
        if (val == null) {
            return defaultValue;
        }
        return String.valueOf(val);
    }

    /**
     * Reads a 3-component numeric vector parameter as a {@link Vec3}, or {@code null} if absent/invalid.
     */
    @Nullable
    public Vec3 getVec3(String key) {
        Object val = getRaw(key);
        if (val instanceof List<?> list && list.size() >= 3) {
            return new Vec3(
                    ScriptExecutionContext.toDouble(list.get(0)),
                    ScriptExecutionContext.toDouble(list.get(1)),
                    ScriptExecutionContext.toDouble(list.get(2))
            );
        }
        if (val instanceof JsonArray arr && arr.size() >= 3) {
            return new Vec3(arr.get(0).getAsDouble(), arr.get(1).getAsDouble(), arr.get(2).getAsDouble());
        }
        return null;
    }

    /**
     * Reads a nested object/map parameter as a child {@link ActionParams}, or {@code null} if absent or not an object.
     */
    @SuppressWarnings("unchecked")
    @Nullable
    public ActionParams getObject(String key) {
        Object val = getRaw(key);
        if (val instanceof Map<?, ?> map) {
            return ActionParams.of((Map<String, Object>) map);
        }
        if (val instanceof JsonObject obj) {
            return ActionParams.fromJson(obj);
        }
        return null;
    }

    /**
     * Reads the first numeric value present across candidate alias keys.
     */
    @Nullable
    public Double getFirstDouble(String... keys) {
        for (String key : keys) {
            Object val = getRaw(key);
            if (val instanceof Number n) {
                return n.doubleValue();
            }
            if (val instanceof String s) {
                try {
                    return Double.parseDouble(s.trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }

    /**
     * Reads the first boolean value present across candidate alias keys, returning {@code defaultValue} if none exist.
     */
    public boolean getFirstBoolean(boolean defaultValue, String... keys) {
        for (String key : keys) {
            if (has(key)) {
                return getBoolean(key, defaultValue);
            }
        }
        return defaultValue;
    }

    /**
     * Reads the first string value present across candidate alias keys.
     */
    @Nullable
    public String getFirstString(@Nullable String defaultValue, String... keys) {
        for (String key : keys) {
            Object val = getRaw(key);
            if (val != null) {
                return String.valueOf(val);
            }
        }
        return defaultValue;
    }

    /**
     * Materializes (and caches) a Gson {@link JsonObject} representation for network serialization
     * or legacy JSON integrations.
     *
     * @return Materialized {@link JsonObject}.
     */
    public JsonObject toJsonObject() {
        if (this.cachedJson != null) {
            return this.cachedJson;
        }
        JsonObject built = new JsonObject();
        for (Map.Entry<String, Object> entry : this.values.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            JsonElement elem = HnsParserHelper.javaObjectToJsonElement(entry.getValue());
            if (elem != null && !elem.isJsonNull()) {
                built.add(entry.getKey(), elem);
            }
        }
        this.cachedJson = built;
        return built;
    }

    /**
     * Serializes this parameter container to a compact JSON string.
     */
    public String toJsonString() {
        return toJsonObject().toString();
    }
}

