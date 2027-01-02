package net.dndats.hackersandslashers.client.effects.vfx;

import net.minecraft.util.Mth;

public record TerrainDistortionProfile(
        float strength,
        float radiusMultiplier,
        float heightMultiplier,
        float extraRimScale,
        float scorchIntensity,
        float heatIntensity
) {

    public static final float SCORCH_THRESHOLD = 1.3f;
    public static final float SCORCH_SATURATION = 3.2f;
    public static final float SCALE_THRESHOLD = 1.6f;
    public static final float HEAT_THRESHOLD = 3.2f;
    public static final float HEAT_SATURATION = 5.5f;

    public static final TerrainDistortionProfile NEUTRAL = new TerrainDistortionProfile(1.0f, 1.0f, 1.0f, 0.0f, 0.0f, 0.0f);

    public record ThermalRenderSample(float red, float green, float blue, int packedLight) {
    }

    public static TerrainDistortionProfile fromStrength(float strength, boolean explicitStrength) {
        if (!explicitStrength) {
            return NEUTRAL;
        }
        float s = Float.isFinite(strength) ? Math.max(0.0f, strength) : 1.0f;
        float radiusMultiplier = s <= 1.0f
                ? (0.75f + 0.25f * s)
                : (1.0f + (s - 1.0f) * 0.48f);
        float heightMultiplier = s <= 1.0f
                ? (0.65f + 0.35f * s)
                : Math.min(3.2f, 1.0f + (s - 1.0f) * 0.42f);

        // Rim scale and radius keep growing without saturation; thermal effects saturate cleanly
        float extraRimScale = Math.max(0.0f, s - SCALE_THRESHOLD) * 0.25f;
        float scorchIntensity = Mth.clamp((s - SCORCH_THRESHOLD) / (SCORCH_SATURATION - SCORCH_THRESHOLD), 0.0f, 1.0f);
        float heatIntensity = Mth.clamp((s - HEAT_THRESHOLD) / (HEAT_SATURATION - HEAT_THRESHOLD), 0.0f, 1.0f);

        return new TerrainDistortionProfile(s, radiusMultiplier, heightMultiplier, extraRimScale, scorchIntensity, heatIntensity);
    }

    public static float computeDistanceFactor(double distance, double minDistance, double maxDistance) {
        double span = Math.max(0.05, maxDistance - minDistance);
        return (float) Mth.clamp((distance - minDistance) / span, 0.0, 1.0);
    }

    public static float smoothStep(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / Math.max(1.0E-4f, edge1 - edge0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    public static ThermalRenderSample evaluateColorAndLight(
            float scorchAmount,
            float heatAmount,
            float lifecycleProgress,
            int basePackedLight
    ) {
        float scorch = Mth.clamp(scorchAmount, 0.0f, 1.0f);
        float heat = Mth.clamp(heatAmount, 0.0f, 1.0f);
        if (scorch <= 0.001f && heat <= 0.001f) {
            return new ThermalRenderSample(1.0f, 1.0f, 1.0f, basePackedLight);
        }

        float scorchR = Mth.lerp(scorch, 1.0f, 0.16f);
        float scorchG = Mth.lerp(scorch, 1.0f, 0.14f);
        float scorchB = Mth.lerp(scorch, 1.0f, 0.13f);

        if (heat <= 0.001f) {
            return new ThermalRenderSample(scorchR, scorchG, scorchB, basePackedLight);
        }

        float coolProgress = smoothStep(0.06f, 0.62f, Mth.clamp(lifecycleProgress, 0.0f, 1.0f));
        float remainingHeat = heat * (1.0f - coolProgress);
        if (remainingHeat <= 0.001f) {
            return new ThermalRenderSample(scorchR, scorchG, scorchB, basePackedLight);
        }

        // Glow bright yellow-orange at impact, cooling through deep amber-red into charred charcoal
        float glowR = Mth.lerp(remainingHeat, 0.92f, 1.0f);
        float glowG = Mth.lerp(remainingHeat, 0.28f, 0.72f);
        float glowB = Mth.lerp(remainingHeat, 0.05f, 0.18f);

        float r = Mth.lerp(remainingHeat, scorchR, glowR);
        float g = Mth.lerp(remainingHeat, scorchG, glowG);
        float b = Mth.lerp(remainingHeat, scorchB, glowB);

        int skyLight = (basePackedLight >> 20) & 0xF;
        int blockLight = (basePackedLight >> 4) & 0xF;
        int boostedBlockLight = Math.max(blockLight, Math.round(remainingHeat * 15.0f));
        int effectiveLight = (skyLight << 20) | (boostedBlockLight << 4);

        return new ThermalRenderSample(r, g, b, effectiveLight);
    }
}
