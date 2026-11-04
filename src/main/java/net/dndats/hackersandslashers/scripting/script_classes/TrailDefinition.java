package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import net.minecraft.util.ExtraCodecs;

import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Definition of a weapon trail configuration loaded from datapacks.
 */
public class TrailDefinition {
    private final List<TrailLayer> layers;
    private final List<TrailLayer> thicknessLayers;
    private final List<TrailLayer> impactParticles;
    private final List<TrailLayer> terrainSliceParticles;
    private final List<TrailLayer> parryParticles;
    private final TrailUvMode uvMode;
    private final Float referenceLength;

    /**
     * Backwards-compatible constructor without parry particle layer.
     */
    public TrailDefinition(List<TrailLayer> layers, List<TrailLayer> thicknessLayers, TrailLayer impactParticle, TrailLayer terrainSliceParticle) {
        this(layers, thicknessLayers,
                impactParticle != null ? List.of(impactParticle) : List.of(),
                terrainSliceParticle != null ? List.of(terrainSliceParticle) : List.of(),
                List.of());
    }

    /**
     * Backwards-compatible constructor with single particle layers.
     */
    public TrailDefinition(List<TrailLayer> layers, List<TrailLayer> thicknessLayers, TrailLayer impactParticle, TrailLayer terrainSliceParticle, TrailLayer parryParticle) {
        this(layers, thicknessLayers,
                impactParticle != null ? List.of(impactParticle) : List.of(),
                terrainSliceParticle != null ? List.of(terrainSliceParticle) : List.of(),
                parryParticle != null ? List.of(parryParticle) : List.of());
    }

    /**
     * Backwards-compatible constructor with particle lists.
     */
    public TrailDefinition(List<TrailLayer> layers, List<TrailLayer> thicknessLayers, List<TrailLayer> impactParticles, List<TrailLayer> terrainSliceParticles, List<TrailLayer> parryParticles) {
        this(layers, thicknessLayers, impactParticles, terrainSliceParticles, parryParticles, TrailUvMode.ARC_PROGRESS, null);
    }

    /**
     * Constructs a full trail definition including multi-layered particle effects, UV mode, and reference arc length.
     */
    public TrailDefinition(List<TrailLayer> layers, List<TrailLayer> thicknessLayers, List<TrailLayer> impactParticles, List<TrailLayer> terrainSliceParticles, List<TrailLayer> parryParticles, TrailUvMode uvMode, Float referenceLength) {
        this.layers = layers != null ? layers : List.of();
        this.thicknessLayers = thicknessLayers != null ? thicknessLayers : List.of();
        this.impactParticles = impactParticles != null ? impactParticles : List.of();
        this.terrainSliceParticles = terrainSliceParticles != null ? terrainSliceParticles : List.of();
        this.parryParticles = parryParticles != null ? parryParticles : List.of();
        this.uvMode = uvMode != null ? uvMode : TrailUvMode.ARC_PROGRESS;
        this.referenceLength = referenceLength;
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
        if (impactParticles != null && !impactParticles.isEmpty()) {
            if (impactParticles.size() == 1) {
                obj.add("impactParticle", impactParticles.get(0).toJson());
            } else {
                JsonArray arr = new JsonArray();
                for (TrailLayer l : impactParticles) arr.add(l.toJson());
                obj.add("impactParticles", arr);
            }
        }
        if (terrainSliceParticles != null && !terrainSliceParticles.isEmpty()) {
            if (terrainSliceParticles.size() == 1) {
                obj.add("terrainSliceParticle", terrainSliceParticles.get(0).toJson());
            } else {
                JsonArray arr = new JsonArray();
                for (TrailLayer l : terrainSliceParticles) arr.add(l.toJson());
                obj.add("terrainSliceParticles", arr);
            }
        }
        if (parryParticles != null && !parryParticles.isEmpty()) {
            if (parryParticles.size() == 1) {
                obj.add("parryParticle", parryParticles.get(0).toJson());
            } else {
                JsonArray arr = new JsonArray();
                for (TrailLayer l : parryParticles) arr.add(l.toJson());
                obj.add("parryParticles", arr);
            }
        }
        if (uvMode != null) {
            obj.addProperty("uvMode", uvMode.name().toLowerCase(Locale.ROOT));
        }
        if (referenceLength != null) {
            obj.addProperty("referenceLength", referenceLength);
        }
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
     * @return The attack impact particle layer (first layer or null).
     */
    public TrailLayer getImpactParticle() {
        return impactParticles.isEmpty() ? null : impactParticles.get(0);
    }

    /**
     * @return The attack impact particle layers list.
     */
    public List<TrailLayer> getImpactParticles() {
        return impactParticles;
    }

    /**
     * @return The terrain slice particle layer (first layer or null).
     */
    public TrailLayer getTerrainSliceParticle() {
        return terrainSliceParticles.isEmpty() ? null : terrainSliceParticles.get(0);
    }

    /**
     * @return The terrain slice particle layers list.
     */
    public List<TrailLayer> getTerrainSliceParticles() {
        return terrainSliceParticles;
    }

    /**
     * @return The parry reaction particle layer (first layer or null).
     */
    public TrailLayer getParryParticle() {
        return parryParticles.isEmpty() ? null : parryParticles.get(0);
    }

    /**
     * @return The parry reaction particle layers list.
     */
    public List<TrailLayer> getParryParticles() {
        return parryParticles;
    }

    /**
     * @return The UV texture mapping mode for this trail.
     */
    public TrailUvMode getUvMode() {
        return uvMode != null ? uvMode : TrailUvMode.ARC_PROGRESS;
    }

    /**
     * @return The optional custom reference arc length in blocks, or null for default geometry.
     */
    public Float getReferenceLength() {
        return referenceLength;
    }

    /**
     * Parses a particle layer list from JSON, supporting singular objects, singular arrays, or plural arrays.
     */
    private static List<TrailLayer> parseLayerList(JsonObject obj, String singularKey, String pluralKey) {
        List<TrailLayer> list = new ArrayList<>();
        if (obj.has(pluralKey) && obj.get(pluralKey).isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray(pluralKey);
            for (JsonElement el : arr) {
                if (el.isJsonObject()) {
                    list.add(TrailLayer.fromJson(el.getAsJsonObject()));
                }
            }
        } else if (obj.has(singularKey)) {
            JsonElement el = obj.get(singularKey);
            if (el.isJsonArray()) {
                JsonArray arr = el.getAsJsonArray();
                for (JsonElement item : arr) {
                    if (item.isJsonObject()) {
                        list.add(TrailLayer.fromJson(item.getAsJsonObject()));
                    }
                }
            } else if (el.isJsonObject()) {
                list.add(TrailLayer.fromJson(el.getAsJsonObject()));
            }
        }
        return list;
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
                if (element.isJsonObject()) {
                    layers.add(TrailLayer.fromJson(element.getAsJsonObject()));
                }
            }
        }
        List<TrailLayer> thicknessLayers = new ArrayList<>();
        if (obj.has("thicknessLayers")) {
            JsonArray layersArray = obj.getAsJsonArray("thicknessLayers");
            for (JsonElement element : layersArray) {
                if (element.isJsonObject()) {
                    thicknessLayers.add(TrailLayer.fromJson(element.getAsJsonObject()));
                }
            }
        }
        List<TrailLayer> impactParticles = parseLayerList(obj, "impactParticle", "impactParticles");
        List<TrailLayer> terrainSliceParticles = parseLayerList(obj, "terrainSliceParticle", "terrainSliceParticles");
        List<TrailLayer> parryParticles = parseLayerList(obj, "parryParticle", "parryParticles");
        TrailUvMode uvMode = obj.has("uvMode") ? TrailUvMode.fromString(obj.get("uvMode").getAsString()) : TrailUvMode.ARC_PROGRESS;
        Float referenceLength = null;
        if (obj.has("referenceLength") && !obj.get("referenceLength").isJsonNull()) {
            referenceLength = obj.get("referenceLength").getAsFloat();
        } else if (obj.has("arcLength") && !obj.get("arcLength").isJsonNull()) {
            referenceLength = obj.get("arcLength").getAsFloat();
        }

        return new TrailDefinition(layers, thicknessLayers, impactParticles, terrainSliceParticles, parryParticles, uvMode, referenceLength);
    }
}
