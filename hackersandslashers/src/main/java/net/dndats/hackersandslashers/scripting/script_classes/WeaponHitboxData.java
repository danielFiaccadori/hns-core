package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import org.joml.Vector3f;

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
    @HnsProperty("hitboxStart")
    public List<Float> hitboxStart;

    /** Hitbox mesh end point override (model-space). Null = use full weapon tip (heuristic). */
    @HnsProperty("hitboxEnd")
    public List<Float> hitboxEnd;

    /** Nested trail visual data. Null = use heuristic blade detection for trail. */
    @HnsComponent("visuals")
    public TrailVisualData visuals;

    /** Multiplier to extend the visual trail length and the physical hitbox reach. */
    @HnsProperty("rangeMultiplier")
    public Float rangeMultiplier = null;

    /** Custom radius for the hitbox capsule (in blocks). Null = use default (0.3f). */
    @HnsProperty("hitboxRadius")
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

    public WeaponHitboxData mergeWith(WeaponHitboxData fallback) {
        if (fallback == null) {
            return this;
        }
        WeaponHitboxData merged = new WeaponHitboxData();
        merged.hitboxStart = this.hitboxStart != null ? this.hitboxStart : fallback.hitboxStart;
        merged.hitboxEnd = this.hitboxEnd != null ? this.hitboxEnd : fallback.hitboxEnd;
        merged.rangeMultiplier = this.rangeMultiplier != null ? this.rangeMultiplier : fallback.rangeMultiplier;
        merged.hitboxRadius = this.hitboxRadius != null ? this.hitboxRadius : fallback.hitboxRadius;
        if (this.visuals != null && fallback.visuals != null) {
            merged.visuals = this.visuals.mergeWith(fallback.visuals);
        } else {
            merged.visuals = this.visuals != null ? this.visuals : fallback.visuals;
        }
        return merged;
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

    // --- Inner class ---

    /**
     * Trail visual data — defines where the trail effect starts and ends on the weapon model.
     * Only covers the blade portion, not the full weapon.
     */
    public static class TrailVisualData {
        @HnsProperty("trailStart")
        public List<Float> trailStart;
        @HnsProperty("trailEnd")
        public List<Float> trailEnd;
        @HnsProperty("trailRotation")
        public List<Float> trailRotation;
        @HnsProperty("trailThickness")
        public Float trailThickness;

        public Vector3f getTrailRotation() {
            if (trailRotation == null || trailRotation.size() < 3) return new Vector3f(0, 0, 0);
            return new Vector3f(trailRotation.get(0), trailRotation.get(1), trailRotation.get(2));
        }

        public TrailVisualData mergeWith(TrailVisualData fallback) {
            if (fallback == null) {
                return this;
            }
            TrailVisualData merged = new TrailVisualData();
            merged.trailStart = this.trailStart != null ? this.trailStart : fallback.trailStart;
            merged.trailEnd = this.trailEnd != null ? this.trailEnd : fallback.trailEnd;
            merged.trailRotation = this.trailRotation != null ? this.trailRotation : fallback.trailRotation;
            merged.trailThickness = this.trailThickness != null ? this.trailThickness : fallback.trailThickness;
            return merged;
        }
    }
}
