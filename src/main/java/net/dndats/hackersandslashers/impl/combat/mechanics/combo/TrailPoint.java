package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import org.joml.Vector3f;

/**
 * Data record storing the spatial positions of a weapon trail blade segment at a specific timestamp,
 * along with the attacking entity's origin and horizontal yaw for air resistance calculations.
 *
 * @param base 3D world position of the blade base.
 * @param tip 3D world position of the blade tip.
 * @param timestamp Time in milliseconds when this point was recorded.
 * @param entityOrigin 3D world position of the entity when this point was recorded.
 * @param entityYaw Horizontal yaw rotation in degrees of the entity when this point was recorded.
 */
public record TrailPoint(Vector3f base, Vector3f tip, long timestamp, Vector3f entityOrigin, float entityYaw) {

    /**
     * Backwards-compatible constructor without entity transform data.
     *
     * @param base 3D world position of the blade base.
     * @param tip 3D world position of the blade tip.
     * @param timestamp Time in milliseconds when this point was recorded.
     */
    public TrailPoint(Vector3f base, Vector3f tip, long timestamp) {
        this(base, tip, timestamp, null, 0.0f);
    }
}
