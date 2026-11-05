package net.dndats.hackersandslashers.scripting.enums;

import java.util.Locale;

public enum HitType {
    SLASH(3.0, 1.0, 1.5, 1.0),
    THRUST(0.5, 0.5, 3.0, 2.0),
    SMASH(0.7, 0.7, 2.0, 1.5),
    SLAM(0.7, 0.7, 2.0, 1.5),
    BLUNT(0.7, 0.7, 2.0, 1.5),
    ON_HIT(0, 0, 0, 0),
    NONE(0, 0, 0, 0);

    public final double width;
    public final double height;
    public final double depth;
    public final double forwardOffset;

    HitType(double width, double height, double depth, double forwardOffset) {
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.forwardOffset = forwardOffset;
    }

    public static HitType fromString(String hitTypeStr) {
        if (hitTypeStr == null) return SLASH;
        try {
            return valueOf(hitTypeStr.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return SLASH;
        }
    }

    /**
     * Intelligently infers an appropriate hitbox HitType from an animation/move ID string.
     * Serves as an engine fallback when a combo step or datapack omits explicit hitType configuration.
     *
     * @param moveId The animation or move resource identifier.
     * @return The inferred HitType enum value, defaulting to SLASH.
     */
    public static HitType inferFromMoveId(String moveId) {
        if (moveId == null) return SLASH;
        String lower = moveId.toLowerCase(Locale.ROOT);
        if (lower.contains("thrust") || lower.contains("stab") || lower.contains("pierce")) {
            return THRUST;
        }
        if (lower.contains("slam")) {
            return SLAM;
        }
        if (lower.contains("smash")) {
            return SMASH;
        }
        if (lower.contains("bash") || lower.contains("blunt")) {
            return BLUNT;
        }
        if (lower.contains("fist") || lower.contains("punch") || lower.contains("shield") || lower.contains("kick") || lower.contains("jab")) {
            return ON_HIT;
        }
        return SLASH;
    }
}
