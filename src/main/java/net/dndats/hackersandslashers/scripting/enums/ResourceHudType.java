package net.dndats.hackersandslashers.scripting.enums;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Built-in visual archetypes supported by the data-driven resource HUD renderer.
 * Textures remain fixed in mod assets (or Resource Packs); scripts control archetype, geometry, and tint color.
 */
public enum ResourceHudType {
    /** Fixed-width horizontal segmented bar (1..10 segments directly, or 10 fixed segments with proportional fill above 10). */
    BAR,
    /** Modular chevron pills composed of N pills with M internal segments each. */
    PILLS,
    /** No standalone resource bar rendered on the HUD. */
    NONE;

    /**
     * Parses a HUD archetype identifier case-insensitively with a caller-supplied fallback.
     */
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
