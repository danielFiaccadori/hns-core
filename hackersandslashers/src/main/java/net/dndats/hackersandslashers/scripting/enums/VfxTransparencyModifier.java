package net.dndats.hackersandslashers.scripting.enums;

import java.util.Locale;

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

    public String getId() {
        return this.id;
    }

    public boolean isActive() {
        return this.screenRefraction;
    }

    public String getShaderTypeName() {
        return this.shaderTypeName;
    }

    public float getShaderTypeVal() {
        return this.shaderTypeVal;
    }

    public float getFixedIntensity() {
        return this.fixedIntensity;
    }

    public static VfxTransparencyModifier fromString(String raw) {
        return fromString(raw, NONE);
    }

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

