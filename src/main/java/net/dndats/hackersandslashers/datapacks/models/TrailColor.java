package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class TrailColor {
    private final List<Integer> colors;
    private final float gradientRotation;
    private Float time;
    private TrailColor next;

    public TrailColor(List<Integer> colors, float gradientRotation, Float time, TrailColor next) {
        this.colors = colors;
        this.gradientRotation = gradientRotation;
        this.time = time;
        this.next = next;
    }

    public List<Integer> getColors() {
        return colors;
    }

    public float getGradientRotation() {
        return gradientRotation;
    }

    public Float getTime() {
        return time;
    }

    public void setTime(Float time) {
        this.time = time;
    }

    public TrailColor getNext() {
        return next;
    }

    public void setNext(TrailColor next) {
        this.next = next;
    }

    public static TrailColor fromJson(JsonElement element) {
        TrailColor root = parseNode(element);

        // Post-process to assign missing times linearly
        int totalNodes = 0;
        TrailColor current = root;
        while (current != null) {
            totalNodes++;
            current = current.getNext();
        }

        current = root;
        int index = 0;
        while (current != null) {
            if (current.getTime() == null) {
                if (totalNodes <= 1) {
                    current.setTime(0.0f);
                } else {
                    current.setTime(index / (float)(totalNodes - 1));
                }
            }
            index++;
            current = current.getNext();
        }

        return root;
    }

    private static TrailColor parseNode(JsonElement element) {
        List<Integer> parsedColors = new ArrayList<>();
        float rotation = 0f;
        Float time = null;
        TrailColor next = null;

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
            if (obj.has("time")) {
                time = obj.get("time").getAsFloat();
            }
            if (obj.has("next") && !obj.get("next").isJsonNull()) {
                next = parseNode(obj.get("next"));
            } else if (obj.has("then") && !obj.get("then").isJsonNull()) {
                next = parseNode(obj.get("then"));
            }
        }

        if (parsedColors.isEmpty()) {
            parsedColors.add(-1); // Default indicator to use weapon base color
        }
        
        // Limit to 5 colors max as requested
        if (parsedColors.size() > 5) {
            parsedColors = parsedColors.subList(0, 5);
        }
        
        return new TrailColor(parsedColors, rotation, time, next);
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
