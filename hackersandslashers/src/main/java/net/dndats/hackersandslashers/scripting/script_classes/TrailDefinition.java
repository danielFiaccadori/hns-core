package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.util.ExtraCodecs;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@HnsObject(
        value = "weapon_vfx",
        directory = "scripts/weapon_vfx",
        capability = ScriptEventCapability.CLIENT_SIDE,
        syncOrder = 70
)
public class TrailDefinition extends WeaponVisualEffect {

    @HnsProperty(value = "layers", scope = PropertyScope.SETUP_ONLY)
    private List<TrailLayer> setupTrailLayers = new ArrayList<>();

    @HnsProperty(value = "envelopmentLayers", scope = PropertyScope.SETUP_ONLY)
    private List<TrailLayer> envelopmentLayers = List.of();
    private List<TrailLayer> thicknessLayers = List.of();
    private List<TrailLayer> impactParticles = List.of();
    private List<TrailLayer> terrainSliceParticles = List.of();

    public TrailDefinition() {
        super();
    }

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

    public TrailDefinition(
            List<TrailLayer> layers,
            List<TrailLayer> thicknessLayers,
            List<TrailLayer> impactParticles,
            List<TrailLayer> terrainSliceParticles
    ) {
        this(layers, List.of(), thicknessLayers, impactParticles, terrainSliceParticles, TrailUvMode.ARC_PROGRESS, null);
    }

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
            JsonArray arr = new JsonArray();
            for (TrailLayer l : impactParticles) arr.add(l.toJson());
            obj.add("impactParticles", arr);
        }
        if (terrainSliceParticles != null && !terrainSliceParticles.isEmpty()) {
            JsonArray arr = new JsonArray();
            for (TrailLayer l : terrainSliceParticles) arr.add(l.toJson());
            obj.add("terrainSliceParticles", arr);
        }
        if (uvMode != null) {
            obj.addProperty("uvMode", uvMode.name().toLowerCase(Locale.ROOT));
        }
        if (referenceLength != null) {
            obj.addProperty("referenceLength", referenceLength);
        }
        return obj;
    }

    public List<TrailLayer> getEnvelopmentLayers() {
        return Collections.unmodifiableList(envelopmentLayers);
    }

    public List<TrailLayer> getEffectiveEnvelopmentLayers() {
        return !envelopmentLayers.isEmpty() ? getEnvelopmentLayers() : getLayers();
    }

    public List<TrailLayer> getThicknessLayers() {
        return thicknessLayers;
    }

    public TrailLayer getImpactParticle() {
        return impactParticles.isEmpty() ? null : impactParticles.get(0);
    }

    public List<TrailLayer> getImpactParticles() {
        return impactParticles;
    }

    public TrailLayer getTerrainSliceParticle() {
        return terrainSliceParticles.isEmpty() ? null : terrainSliceParticles.get(0);
    }

    public List<TrailLayer> getTerrainSliceParticles() {
        return terrainSliceParticles;
    }

    @Override
    public Float getReferenceLength() {
        return referenceLength;
    }

    @Override
    public TrailUvMode getUvMode() {
        return uvMode;
    }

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
    private void bindAndValidateLayers(@Nullable JsonObject obj) {
        JsonObject setup = (obj != null && obj.has("setup") && obj.get("setup").isJsonObject())
                ? obj.getAsJsonObject("setup")
                : null;
        boolean hasLayersKey = setup != null && setup.has("layers") && setup.get("layers").isJsonArray();
        boolean hasEnvKey = setup != null && setup.has("envelopmentLayers") && setup.get("envelopmentLayers").isJsonArray();

        if (!hasLayersKey && !hasEnvKey) {
            throw new IllegalArgumentException(
                    "Missing required setup array 'layers' or 'envelopmentLayers' in weapon_vfx."
            );
        }

        this.layers = this.setupTrailLayers != null ? new ArrayList<>(this.setupTrailLayers) : new ArrayList<>();
        this.envelopmentLayers = this.envelopmentLayers != null ? List.copyOf(this.envelopmentLayers) : List.of();
    }

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.CLIENT_SIDE;
    }
}
