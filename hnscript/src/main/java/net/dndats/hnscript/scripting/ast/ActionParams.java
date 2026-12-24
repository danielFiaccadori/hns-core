package net.dndats.hnscript.scripting.ast;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.utils.helper.HnsParserHelper;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ActionParams {

    public static final ActionParams EMPTY = new ActionParams(Collections.emptyMap(), new JsonObject());

    private final Map<String, Object> values;
    @Nullable
    private JsonObject cachedJson;

    private ActionParams(Map<String, Object> values, @Nullable JsonObject cachedJson) {
        this.values = values != null ? Collections.unmodifiableMap(values) : Collections.emptyMap();
        this.cachedJson = cachedJson;
    }

    public static ActionParams of(@Nullable Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            return EMPTY;
        }
        return new ActionParams(new LinkedHashMap<>(values), null);
    }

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

    public boolean has(@Nullable String key) {
        return key != null && this.values.get(key) != null;
    }

    public boolean isEmpty() {
        return this.values.isEmpty();
    }

    @Nullable
    public Object getRaw(@Nullable String key) {
        return key != null ? this.values.get(key) : null;
    }

    public Map<String, Object> asMap() {
        return this.values;
    }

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

    public float getFloat(String key, float defaultValue) {
        return (float) getDouble(key, defaultValue);
    }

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

    public boolean getBoolean(String key, boolean defaultValue) {
        Object val = getRaw(key);
        if (val == null) {
            return defaultValue;
        }
        return ScriptExecutionContext.toBoolean(val);
    }

    @Nullable
    public String getString(String key, @Nullable String defaultValue) {
        Object val = getRaw(key);
        if (val == null) {
            return defaultValue;
        }
        return String.valueOf(val);
    }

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

    public boolean getFirstBoolean(boolean defaultValue, String... keys) {
        for (String key : keys) {
            if (has(key)) {
                return getBoolean(key, defaultValue);
            }
        }
        return defaultValue;
    }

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

    public String toJsonString() {
        return toJsonObject().toString();
    }
}

