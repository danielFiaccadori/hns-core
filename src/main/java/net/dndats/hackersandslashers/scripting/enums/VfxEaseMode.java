package net.dndats.hackersandslashers.scripting.enums;

import java.util.Locale;

/**
 * Polymorphic lifetime easing curves shared across trails, particles, world VFX entities,
 * and player-attached Blockbench VFX models.
 */
public enum VfxEaseMode {

    NONE("none") {
        @Override
        public float computeAlpha(float progress) {
            return 1.0f;
        }
    },

    LINEAR("linear") {
        @Override
        public float computeAlpha(float progress) {
            return 1.0f - clamp01(progress);
        }
    },

    FADE("fade") {
        @Override
        public float computeAlpha(float progress) {
            float p = clamp01(progress);
            return 1.0f - (p * p);
        }
    },

    SHRINK_AND_FADE("shrink_and_fade") {
        @Override
        public float computeAlpha(float progress) {
            float p = clamp01(progress);
            return 1.0f - (p * p);
        }

        @Override
        public float computeScaleMultiplier(float progress) {
            return 1.0f - (clamp01(progress) * 0.5f);
        }

        @Override
        public float computeRibbonTaper(float progress) {
            return clamp01(progress) * 0.9f;
        }
    },

    FADE_AND_SHRINK("fadeAndShrink") {
        @Override
        public float computeAlpha(float progress) {
            float p = clamp01(progress);
            return 1.0f - (p * p);
        }

        @Override
        public float computeScaleMultiplier(float progress) {
            return 1.0f - clamp01(progress);
        }

        @Override
        public float computeRibbonTaper(float progress) {
            return clamp01(progress) * 0.9f;
        }
    },

    FADE_AND_GROW("fadeAndGrow") {
        @Override
        public float computeAlpha(float progress) {
            float p = clamp01(progress);
            return 1.0f - (p * p);
        }

        @Override
        public float computeScaleMultiplier(float progress) {
            return 0.5f + (clamp01(progress) * 1.5f);
        }

        @Override
        public float computeRibbonTaper(float progress) {
            return -clamp01(progress) * 0.5f;
        }
    },

    MOMENTUM_FADE("momentum_fade") {
        @Override
        public float computeAlpha(float progress) {
            float p = clamp01(progress);
            return 1.0f - (p * p);
        }

        @Override
        public boolean hasForwardMomentum() {
            return true;
        }
    },

    FADE_IN_OUT("fadeInOut") {
        @Override
        public float computeAlpha(float progress) {
            float p = clamp01(progress);
            return (float) Math.sin(Math.PI * p);
        }
    };

    private final String id;

    VfxEaseMode(String id) {
        this.id = id;
    }

    /**
     * @return The canonical script identifier for this ease mode.
     */
    public String getId() {
        return this.id;
    }

    /**
     * Computes normalized alpha in [0, 1] for a VFX lifetime progress in [0, 1].
     *
     * @param progress Normalized effect lifetime progress [0.0, 1.0].
     * @return Alpha factor in [0.0, 1.0].
     */
    public abstract float computeAlpha(float progress);

    /**
     * Computes the curve-driven uniform scale factor for particles, sprites, and 3D VFX models.
     *
     * @param progress Normalized effect lifetime progress [0.0, 1.0].
     * @return Multiplicative scale factor (1.0 when unchanged).
     */
    public float computeScaleMultiplier(float progress) {
        return 1.0f;
    }

    /**
     * Computes the ribbon cross-section lerp factor toward center for slash trails.
     * Positive values taper inward; negative values flare outward.
     *
     * @param progress Normalized trail segment age progress [0.0, 1.0].
     * @return Center lerp factor.
     */
    public float computeRibbonTaper(float progress) {
        return 0.0f;
    }

    /**
     * @return True when this ease mode applies forward thrust elongation/attenuation.
     */
    public boolean hasForwardMomentum() {
        return false;
    }

    /**
     * Resolves a {@link VfxEaseMode} from script input, falling back to {@code fallback} when absent or unknown.
     *
     * @param raw Raw ease mode string.
     * @param fallback Default ease mode when {@code raw} is null or unrecognized.
     * @return Resolved ease mode.
     */
    public static VfxEaseMode fromString(String raw, VfxEaseMode fallback) {
        VfxEaseMode safeFallback = fallback != null ? fallback : FADE;
        if (raw == null || raw.isBlank()) {
            return safeFallback;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "none", "constant" -> NONE;
            case "linear", "fadeout", "fade_out" -> LINEAR;
            case "fade" -> FADE;
            case "shrink_and_fade", "shrinkandfade" -> SHRINK_AND_FADE;
            case "fadeandshrink", "fade_and_shrink" -> FADE_AND_SHRINK;
            case "fadeandgrow", "fade_and_grow" -> FADE_AND_GROW;
            case "momentum_fade", "momentumfade" -> MOMENTUM_FADE;
            case "fadeinout", "fade_in_out" -> FADE_IN_OUT;
            default -> safeFallback;
        };
    }

    /**
     * Resolves a {@link VfxEaseMode} from script input, defaulting to {@link #FADE}.
     *
     * @param raw Raw ease mode string.
     * @return Resolved ease mode.
     */
    public static VfxEaseMode fromString(String raw) {
        return fromString(raw, FADE);
    }

    protected static float clamp01(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }
}

