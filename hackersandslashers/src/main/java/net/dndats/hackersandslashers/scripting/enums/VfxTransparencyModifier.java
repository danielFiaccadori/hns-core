package net.dndats.hackersandslashers.scripting.enums;

import java.util.Locale;

/**
 * Defines how the transparency of a VFX surface interacts with the background scene
 * (standard passthrough or screen-space refraction / blur modifiers).
 */
public enum VfxTransparencyModifier {

    NONE("none", false, "none", -1.0f, 0.0f),
    HAZE("haze", true, "haze", 0.0f, 1.0f),
    BLUR("blur", true, "blur", 1.0f, 1.0f),
    MOTION_BLUR("motionBlur", true, "motion_blur", 2.0f, 3.0f);

    private final String id;
    private final boolean screenRefraction;
    private final String shaderTypeName;
    private final float shaderTypeVal;
    private final float fixedIntensity;

    VfxTransparencyModifier(
            String id,
            boolean screenRefraction,
            String shaderTypeName,
            float shaderTypeVal,
            float fixedIntensity
    ) {
        this.id = id;
        this.screenRefraction = screenRefraction;
        this.shaderTypeName = shaderTypeName;
        this.shaderTypeVal = shaderTypeVal;
        this.fixedIntensity = fixedIntensity;
    }

    /**
     * @return Canonical script identifier for this transparency modifier.
     */
    public String getId() {
        return this.id;
    }

    /**
     * @return True when this modifier samples and refracts/blurs the captured scene framebuffer.
     */
    public boolean isActive() {
        return this.screenRefraction;
    }

    /**
     * @return Normalized internal shader type name ({@code "haze"}, {@code "blur"}, {@code "motion_blur"}, or {@code "none"}).
     */
    public String getShaderTypeName() {
        return this.shaderTypeName;
    }

    /**
     * @return Shader uniform float index passed to {@code trail_distortion.fsh}.
     */
    public float getShaderTypeVal() {
        return this.shaderTypeVal;
    }

    /**
     * @return Fixed strength intensity associated with this modifier.
     */
    public float getFixedIntensity() {
        return this.fixedIntensity;
    }

    /**
     * Resolves a {@link VfxTransparencyModifier} from script input, falling back to {@link #NONE}.
     */
    public static VfxTransparencyModifier fromString(String raw) {
        return fromString(raw, NONE);
    }

    /**
     * Resolves a {@link VfxTransparencyModifier} from script input with explicit fallback.
     */
    public static VfxTransparencyModifier fromString(String raw, VfxTransparencyModifier fallback) {
        VfxTransparencyModifier safeFallback = fallback != null ? fallback : NONE;
        if (raw == null || raw.isBlank()) {
            return safeFallback;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return switch (normalized) {
            case "none", "standard", "normal" -> NONE;
            case "haze", "refraction", "distortion" -> HAZE;
            case "blur" -> BLUR;
            case "motionblur", "motion" -> MOTION_BLUR;
            default -> safeFallback;
        };
    }
}

