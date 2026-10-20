package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import net.minecraft.util.ExtraCodecs;

import java.util.ArrayList;
import java.util.List;

/**
 * Definition of a weapon trail configuration loaded from datapacks.
 */
public class TrailDefinition {
    private final List<TrailLayer> layers;
    private final List<TrailLayer> thicknessLayers;
    private final TrailLayer impactParticle;
    private final TrailLayer terrainSliceParticle;
    private final TrailLayer parryParticle;

    /**
     * Backwards-compatible constructor without parry particle layer.
     */
    public TrailDefinition(List<TrailLayer> layers, List<TrailLayer> thicknessLayers, TrailLayer impactParticle, TrailLayer terrainSliceParticle) {
        this(layers, thicknessLayers, impactParticle, terrainSliceParticle, null);
    }

    /**
     * Constructs a full trail definition including all particle layers.
     */
    public TrailDefinition(List<TrailLayer> layers, List<TrailLayer> thicknessLayers, TrailLayer impactParticle, TrailLayer terrainSliceParticle, TrailLayer parryParticle) {
        this.layers = layers;
        this.thicknessLayers = thicknessLayers;
        this.impactParticle = impactParticle;
        this.terrainSliceParticle = terrainSliceParticle;
        this.parryParticle = parryParticle;
    }

    public static final Codec<TrailDefinition> CODEC = ExtraCodecs.JSON.xmap(
            jsonElement -> TrailDefinition.fromJson(jsonElement.getAsJsonObject()),
            TrailDefinition::toJson
    );

    /**
     * Serializes this trail definition to JSON.
     *
     * @return The serialized {@link JsonObject}.
     */
    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        if (layers != null && !layers.isEmpty()) {
            JsonArray arr = new JsonArray();
            for (TrailLayer l : layers) arr.add(l.toJson());
            obj.add("layers", arr);
        }
        if (thicknessLayers != null && !thicknessLayers.isEmpty()) {
            JsonArray arr = new JsonArray();
            for (TrailLayer l : thicknessLayers) arr.add(l.toJson());
            obj.add("thicknessLayers", arr);
        }
        if (impactParticle != null) obj.add("impactParticle", impactParticle.toJson());
        if (terrainSliceParticle != null) obj.add("terrainSliceParticle", terrainSliceParticle.toJson());
        if (parryParticle != null) obj.add("parryParticle", parryParticle.toJson());
        return obj;
    }

    /**
     * @return The primary ribbon layers.
     */
    public List<TrailLayer> getLayers() {
        return layers;
    }

    /**
     * @return The thickness visual layers.
     */
    public List<TrailLayer> getThicknessLayers() {
        return thicknessLayers;
    }

    /**
     * @return The attack impact particle layer.
     */
    public TrailLayer getImpactParticle() {
        return impactParticle;
    }

    /**
     * @return The terrain slice particle layer.
     */
    public TrailLayer getTerrainSliceParticle() {
        return terrainSliceParticle;
    }

    /**
     * @return The parry reaction particle layer.
     */
    public TrailLayer getParryParticle() {
        return parryParticle;
    }

    /**
     * Deserializes a trail definition from JSON.
     *
     * @param obj Source JSON object.
     * @return The parsed {@link TrailDefinition}.
     */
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
        TrailLayer parryParticle = null;
        if (obj.has("parryParticle")) {
            parryParticle = TrailLayer.fromJson(obj.getAsJsonObject("parryParticle"));
        }
        return new TrailDefinition(layers, thicknessLayers, impactParticle, terrainSliceParticle, parryParticle);
    }
}
