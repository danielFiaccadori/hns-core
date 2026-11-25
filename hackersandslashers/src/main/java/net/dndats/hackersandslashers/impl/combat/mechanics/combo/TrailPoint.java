package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import org.joml.Vector3f;

/**
 * Data record storing the spatial positions of a weapon trail blade segment at a specific timestamp,
 * along with the attacking entity's origin, horizontal yaw for air resistance calculations,
 * cumulative arc distance from the start of the swing, and an opacity multiplier.
 *
 * @param base 3D world position of the blade base.
 * @param tip 3D world position of the blade tip.
 * @param timestamp Time in milliseconds when this point was recorded.
 * @param entityOrigin 3D world position of the entity when this point was recorded.
 * @param entityYaw Horizontal yaw rotation in degrees of the entity when this point was recorded.
 * @param arcDistance Cumulative distance along the attack swing trajectory in meters.
 * @param alpha Opacity multiplier [0.0, 1.0] for dynamic velocity-driven motion trails.
 */
public record TrailPoint(Vector3f base, Vector3f tip, long timestamp, Vector3f entityOrigin, float entityYaw, float arcDistance, float alpha) {

    /**
     * Backwards-compatible constructor defaulting alpha to 1.0 (fully opaque).
     */
    public TrailPoint(Vector3f base, Vector3f tip, long timestamp, Vector3f entityOrigin, float entityYaw, float arcDistance) {
        this(base, tip, timestamp, entityOrigin, entityYaw, arcDistance, 1.0f);
    }

    /**
     * Backwards-compatible constructor without entity transform data and arc distance.
     */
    public TrailPoint(Vector3f base, Vector3f tip, long timestamp) {
        this(base, tip, timestamp, null, 0.0f, 0.0f, 1.0f);
    }

    /**
     * Backwards-compatible constructor without arc distance.
     */
    public TrailPoint(Vector3f base, Vector3f tip, long timestamp, Vector3f entityOrigin, float entityYaw) {
        this(base, tip, timestamp, entityOrigin, entityYaw, 0.0f, 1.0f);
    }
}
