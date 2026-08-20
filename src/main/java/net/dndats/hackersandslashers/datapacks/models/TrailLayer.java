package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public class TrailLayer {
    private final List<ResourceLocation> textures;
    private final String blendMode;
    private final String colorMultiplier;
    private final String easeMode;
    private final float durationMultiplier;
    private final String condition;
    private final float opacity;
    private final float scaleMultiplier;

    public TrailLayer(List<ResourceLocation> textures, String blendMode, String colorMultiplier, String easeMode, float durationMultiplier, String condition, float opacity, float scaleMultiplier) {
        this.textures = textures;
        this.blendMode = blendMode;
        this.colorMultiplier = colorMultiplier;
        this.easeMode = easeMode;
        this.durationMultiplier = durationMultiplier;
        this.condition = condition;
        this.opacity = opacity;
        this.scaleMultiplier = scaleMultiplier;
    }

    public List<ResourceLocation> getTextures() {
        return textures;
    }

    public String getBlendMode() {
        return blendMode;
    }

    public String getColorMultiplier() {
        return colorMultiplier;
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
        List<ResourceLocation> textures = new ArrayList<>();
        if (obj.has("textures")) {
            JsonArray texArray = obj.getAsJsonArray("textures");
            for (JsonElement element : texArray) {
                textures.add(ResourceLocation.parse(element.getAsString()));
            }
        }

        String blendMode = obj.has("blendMode") ? obj.get("blendMode").getAsString() : "translucent";
        String colorMultiplier = obj.has("colorMultiplier") ? obj.get("colorMultiplier").getAsString() : null;
        String easeMode = obj.has("easeMode") ? obj.get("easeMode").getAsString() : "shrink_and_fade";
        float durationMultiplier = obj.has("durationMultiplier") ? obj.get("durationMultiplier").getAsFloat() : 1.0f;
        String condition = obj.has("condition") ? obj.get("condition").getAsString() : null;
        float opacity = obj.has("opacity") ? obj.get("opacity").getAsFloat() : 1.0f;
        float scaleMultiplier = obj.has("scaleMultiplier") ? obj.get("scaleMultiplier").getAsFloat() : 1.0f;

        return new TrailLayer(textures, blendMode, colorMultiplier, easeMode, durationMultiplier, condition, opacity, scaleMultiplier);
    }
}
