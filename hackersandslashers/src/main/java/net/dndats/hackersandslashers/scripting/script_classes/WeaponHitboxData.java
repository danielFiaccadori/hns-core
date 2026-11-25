package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Optional override data for weapon hitbox and trail positioning.
 * All fields are nullable — when absent, the system falls back to
 * the heuristic analyzer ({@link net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache}).
 *
 * <p><b>JSON Example (manual override):</b></p>
 * <pre>
 * "hitboxData": {
 *     "hitboxStart": [0.0, 0.0, 0.0],
 *     "hitboxEnd": [0.0, 1.5, 0.0],
 *     "visuals": {
 *         "trailStart": [0.0, 0.3, 0.0],
 *         "trailEnd": [0.0, 1.1, 0.0]
 *     }
 * }
 * </pre>
 */
public class WeaponHitboxData {

    /** Hitbox mesh start point override (model-space). Null = use full weapon bottom (heuristic). */
    public List<Float> hitboxStart;

    /** Hitbox mesh end point override (model-space). Null = use full weapon tip (heuristic). */
    public List<Float> hitboxEnd;

    /** Nested trail visual data. Null = use heuristic blade detection for trail. */
    public TrailVisualData visuals;

    /** Multiplier to extend the visual trail length and the physical hitbox reach. */
    public Float rangeMultiplier = null;

    /** Custom radius for the hitbox capsule (in blocks). Null = use default (0.3f). */
    public Float hitboxRadius = null;

    /**
     * Returns the hitbox start position, or null if not overridden.
     */
    public Vector3f getHitboxStart() {
        return listToVectorOrNull(hitboxStart);
    }

    /**
     * Returns the hitbox end position, or null if not overridden.
     */
    public Vector3f getHitboxEnd() {
        return listToVectorOrNull(hitboxEnd);
    }

    /**
     * Returns the trail start position, or null if not overridden.
     */
    public Vector3f getTrailStart() {
        if (visuals == null) return null;
        return listToVectorOrNull(visuals.trailStart);
    }

    /**
     * Returns the trail end position, or null if not overridden.
     */
    public Vector3f getTrailEnd() {
        if (visuals == null) return null;
        return listToVectorOrNull(visuals.trailEnd);
    }
    
    public Vector3f getTrailRotation() {
        if (visuals == null) return new Vector3f(0, 0, 0);
        return visuals.getTrailRotation();
    }

    public Float getTrailThickness() {
        if (visuals == null) return null;
        return visuals.trailThickness;
    }

    /**
     * Backward compatibility removed for trailParticle here.
     */

    private Vector3f listToVectorOrNull(List<Float> list) {
        if (list == null || list.size() < 3) {
            return null;
        }
        return new Vector3f(list.get(0), list.get(1), list.get(2));
    }

    // --- JSON Parsing ---

    public static WeaponHitboxData fromJson(JsonObject obj) {
        WeaponHitboxData data = new WeaponHitboxData();

        if (obj.has("hitboxStart")) {
            data.hitboxStart = jsonArrayToFloatList(obj.getAsJsonArray("hitboxStart"));
        }

        if (obj.has("hitboxEnd")) {
            data.hitboxEnd = jsonArrayToFloatList(obj.getAsJsonArray("hitboxEnd"));
        }

        if (obj.has("visuals")) {
            data.visuals = TrailVisualData.fromJson(obj.getAsJsonObject("visuals"));
        }

        // Backward compatibility: if the JSON has trailStart/trailEnd at root level
        // (old WeaponVisualData format), treat them as trail data
        if (data.visuals == null && (obj.has("trailStart") || obj.has("trailEnd"))) {
            data.visuals = new TrailVisualData();
            if (obj.has("trailStart")) {
                data.visuals.trailStart = jsonArrayToFloatList(obj.getAsJsonArray("trailStart"));
            }
            if (obj.has("trailEnd")) {
                data.visuals.trailEnd = jsonArrayToFloatList(obj.getAsJsonArray("trailEnd"));
            }
            if (obj.has("trailRotation")) {
                data.visuals.trailRotation = jsonArrayToFloatList(obj.getAsJsonArray("trailRotation"));
            }
            if (obj.has("trailThickness")) {
                data.visuals.trailThickness = obj.get("trailThickness").getAsFloat();
            }
        }

        if (obj.has("rangeMultiplier")) {
            data.rangeMultiplier = obj.get("rangeMultiplier").getAsFloat();
        }

        if (obj.has("hitboxRadius")) {
            data.hitboxRadius = obj.get("hitboxRadius").getAsFloat();
        }

        return data;
    }

    /**
     * Creates a WeaponHitboxData from an old-format "visuals" JSON block
     * that only contained trailStart/trailEnd. Used for backward compatibility.
     */
    public static WeaponHitboxData fromLegacyVisualsJson(JsonObject obj) {
        return fromJson(obj);
    }

    private static List<Float> jsonArrayToFloatList(JsonArray array) {
        List<Float> list = new ArrayList<>();
        for (JsonElement element : array) {
            list.add(element.getAsFloat());
        }
        return list;
    }

    // --- Inner class ---

    /**
     * Trail visual data — defines where the trail effect starts and ends on the weapon model.
     * Only covers the blade portion, not the full weapon.
     */
    public static class TrailVisualData {
        public List<Float> trailStart;
        public List<Float> trailEnd;
        public List<Float> trailRotation;
        public Float trailThickness;

        public static TrailVisualData fromJson(JsonObject obj) {
            TrailVisualData data = new TrailVisualData();
            if (obj.has("trailStart")) {
                data.trailStart = jsonArrayToFloatList(obj.getAsJsonArray("trailStart"));
            }
            if (obj.has("trailEnd")) {
                data.trailEnd = jsonArrayToFloatList(obj.getAsJsonArray("trailEnd"));
            }
            if (obj.has("trailRotation")) {
                data.trailRotation = jsonArrayToFloatList(obj.getAsJsonArray("trailRotation"));
            }
            if (obj.has("trailThickness")) {
                data.trailThickness = obj.get("trailThickness").getAsFloat();
            }
            return data;
        }

        private static List<Float> jsonArrayToFloatList(JsonArray array) {
            List<Float> list = new ArrayList<>();
            for (JsonElement element : array) {
                list.add(element.getAsFloat());
            }
            return list;
        }
        
        public Vector3f getTrailRotation() {
            if (trailRotation == null || trailRotation.size() < 3) return new Vector3f(0, 0, 0);
            return new Vector3f(trailRotation.get(0), trailRotation.get(1), trailRotation.get(2));
        }
    }
}
