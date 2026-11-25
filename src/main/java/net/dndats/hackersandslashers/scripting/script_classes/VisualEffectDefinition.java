package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Unified abstract base {@link ScriptableObject} for all visual effect definitions in HnScript
 * ({@code weapon_vfx}, {@code player_vfx}, and {@code world_vfx}).
 * Enforces {@link ScriptEventCapability#VISUAL_ONLY} and provides shared {@code param var} support
 * along with configuration JSON extraction helpers.
 */
public abstract class VisualEffectDefinition extends ScriptableObject {

    protected final Map<String, Object> declaredParameters = new LinkedHashMap<>();

    protected VisualEffectDefinition() {
        super();
    }

    protected VisualEffectDefinition(ResourceLocation id) {
        super(id);
    }

    /**
     * Returns declared {@code param var} parameter defaults configured in this VFX's {@code setup} block.
     *
     * @return Unmodifiable map of parameter names to default values.
     */
    public Map<String, Object> getDeclaredParameters() {
        return Collections.unmodifiableMap(this.declaredParameters);
    }

    /**
     * Populates compiled variables, event blocks, and declared {@code param var} defaults
     * from the parsed HnScript representation.
     *
     * @param script The parsed HnScript AST container.
     */
    @Override
    public void populateFromParsedScript(ParsedHnsScript script) {
        super.populateFromParsedScript(script);
        if (script != null && script.abilityParameters() != null) {
            this.declaredParameters.putAll(script.abilityParameters());
        }
    }

    /**
     * Enforces strictly visual-only script event and action capability for all VFX definitions.
     *
     * @return {@link ScriptEventCapability#VISUAL_ONLY}.
     */
    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.VISUAL_ONLY;
    }

    /**
     * Returns a flat parameter payload {@link JsonObject} suitable for merging with caller overrides
     * when spawning or attaching this visual effect.
     *
     * @return Parameter payload JSON object.
     */
    public JsonObject toPayloadJson() {
        return new JsonObject();
    }

    /**
     * Reads an optional non-blank string field from {@code setup} first, then falls back to {@code root}.
     *
     * @param setup The setup JSON object.
     * @param root  The root JSON object.
     * @param keys  Candidate key names in priority order.
     * @return The trimmed string value, or {@code null} if not declared or blank.
     */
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

    /**
     * Reads an optional integer field from {@code setup} first, then falls back to {@code root}.
     *
     * @param setup The setup JSON object.
     * @param root  The root JSON object.
     * @param keys  Candidate key names in priority order.
     * @return The integer value, or {@code null} if absent or non-numeric.
     */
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

    /**
     * Finds the first present non-null element for {@code key} in {@code setup} or {@code root}.
     *
     * @param setup The setup JSON object.
     * @param root  The root JSON object.
     * @param key   Property key.
     * @return Matching {@link JsonElement}, or {@code null}.
     */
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

    /**
     * Builds a normalized parameter payload by copying root-level non-structural keys first
     * and overlaying all entries from {@code setup} (excluding {@code id}).
     *
     * @param setup The setup JSON object.
     * @param root  The root JSON object.
     * @return Merged payload JSON object.
     */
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
}

