package net.dndats.hackersandslashers.datapacks.enums;

import java.util.Locale;

/**
 * UV texture mapping modes for weapon trails.
 */
public enum TrailUvMode {
    /**
     * The texture is anchored across the entire attack arc in world space.
     * The blade reveals the texture as it sweeps from start (U=0) to finish (U=1).
     */
    ARC_PROGRESS,

    /**
     * The head of the texture (U=1) is anchored directly to the cutting blade,
     * with a fixed spatial reference scale extending backwards into the trail.
     */
    BLADE_RELATIVE;

    public static TrailUvMode fromString(String str) {
        if (str == null) return ARC_PROGRESS;
        try {
            return valueOf(str.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            if ("arc".equalsIgnoreCase(str) || "arc_fixed".equalsIgnoreCase(str)) return ARC_PROGRESS;
            if ("blade".equalsIgnoreCase(str) || "blade_anchored".equalsIgnoreCase(str) || "fixed_scale".equalsIgnoreCase(str)) return BLADE_RELATIVE;
            return ARC_PROGRESS;
        }
    }
}
