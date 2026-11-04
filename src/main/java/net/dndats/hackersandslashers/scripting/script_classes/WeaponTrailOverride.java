package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public class WeaponTrailOverride {
    public ResourceLocation base_trail;
    public TrailColor color;
    public Float scale;
    public Float duration;
    public Map<String, LayerOverride> layerOverrides = new HashMap<>();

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

    public static WeaponTrailOverride fromJson(JsonElement element) {
        if (element == null || element.isJsonNull()) return null;

        if (element.isJsonPrimitive()) {
            WeaponTrailOverride override = new WeaponTrailOverride();
            override.base_trail = ResourceLocation.tryParse(element.getAsString());
            return override;
        } else if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            WeaponTrailOverride override = new WeaponTrailOverride();
            if (obj.has("base_trail")) {
                override.base_trail = ResourceLocation.tryParse(obj.get("base_trail").getAsString());
            } else if (obj.has("base")) {
                // Support "base" as alternative to "base_trail"
                override.base_trail = ResourceLocation.tryParse(obj.get("base").getAsString());
            }

            if (obj.has("color")) {
                override.color = TrailColor.fromJson(obj.get("color"));
            } else if (obj.has("override_color")) {
                override.color = TrailColor.fromJson(obj.get("override_color"));
            }

            if (obj.has("scale")) {
                override.scale = obj.get("scale").getAsFloat();
            } else if (obj.has("override_scale")) {
                override.scale = obj.get("override_scale").getAsFloat();
            }

            if (obj.has("duration")) {
                override.duration = obj.get("duration").getAsFloat();
            } else if (obj.has("override_duration")) {
                override.duration = obj.get("override_duration").getAsFloat();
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
            
            return override;
        }

        return null;
    }
}
