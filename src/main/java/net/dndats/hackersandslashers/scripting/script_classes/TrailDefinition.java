package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import net.minecraft.util.ExtraCodecs;

import net.dndats.hackersandslashers.scripting.components.SetupValidator;
import net.dndats.hackersandslashers.scripting.components.TrailExtrasComponent;
import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Definition of a weapon trail configuration loaded from datapacks.
 * Extends {@link WeaponVisualEffect} to share visual layer structures with weapon envelopments.
 */
public class TrailDefinition extends WeaponVisualEffect {
    private final List<TrailLayer> thicknessLayers;
    private final List<TrailLayer> impactParticles;
    private final List<TrailLayer> terrainSliceParticles;
    private final List<TrailLayer> parryParticles;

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
        super(layers, uvMode, referenceLength);
        this.thicknessLayers = thicknessLayers != null ? thicknessLayers : List.of();
        this.impactParticles = impactParticles != null ? impactParticles : List.of();
        this.terrainSliceParticles = terrainSliceParticles != null ? terrainSliceParticles : List.of();
        this.parryParticles = parryParticles != null ? parryParticles : List.of();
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
        JsonObject setup = new JsonObject();
        JsonArray layersArr = new JsonArray();
        if (layers != null) {
            for (TrailLayer l : layers) {
                layersArr.add(l.toJson());
            }
        }
        setup.add("layers", layersArr);
        obj.add("setup", setup);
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
     * @return The reference arc length (in meters) for calculating UV segment counts, or null if unconfigured.
     */
    @Override
    public Float getReferenceLength() {
        return referenceLength;
    }

    /**
     * @return The texture coordinate mapping mode across the trail ribbon.
     */
    @Override
    public TrailUvMode getUvMode() {
        return uvMode;
    }

    public static TrailDefinition fromJson(JsonObject obj) {
        JsonObject setup = SetupValidator.requireSetupBlock(obj, "trail");
        JsonArray layersArray = SetupValidator.requireArray(setup, "layers", "trail");

        List<TrailLayer> layers = new ArrayList<>();
        for (JsonElement element : layersArray) {
            if (element.isJsonObject()) {
                layers.add(TrailLayer.fromJson(element.getAsJsonObject()));
            }
        }

        TrailExtrasComponent extras = TrailExtrasComponent.fromRootJson(obj);
        TrailDefinition trail = new TrailDefinition(
                layers,
                extras.getThicknessLayers(),
                extras.getImpactParticles(),
                extras.getTerrainSliceParticles(),
                extras.getParryParticles(),
                extras.getUvMode(),
                extras.getReferenceLength()
        );
        trail.populateLooseComponents(obj);
        trail.parseEventsFromJson(obj);
        return trail;
    }
}
