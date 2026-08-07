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

    public TrailLayer(List<ResourceLocation> textures, String blendMode, String colorMultiplier, String easeMode, float durationMultiplier, String condition) {
        this.textures = textures;
        this.blendMode = blendMode;
        this.colorMultiplier = colorMultiplier;
        this.easeMode = easeMode;
        this.durationMultiplier = durationMultiplier;
        this.condition = condition;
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

        return new TrailLayer(textures, blendMode, colorMultiplier, easeMode, durationMultiplier, condition);
    }
}
