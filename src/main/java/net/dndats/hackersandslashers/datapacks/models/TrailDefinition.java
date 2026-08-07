package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class TrailDefinition {
    private final List<TrailLayer> layers;

    public TrailDefinition(List<TrailLayer> layers) {
        this.layers = layers;
    }

    public List<TrailLayer> getLayers() {
        return layers;
    }

    public static TrailDefinition fromJson(JsonObject obj) {
        List<TrailLayer> layers = new ArrayList<>();
        if (obj.has("layers")) {
            JsonArray layersArray = obj.getAsJsonArray("layers");
            for (JsonElement element : layersArray) {
                layers.add(TrailLayer.fromJson(element.getAsJsonObject()));
            }
        }
        return new TrailDefinition(layers);
    }
}
