package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class TrailColor {
    private final List<Integer> colors;
    private final float gradientRotation;

    public TrailColor(List<Integer> colors, float gradientRotation) {
        this.colors = colors;
        this.gradientRotation = gradientRotation;
    }

    public List<Integer> getColors() {
        return colors;
    }

    public float getGradientRotation() {
        return gradientRotation;
    }

    public static TrailColor fromJson(JsonElement element) {
        List<Integer> parsedColors = new ArrayList<>();
        float rotation = 0f;

        if (element.isJsonPrimitive()) {
            parsedColors.add(parseColor(element.getAsString()));
        } else if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement e : array) {
                parsedColors.add(parseColor(e.getAsString()));
            }
        } else if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("colors")) {
                JsonElement colorsElement = obj.get("colors");
                if (colorsElement.isJsonArray()) {
                    JsonArray array = colorsElement.getAsJsonArray();
                    for (JsonElement e : array) {
                        parsedColors.add(parseColor(e.getAsString()));
                    }
                } else if (colorsElement.isJsonPrimitive()) {
                    parsedColors.add(parseColor(colorsElement.getAsString()));
                }
            }
            if (obj.has("gradientRotation")) {
                rotation = obj.get("gradientRotation").getAsFloat();
            }
        }

        if (parsedColors.isEmpty()) {
            parsedColors.add(-1); // Default indicator to use weapon base color
        }
        
        // Limit to 5 colors max as requested
        if (parsedColors.size() > 5) {
            parsedColors = parsedColors.subList(0, 5);
        }
        
        return new TrailColor(parsedColors, rotation);
    }

    private static int parseColor(String hex) {
        if (hex == null) return -1;
        if (hex.startsWith("#")) hex = hex.substring(1);
        try {
            return Integer.parseInt(hex, 16);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
