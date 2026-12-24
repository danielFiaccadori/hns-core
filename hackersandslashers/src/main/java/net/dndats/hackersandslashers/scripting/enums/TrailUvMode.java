package net.dndats.hackersandslashers.scripting.enums;

import java.util.Locale;

public enum TrailUvMode {
    ARC_PROGRESS,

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
