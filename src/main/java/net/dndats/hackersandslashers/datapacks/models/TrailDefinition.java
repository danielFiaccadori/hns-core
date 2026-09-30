package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class TrailDefinition {
    private final List<TrailLayer> layers;
    private final List<TrailLayer> thicknessLayers;
    private final TrailLayer impactParticle;
    private final TrailLayer terrainSliceParticle;

    public TrailDefinition(List<TrailLayer> layers, List<TrailLayer> thicknessLayers, TrailLayer impactParticle, TrailLayer terrainSliceParticle) {
        this.layers = layers;
        this.thicknessLayers = thicknessLayers;
        this.impactParticle = impactParticle;
        this.terrainSliceParticle = terrainSliceParticle;
    }

    public List<TrailLayer> getLayers() {
        return layers;
    }

    public List<TrailLayer> getThicknessLayers() {
        return thicknessLayers;
    }

    public TrailLayer getImpactParticle() {
        return impactParticle;
    }

    public TrailLayer getTerrainSliceParticle() {
        return terrainSliceParticle;
    }

    public static TrailDefinition fromJson(JsonObject obj) {
        List<TrailLayer> layers = new ArrayList<>();
        if (obj.has("layers")) {
            JsonArray layersArray = obj.getAsJsonArray("layers");
            for (JsonElement element : layersArray) {
                layers.add(TrailLayer.fromJson(element.getAsJsonObject()));
            }
        }
        List<TrailLayer> thicknessLayers = new ArrayList<>();
        if (obj.has("thicknessLayers")) {
            JsonArray layersArray = obj.getAsJsonArray("thicknessLayers");
            for (JsonElement element : layersArray) {
                thicknessLayers.add(TrailLayer.fromJson(element.getAsJsonObject()));
            }
        }
        TrailLayer impactParticle = null;
        if (obj.has("impactParticle")) {
            impactParticle = TrailLayer.fromJson(obj.getAsJsonObject("impactParticle"));
        }
        TrailLayer terrainSliceParticle = null;
        if (obj.has("terrainSliceParticle")) {
            terrainSliceParticle = TrailLayer.fromJson(obj.getAsJsonObject("terrainSliceParticle"));
        }
        return new TrailDefinition(layers, thicknessLayers, impactParticle, terrainSliceParticle);
    }
}
