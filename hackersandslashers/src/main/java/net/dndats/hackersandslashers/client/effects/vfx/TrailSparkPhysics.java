package net.dndats.hackersandslashers.client.effects.vfx;

import net.minecraft.util.Mth;

public final class TrailSparkPhysics {

    public static final float DEFAULT_STRENGTH = 1.0f;
    public static final int DEFAULT_LIFETIME_TICKS = 8;

    private TrailSparkPhysics() {
    }

    public record Dimensions(float width, float length) {
    }

    public static float computeInitialSpeed(float strength) {
        float safeStrength = Float.isFinite(strength) ? Math.max(0.0f, strength) : DEFAULT_STRENGTH;
        return 0.06f + 0.49f * safeStrength;
    }

    public static float computeStretchFactor(float strength, float progress, float speedRatio) {
        float safeStrength = Float.isFinite(strength) ? Math.max(0.0f, strength) : DEFAULT_STRENGTH;
        float clampedProgress = Mth.clamp(progress, 0.0f, 1.0f);
        float clampedSpeed = Mth.clamp(speedRatio, 0.0f, 1.0f);

        float maxBonusStretch = safeStrength * 2.6f;
        float rampUp = smoothStep(0.0f, 0.22f, clampedProgress);
        float decay = 1.0f - smoothStep(0.35f, 1.0f, clampedProgress);
        float velocityWeight = 0.45f + 0.55f * clampedSpeed;

        return 1.0f + maxBonusStretch * (0.25f + 0.75f * rampUp) * decay * velocityWeight;
    }

    public static Dimensions computeDimensions(
            float baseSize,
            float strength,
            float currentSpeed,
            float initialSpeed,
            float progress
    ) {
        float safeBase = Float.isFinite(baseSize) ? Math.max(0.02f, baseSize) : 1.0f;
        float clampedProgress = Mth.clamp(progress, 0.0f, 1.0f);

        float lifeScale = 1.0f;
        if (clampedProgress > 0.65f) {
            float shrinkProgress = (clampedProgress - 0.65f) / 0.35f;
            lifeScale = Math.max(0.05f, 1.0f - (shrinkProgress * shrinkProgress));
        }

        float speedRatio = initialSpeed > 1.0e-5f
                ? Mth.clamp(currentSpeed / initialSpeed, 0.0f, 1.0f)
                : 0.0f;

        float baseWidth = safeBase * 0.14f * lifeScale;
        float stretch = computeStretchFactor(strength, clampedProgress, speedRatio);
        return new Dimensions(baseWidth, baseWidth * stretch);
    }

    private static float smoothStep(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / Math.max(1.0e-4f, edge1 - edge0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }
}
