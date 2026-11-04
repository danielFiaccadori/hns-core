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
}
