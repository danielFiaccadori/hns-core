package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import net.dndats.hackersandslashers.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Per-step or per-item override configuration for a {@code weapon_vfx} definition,
 * carrying normalized {@link #base_vfx}, optional visual overrides, and custom {@code param var} overrides.
 */
public class WeaponTrailOverride {

    private static final Set<String> RESERVED_KEYS = Set.of(
            "id", "base_vfx", "base", "color", "override_color",
            "scale", "override_scale", "duration", "override_duration", "layer_overrides"
    );

    public ResourceLocation base_vfx;
    public TrailColor color;
    public Float scale;
    public Float duration;
    public Map<String, LayerOverride> layerOverrides = new HashMap<>();
    public Map<String, Object> paramOverrides = new LinkedHashMap<>();

    public static class LayerOverride {
        public TrailColor color;
        public Float scale;
        public Float duration;
        public Float opacity;

        public static LayerOverride fromJson(JsonElement element) {
            if (element == null || !element.isJsonObject()) return null;
            JsonObject obj = element.getAsJsonObject();
            LayerOverride override = new LayerOverride();
            if (obj.has("color")) override.color = TrailColor.fromJson(obj.get("color"));
            if (obj.has("scale")) override.scale = obj.get("scale").getAsFloat();
            if (obj.has("duration")) override.duration = obj.get("duration").getAsFloat();
            if (obj.has("opacity")) override.opacity = obj.get("opacity").getAsFloat();
            return override;
        }
    }

    /**
     * Parses a {@link WeaponTrailOverride} from a script ID primitive, datapack path,
     * or parameterized block {@code weaponVfx = trail_id { param = value }}.
     *
     * @param element Source JSON element.
     * @return Parsed override instance, or {@code null} if null/unsupported.
     */
    public static WeaponTrailOverride fromJson(JsonElement element) {
        if (element == null || element.isJsonNull()) return null;

        if (element.isJsonPrimitive()) {
            ResourceLocation resolved = ScriptIdHelper.resolveScriptId(element.getAsString());
            if (resolved == null) {
                return null;
            }
            WeaponTrailOverride override = new WeaponTrailOverride();
            override.base_vfx = resolved;
            return override;
        } else if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            WeaponTrailOverride override = new WeaponTrailOverride();

            if (obj.has("id") && obj.get("id").isJsonPrimitive()) {
                override.base_vfx = ScriptIdHelper.resolveScriptId(obj.get("id").getAsString());
            } else if (obj.has("base_vfx") && obj.get("base_vfx").isJsonPrimitive()) {
                override.base_vfx = ScriptIdHelper.resolveScriptId(obj.get("base_vfx").getAsString());
            } else if (obj.has("base") && obj.get("base").isJsonPrimitive()) {
                override.base_vfx = ScriptIdHelper.resolveScriptId(obj.get("base").getAsString());
            }

            if (obj.has("color")) {
                override.color = TrailColor.fromJson(obj.get("color"));
            } else if (obj.has("override_color")) {
                override.color = TrailColor.fromJson(obj.get("override_color"));
            }

            if (obj.has("scale") && obj.get("scale").isJsonPrimitive()) {
                override.scale = obj.get("scale").getAsFloat();
                override.paramOverrides.put("scale", override.scale.doubleValue());
            } else if (obj.has("override_scale") && obj.get("override_scale").isJsonPrimitive()) {
                override.scale = obj.get("override_scale").getAsFloat();
                override.paramOverrides.put("scale", override.scale.doubleValue());
            }

            if (obj.has("duration") && obj.get("duration").isJsonPrimitive()) {
                override.duration = obj.get("duration").getAsFloat();
                override.paramOverrides.put("duration", override.duration.doubleValue());
            } else if (obj.has("override_duration") && obj.get("override_duration").isJsonPrimitive()) {
                override.duration = obj.get("override_duration").getAsFloat();
                override.paramOverrides.put("duration", override.duration.doubleValue());
            }

            if (obj.has("layer_overrides") && obj.get("layer_overrides").isJsonObject()) {
                JsonObject layersObj = obj.getAsJsonObject("layer_overrides");
                for (String key : layersObj.keySet()) {
                    LayerOverride layerOverride = LayerOverride.fromJson(layersObj.get(key));
                    if (layerOverride != null) {
                        override.layerOverrides.put(key, layerOverride);
                    }
                }
            }

            // Capture any additional custom param var overrides for runtime injection
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                if (!RESERVED_KEYS.contains(entry.getKey()) && !entry.getValue().isJsonNull()) {
                    override.paramOverrides.put(entry.getKey(), HnsParserHelper.jsonElementToJavaObject(entry.getValue()));
                }
            }

            return override;
        }

        return null;
    }
}
