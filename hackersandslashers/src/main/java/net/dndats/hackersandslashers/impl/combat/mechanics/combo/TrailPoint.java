package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import org.joml.Vector3f;

public record TrailPoint(Vector3f base, Vector3f tip, long timestamp, Vector3f entityOrigin, float entityYaw, float arcDistance, float alpha) {

    public TrailPoint(Vector3f base, Vector3f tip, long timestamp, Vector3f entityOrigin, float entityYaw, float arcDistance) {
        this(base, tip, timestamp, entityOrigin, entityYaw, arcDistance, 1.0f);
    }

    public TrailPoint(Vector3f base, Vector3f tip, long timestamp) {
        this(base, tip, timestamp, null, 0.0f, 0.0f, 1.0f);
    }

    public TrailPoint(Vector3f base, Vector3f tip, long timestamp, Vector3f entityOrigin, float entityYaw) {
        this(base, tip, timestamp, entityOrigin, entityYaw, 0.0f, 1.0f);
    }
}
