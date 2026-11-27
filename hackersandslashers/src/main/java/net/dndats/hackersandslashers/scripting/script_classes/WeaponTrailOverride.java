package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.utils.helper.HnsParserHelper;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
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

    @HnsProperty(value = "id", aliases = {"base_vfx", "base"}, scriptRef = true)
    public ResourceLocation base_vfx;

    @HnsProperty(value = "color", aliases = {"override_color"})
    public TrailColor color;

    @HnsProperty(value = "scale", aliases = {"override_scale"})
    public Float scale;

    @HnsProperty(value = "duration", aliases = {"override_duration"})
    public Float duration;

    @HnsProperty("layer_overrides")
    public Map<String, LayerOverride> layerOverrides = new HashMap<>();

    public Map<String, Object> paramOverrides = new LinkedHashMap<>();

    public static class LayerOverride {
        @HnsProperty("color")
        public TrailColor color;

        @HnsProperty("scale")
        public Float scale;

        @HnsProperty("duration")
        public Float duration;

        @HnsProperty("opacity")
        public Float opacity;
    }

    @HnsPostLoad
    private void bindShorthandAndParams(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonPrimitive()) {
            this.base_vfx = ScriptIdHelper.resolveScriptId(element.getAsString());
            return;
        }
        if (!element.isJsonObject()) {
            return;
        }
        if (this.scale != null) {
            this.paramOverrides.put("scale", this.scale.doubleValue());
        }
        if (this.duration != null) {
            this.paramOverrides.put("duration", this.duration.doubleValue());
        }
        JsonObject obj = element.getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if (!RESERVED_KEYS.contains(entry.getKey()) && !entry.getValue().isJsonNull()) {
                this.paramOverrides.put(entry.getKey(), HnsParserHelper.jsonElementToJavaObject(entry.getValue()));
            }
        }
    }
}
