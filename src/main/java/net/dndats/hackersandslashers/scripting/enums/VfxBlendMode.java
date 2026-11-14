package net.dndats.hackersandslashers.scripting.enums;

import java.util.Locale;

/**
 * Supported GPU blend and shader pipeline modes shared across trails, envelopments,
 * world VFX entities, and player-attached Blockbench VFX models.
 */
public enum VfxBlendMode {
    TRANSLUCENT("translucent"),
    ADDITIVE("additive"),
    CORE_GLOW("core_glow"),
    DISTORTION("distortion");

    private final String id;

    VfxBlendMode(String id) {
        this.id = id;
    }

    /**
     * @return The canonical lowercase script identifier for this blend mode.
     */
    public String getId() {
        return this.id;
    }

    /**
     * @return True when this mode requests screen-space refraction / distortion rendering.
     */
    public boolean isDistortion() {
        return this == DISTORTION;
    }

    /**
     * @return True when this mode selects the intense emissive core-glow shader.
     */
    public boolean isCoreGlow() {
        return this == CORE_GLOW;
    }

    /**
     * @return True when this mode uses additive lightning blending.
     */
    public boolean isAdditive() {
        return this == ADDITIVE;
    }

    /**
     * Resolves a {@link VfxBlendMode} from script input, falling back to {@link #TRANSLUCENT}.
     *
     * @param raw Raw blend mode string (e.g. {@code "additive"}, {@code "core_glow"}, {@code "energy"}).
     * @return Resolved blend mode.
     */
    public static VfxBlendMode fromString(String raw) {
        return fromString(raw, TRANSLUCENT);
    }

    /**
     * Resolves a {@link VfxBlendMode} from script input using the provided fallback when null or blank.
     *
     * @param raw Raw blend mode string.
     * @param fallback Default blend mode when {@code raw} is null or unrecognized.
     * @return Resolved blend mode.
     */
    public static VfxBlendMode fromString(String raw, VfxBlendMode fallback) {
        VfxBlendMode safeFallback = fallback != null ? fallback : TRANSLUCENT;
        if (raw == null || raw.isBlank()) {
            return safeFallback;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "translucent" -> TRANSLUCENT;
            case "additive" -> ADDITIVE;
            case "core_glow", "coreglow", "energy" -> CORE_GLOW;
            case "distortion", "refraction" -> DISTORTION;
            default -> safeFallback;
        };
    }
}

