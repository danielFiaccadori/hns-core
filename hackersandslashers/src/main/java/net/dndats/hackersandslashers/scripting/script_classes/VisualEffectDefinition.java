package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.utils.FancyPathParser;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public abstract class VisualEffectDefinition extends ScriptableObject {

    private static final Set<String> VFX_ASSET_PATH_KEYS = Set.of("model", "texture", "animation");

    protected final Map<String, Object> declaredParameters = new LinkedHashMap<>();

    protected VisualEffectDefinition() {
        super();
    }

    protected VisualEffectDefinition(ResourceLocation id) {
        super(id);
    }

    public Map<String, Object> getDeclaredParameters() {
        return Collections.unmodifiableMap(this.declaredParameters);
    }

    @Override
    public void populateFromParsedScript(ParsedHnsScript script) {
        super.populateFromParsedScript(script);
        if (script != null && script.abilityParameters() != null) {
            for (Map.Entry<String, Object> entry : script.abilityParameters().entrySet()) {
                Object val = entry.getValue();
                if (val instanceof String str && !str.isBlank() && VFX_ASSET_PATH_KEYS.contains(entry.getKey())) {
                    String resolved = FancyPathParser.parseString(str);
                    val = resolved != null ? resolved : str.trim();
                }
                this.declaredParameters.put(entry.getKey(), val);
            }
        }
    }

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.CLIENT_SIDE;
    }

    public JsonObject toPayloadJson() {
        return new JsonObject();
    }

    @Nullable
    protected static String readOptionalString(JsonObject setup, JsonObject root, String... keys) {
        for (String key : keys) {
            JsonElement elem = getPresentElement(setup, root, key);
            if (elem != null && elem.isJsonPrimitive()) {
                String value = elem.getAsString();
                if (value != null && !value.isBlank()) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    @Nullable
    protected static Integer readOptionalInt(JsonObject setup, JsonObject root, String... keys) {
        for (String key : keys) {
            JsonElement elem = getPresentElement(setup, root, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()) {
                return elem.getAsInt();
            }
        }
        return null;
    }

    @Nullable
    protected static JsonElement getPresentElement(JsonObject setup, JsonObject root, String key) {
        if (setup != null && setup.has(key) && !setup.get(key).isJsonNull()) {
            return setup.get(key);
        }
        if (root != null && root.has(key) && !root.get(key).isJsonNull()) {
            return root.get(key);
        }
        return null;
    }

    protected static JsonObject buildMergedPayload(JsonObject setup, JsonObject root) {
        JsonObject merged = new JsonObject();
        if (root != null) {
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                String key = entry.getKey();
                if (!"setup".equals(key) && !"events".equals(key) && !"id".equals(key)) {
                    merged.add(key, entry.getValue().deepCopy());
                }
            }
        }
        if (setup != null) {
            for (Map.Entry<String, JsonElement> entry : setup.entrySet()) {
                String key = entry.getKey();
                if (!"id".equals(key)) {
                    merged.add(key, entry.getValue().deepCopy());
                }
            }
        }
        return merged;
    }

    protected JsonObject buildNormalizedPayload(JsonObject setup, JsonObject root) {
        JsonObject merged = buildMergedPayload(setup, root);
        normalizeObjectAssetPaths(merged);
        if (merged.has("layers") && merged.get("layers").isJsonArray()) {
            JsonArray layers = merged.getAsJsonArray("layers");
            for (JsonElement elem : layers) {
                if (elem != null && elem.isJsonObject()) {
                    normalizeObjectAssetPaths(elem.getAsJsonObject());
                }
            }
        }
        return merged;
    }

    private void normalizeObjectAssetPaths(JsonObject obj) {
        for (String key : VFX_ASSET_PATH_KEYS) {
            if (!obj.has(key) || obj.get(key).isJsonNull() || !obj.get(key).isJsonPrimitive()) {
                continue;
            }
            String raw = obj.get(key).getAsString();
            if (raw == null || raw.isBlank() || this.declaredParameters.containsKey(raw.trim())) {
                continue;
            }
            String parsed = FancyPathParser.parseString(raw);
            if (parsed != null && !parsed.isBlank()) {
                obj.addProperty(key, parsed);
            }
        }
    }
}

