package net.dndats.hackersandslashers.scripting.enums;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public enum ResourceHudType {
    BAR,
    PILLS,
    NONE;

    public static ResourceHudType fromString(@Nullable String raw, ResourceHudType fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        return switch (norm) {
            case "bar", "horizontal_bar" -> BAR;
            case "pills", "pill", "default_energy_bar" -> PILLS;
            case "none", "hidden", "disabled", "off" -> NONE;
            default -> fallback;
        };
    }
}
