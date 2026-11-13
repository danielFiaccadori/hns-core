package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Component holding optional visual extensions for a {@link TrailDefinition}
 * (thickness layers, impact/terrain/parry particles, UV mapping mode, and reference arc length).
 */
public class TrailExtrasComponent implements ScriptComponent {

    private final List<TrailLayer> thicknessLayers;
    private final List<TrailLayer> impactParticles;
    private final List<TrailLayer> terrainSliceParticles;
    private final List<TrailLayer> parryParticles;
    private final TrailUvMode uvMode;
    private final Float referenceLength;

    public TrailExtrasComponent(
            List<TrailLayer> thicknessLayers,
            List<TrailLayer> impactParticles,
            List<TrailLayer> terrainSliceParticles,
            List<TrailLayer> parryParticles,
            TrailUvMode uvMode,
            Float referenceLength
    ) {
        this.thicknessLayers = thicknessLayers != null ? new ArrayList<>(thicknessLayers) : new ArrayList<>();
        this.impactParticles = impactParticles != null ? new ArrayList<>(impactParticles) : new ArrayList<>();
        this.terrainSliceParticles = terrainSliceParticles != null ? new ArrayList<>(terrainSliceParticles) : new ArrayList<>();
        this.parryParticles = parryParticles != null ? new ArrayList<>(parryParticles) : new ArrayList<>();
        this.uvMode = uvMode != null ? uvMode : TrailUvMode.ARC_PROGRESS;
        this.referenceLength = referenceLength;
    }

    @Override
    public String getComponentId() {
        return "trail_extras";
    }

    public List<TrailLayer> getThicknessLayers() {
        return this.thicknessLayers;
    }

    public List<TrailLayer> getImpactParticles() {
        return this.impactParticles;
    }

    public List<TrailLayer> getTerrainSliceParticles() {
        return this.terrainSliceParticles;
    }

    public List<TrailLayer> getParryParticles() {
        return this.parryParticles;
    }

    public TrailUvMode getUvMode() {
        return this.uvMode;
    }

    public Float getReferenceLength() {
        return this.referenceLength;
    }

    /**
     * Parses loose trail visual extras from a {@link TrailDefinition} root JSON object.
     *
     * @param rootJson The root JSON object.
     * @return The parsed component.
     */
    public static TrailExtrasComponent fromRootJson(JsonObject rootJson) {
        List<TrailLayer> thicknessLayers = parseArrayLayers(rootJson, "thicknessLayers");
        List<TrailLayer> impactParticles = parseLayerList(rootJson, "impactParticle", "impactParticles");
        List<TrailLayer> terrainSliceParticles = parseLayerList(rootJson, "terrainSliceParticle", "terrainSliceParticles");
        List<TrailLayer> parryParticles = parseLayerList(rootJson, "parryParticle", "parryParticles");
        TrailUvMode uvMode = rootJson.has("uvMode") && !rootJson.get("uvMode").isJsonNull()
                ? TrailUvMode.fromString(rootJson.get("uvMode").getAsString())
                : TrailUvMode.ARC_PROGRESS;

        Float referenceLength = null;
        if (rootJson.has("referenceLength") && !rootJson.get("referenceLength").isJsonNull()) {
            referenceLength = rootJson.get("referenceLength").getAsFloat();
        } else if (rootJson.has("arcLength") && !rootJson.get("arcLength").isJsonNull()) {
            referenceLength = rootJson.get("arcLength").getAsFloat();
        }

        return new TrailExtrasComponent(
                thicknessLayers, impactParticles, terrainSliceParticles, parryParticles, uvMode, referenceLength
        );
    }

    private static List<TrailLayer> parseArrayLayers(JsonObject obj, String key) {
        List<TrailLayer> list = new ArrayList<>();
        if (obj.has(key) && obj.get(key).isJsonArray()) {
            for (JsonElement element : obj.getAsJsonArray(key)) {
                if (element.isJsonObject()) {
                    list.add(TrailLayer.fromJson(element.getAsJsonObject()));
                }
            }
        }
        return list;
    }

    private static List<TrailLayer> parseLayerList(JsonObject obj, String singleKey, String multiKey) {
        List<TrailLayer> list = new ArrayList<>();
        addLayersFromKey(obj, singleKey, list);
        addLayersFromKey(obj, multiKey, list);
        return list;
    }

    private static void addLayersFromKey(JsonObject obj, String key, List<TrailLayer> target) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return;
        }
        JsonElement el = obj.get(key);
        if (el.isJsonObject()) {
            target.add(TrailLayer.fromJson(el.getAsJsonObject()));
        } else if (el.isJsonArray()) {
            for (JsonElement item : el.getAsJsonArray()) {
                if (item.isJsonObject()) {
                    target.add(TrailLayer.fromJson(item.getAsJsonObject()));
                }
            }
        }
    }
}
