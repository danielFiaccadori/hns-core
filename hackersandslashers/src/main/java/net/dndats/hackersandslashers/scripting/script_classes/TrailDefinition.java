package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.util.ExtraCodecs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Unified definition of a weapon visual effect ({@code weapon_vfx}) loaded from datapacks.
 * Supports swing ribbon trails, blade coating envelopments, thickness layers, and impact/terrain particles.
 * Extends {@link WeaponVisualEffect} / {@link VisualEffectDefinition}.
 */
@HnsObject(
        value = "weapon_vfx",
        directory = "scripts/weapon_vfx",
        capability = ScriptEventCapability.VISUAL_ONLY,
        syncOrder = 70,
        requireSetupBlock = true,
        requireSetupId = false
)
public class TrailDefinition extends WeaponVisualEffect {

    private List<TrailLayer> envelopmentLayers = List.of();
    private List<TrailLayer> thicknessLayers = List.of();
    private List<TrailLayer> impactParticles = List.of();
    private List<TrailLayer> terrainSliceParticles = List.of();

    public TrailDefinition() {
        super();
    }

    /**
     * Convenience constructor with single particle layers.
     */
    public TrailDefinition(
            List<TrailLayer> layers,
            List<TrailLayer> thicknessLayers,
            TrailLayer impactParticle,
            TrailLayer terrainSliceParticle
    ) {
        this(layers, thicknessLayers,
                impactParticle != null ? List.of(impactParticle) : List.of(),
                terrainSliceParticle != null ? List.of(terrainSliceParticle) : List.of());
    }

    /**
     * Convenience constructor with particle lists and default UV mapping.
     */
    public TrailDefinition(
            List<TrailLayer> layers,
            List<TrailLayer> thicknessLayers,
            List<TrailLayer> impactParticles,
            List<TrailLayer> terrainSliceParticles
    ) {
        this(layers, List.of(), thicknessLayers, impactParticles, terrainSliceParticles, TrailUvMode.ARC_PROGRESS, null);
    }

    /**
     * Constructs a trail definition including multi-layered particle effects, UV mode, and reference arc length.
     */
    public TrailDefinition(
            List<TrailLayer> layers,
            List<TrailLayer> thicknessLayers,
            List<TrailLayer> impactParticles,
            List<TrailLayer> terrainSliceParticles,
            TrailUvMode uvMode,
            Float referenceLength
    ) {
        this(layers, List.of(), thicknessLayers, impactParticles, terrainSliceParticles, uvMode, referenceLength);
    }

    /**
     * Constructs a unified weapon VFX definition including swing trail layers and blade envelopment coating layers.
     */
    public TrailDefinition(
            List<TrailLayer> layers,
            List<TrailLayer> envelopmentLayers,
            List<TrailLayer> thicknessLayers,
            List<TrailLayer> impactParticles,
            List<TrailLayer> terrainSliceParticles,
            TrailUvMode uvMode,
            Float referenceLength
    ) {
        super(layers, uvMode, referenceLength);
        this.envelopmentLayers = envelopmentLayers != null ? List.copyOf(envelopmentLayers) : List.of();
        this.thicknessLayers = thicknessLayers != null ? thicknessLayers : List.of();
        this.impactParticles = impactParticles != null ? impactParticles : List.of();
        this.terrainSliceParticles = terrainSliceParticles != null ? terrainSliceParticles : List.of();
    }

    public static final Codec<TrailDefinition> CODEC = ExtraCodecs.JSON.xmap(
            jsonElement -> HnsObjectSchema.of(TrailDefinition.class).fromJson(jsonElement.getAsJsonObject()),
            TrailDefinition::toJson
    );

    /**
     * Serializes this weapon VFX definition to JSON.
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

        if (envelopmentLayers != null && !envelopmentLayers.isEmpty()) {
            JsonArray envArr = new JsonArray();
            for (TrailLayer l : envelopmentLayers) {
                envArr.add(l.toJson());
            }
            setup.add("envelopmentLayers", envArr);
        }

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
        if (uvMode != null) {
            obj.addProperty("uvMode", uvMode.name().toLowerCase(Locale.ROOT));
        }
        if (referenceLength != null) {
            obj.addProperty("referenceLength", referenceLength);
        }
        return obj;
    }

    /**
     * Returns explicit blade coating/envelopment layers declared on this {@code weapon_vfx}.
     *
     * @return Unmodifiable list of envelopment layers.
     */
    public List<TrailLayer> getEnvelopmentLayers() {
        return Collections.unmodifiableList(envelopmentLayers);
    }

    /**
     * Returns the layers to render when applying this {@code weapon_vfx} as a weapon envelopment:
     * prefers explicit {@code envelopmentLayers} when configured, otherwise falls back to {@code layers}.
     *
     * @return Unmodifiable list of effective envelopment layers.
     */
    public List<TrailLayer> getEffectiveEnvelopmentLayers() {
        return !envelopmentLayers.isEmpty() ? getEnvelopmentLayers() : getLayers();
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

    /**
     * Applies optional {@link net.dndats.hackersandslashers.scripting.components.TrailExtrasComponent} properties onto this definition.
     */
    public void applyExtras(
            List<TrailLayer> thicknessLayers,
            List<TrailLayer> impactParticles,
            List<TrailLayer> terrainSliceParticles,
            TrailUvMode uvMode,
            Float referenceLength
    ) {
        this.thicknessLayers = thicknessLayers != null ? thicknessLayers : List.of();
        this.impactParticles = impactParticles != null ? impactParticles : List.of();
        this.terrainSliceParticles = terrainSliceParticles != null ? terrainSliceParticles : List.of();
        this.uvMode = uvMode != null ? uvMode : TrailUvMode.ARC_PROGRESS;
        this.referenceLength = referenceLength;
    }

    @HnsPostLoad
    private void bindAndValidateLayers(JsonObject obj) {
        if (obj == null) {
            return;
        }
        JsonObject setup = obj.has("setup") && obj.get("setup").isJsonObject()
                ? obj.getAsJsonObject("setup")
                : new JsonObject();
        boolean hasTrailLayers = setup.has("layers") && setup.get("layers").isJsonArray();
        boolean hasSetupEnvLayers = setup.has("envelopmentLayers") && setup.get("envelopmentLayers").isJsonArray();
        boolean hasRootEnvLayers = obj.has("envelopmentLayers") && obj.get("envelopmentLayers").isJsonArray();

        if (!hasTrailLayers && !hasSetupEnvLayers && !hasRootEnvLayers) {
            throw new IllegalArgumentException(
                    "Missing required setup array 'layers' or 'envelopmentLayers' in weapon_vfx."
            );
        }

        this.layers = hasTrailLayers ? parseLayerArray(setup.getAsJsonArray("layers")) : new ArrayList<>();
        this.envelopmentLayers = hasSetupEnvLayers
                ? List.copyOf(parseLayerArray(setup.getAsJsonArray("envelopmentLayers")))
                : (hasRootEnvLayers ? List.copyOf(parseLayerArray(obj.getAsJsonArray("envelopmentLayers"))) : List.of());
    }

    private static List<TrailLayer> parseLayerArray(JsonArray array) {
        List<TrailLayer> result = new ArrayList<>();
        HnsComponentSchema<TrailLayer> layerSchema = HnsComponentSchema.of(TrailLayer.class);
        for (JsonElement element : array) {
            if (element != null && element.isJsonObject()) {
                result.add(layerSchema.instantiateAndPopulate(element.getAsJsonObject(), null));
            }
        }
        return result;
    }

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.VISUAL_ONLY;
    }
}
