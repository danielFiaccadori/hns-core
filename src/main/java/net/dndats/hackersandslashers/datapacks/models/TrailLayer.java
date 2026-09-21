package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public class TrailLayer {
    private final String id;
    private final List<ResourceLocation> textures;
    private final String blendMode;
    private final TrailColor color;
    private final String easeMode;
    private final float durationMultiplier;
    private final String condition;
    private final float opacity;
    private final float scaleMultiplier;

    public TrailLayer(String id, List<ResourceLocation> textures, String blendMode, TrailColor color, String easeMode, float durationMultiplier, String condition, float opacity, float scaleMultiplier) {
        this.id = id;
        this.textures = textures;
        this.blendMode = blendMode;
        this.color = color;
        this.easeMode = easeMode;
        this.durationMultiplier = durationMultiplier;
        this.condition = condition;
        this.opacity = opacity;
        this.scaleMultiplier = scaleMultiplier;
    }

    public String getId() {
        return id;
    }

    public List<ResourceLocation> getTextures() {
        return textures;
    }

    public String getBlendMode() {
        return blendMode;
    }

    public TrailColor getColor() {
        return color;
    }

    public String getEaseMode() {
        return easeMode;
    }

    public float getDurationMultiplier() {
        return durationMultiplier;
    }

    public String getCondition() {
        return condition;
    }

    public float getOpacity() {
        return opacity;
    }

    public float getScaleMultiplier() {
        return scaleMultiplier;
    }

    public static TrailLayer fromJson(JsonObject obj) {
        String id = obj.has("id") ? obj.get("id").getAsString() : "base";
        
        List<ResourceLocation> textures = new ArrayList<>();
        if (obj.has("textures")) {
            JsonArray texArray = obj.getAsJsonArray("textures");
            for (JsonElement element : texArray) {
                textures.add(ResourceLocation.parse(element.getAsString()));
            }
        }

        String blendMode = obj.has("blendMode") ? obj.get("blendMode").getAsString() : "translucent";
        
        JsonElement colorElement = obj.has("color") ? obj.get("color") : (obj.has("colorMultiplier") ? obj.get("colorMultiplier") : null);
        TrailColor color = colorElement != null ? TrailColor.fromJson(colorElement) : new TrailColor(List.of(-1), 0f, null, null);
        
        String easeMode = obj.has("easeMode") ? obj.get("easeMode").getAsString() : "shrink_and_fade";
        float durationMultiplier = obj.has("durationMultiplier") ? obj.get("durationMultiplier").getAsFloat() : 1.0f;
        String condition = obj.has("condition") ? obj.get("condition").getAsString() : null;
        float opacity = obj.has("opacity") ? obj.get("opacity").getAsFloat() : 1.0f;
        float scaleMultiplier = obj.has("scaleMultiplier") ? obj.get("scaleMultiplier").getAsFloat() : 1.0f;

        return new TrailLayer(id, textures, blendMode, color, easeMode, durationMultiplier, condition, opacity, scaleMultiplier);
    }
}
