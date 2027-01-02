package net.dndats.hackersandslashers.client.effects.vfx;

import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public enum TerrainDistortionShape {
    CIRCLE {
        @Override
        public double computeMetricDistance(double offsetX, double offsetZ) {
            return Math.hypot(offsetX, offsetZ);
        }

        @Override
        public float computeLiftFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius) {
            float rimFade = 1.0f - TerrainDistortionProfile.smoothStep(0.55f, 1.0f, normDist);
            float lateralEnvelope = 0.3f + 0.7f * rimFade;
            return TerrainDistortionProfile.computeDistanceFactor(dist, minRadius, radius) * lateralEnvelope;
        }

        @Override
        public float computeTiltFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius) {
            return computeLiftFactor(normDist, segmentProgress, dist, minRadius, radius);
        }

        @Override
        public float computePullFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius) {
            float rimFade = 1.0f - TerrainDistortionProfile.smoothStep(0.55f, 1.0f, normDist);
            float primary = TerrainDistortionProfile.computeDistanceFactor(dist, minRadius, radius);
            return (0.25f + 0.75f * primary) * (0.3f + 0.7f * rimFade);
        }

        @Override
        public float computeWaveProgress(float normDist, float segmentProgress) {
            return normDist;
        }

        @Override
        public float computeRimScaleWeight(float normDist) {
            return TerrainDistortionProfile.smoothStep(0.65f, 1.0f, normDist);
        }

        @Override
        public boolean defaultsOutwardTilt() {
            return false;
        }
    },
    CAPSULE {
        @Override
        public double computeMetricDistance(double offsetX, double offsetZ) {
            return Math.hypot(offsetX, offsetZ);
        }

        @Override
        public float computeLiftFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius) {
            float rimFade = 1.0f - TerrainDistortionProfile.smoothStep(0.55f, 1.0f, normDist);
            float lateralEnvelope = 0.35f + 0.65f * rimFade;
            return segmentProgress * lateralEnvelope;
        }

        @Override
        public float computeTiltFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius) {
            return computeLiftFactor(normDist, segmentProgress, dist, minRadius, radius);
        }

        @Override
        public float computePullFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius) {
            float rimFade = 1.0f - TerrainDistortionProfile.smoothStep(0.55f, 1.0f, normDist);
            return (0.25f + 0.75f * segmentProgress) * (0.35f + 0.65f * rimFade);
        }

        @Override
        public float computeWaveProgress(float normDist, float segmentProgress) {
            return 0.65f * segmentProgress + 0.35f * normDist;
        }

        @Override
        public float computeRimScaleWeight(float normDist) {
            return TerrainDistortionProfile.smoothStep(0.65f, 1.0f, normDist);
        }

        @Override
        public boolean defaultsOutwardTilt() {
            return false;
        }
    },
    CRATER {
        @Override
        public double computeMetricDistance(double offsetX, double offsetZ) {
            // Square voxel crater footprint using Chebyshev distance
            return Math.max(Math.abs(offsetX), Math.abs(offsetZ));
        }

        @Override
        public float computeLiftFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius) {
            float primary = TerrainDistortionProfile.computeDistanceFactor(dist, minRadius, radius);
            return (float) Math.pow(Mth.clamp(primary, 0.0f, 1.0f), 1.35);
        }

        @Override
        public float computeTiltFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius) {
            return Mth.clamp(normDist, 0.0f, 1.0f);
        }

        @Override
        public float computePullFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius) {
            return 0.25f + 0.75f * Mth.clamp(normDist, 0.0f, 1.0f);
        }

        @Override
        public float computeWaveProgress(float normDist, float segmentProgress) {
            return normDist;
        }

        @Override
        public float computeRimScaleWeight(float normDist) {
            return TerrainDistortionProfile.smoothStep(0.5f, 0.92f, normDist);
        }

        @Override
        public boolean defaultsOutwardTilt() {
            return true;
        }
    };

    public abstract double computeMetricDistance(double offsetX, double offsetZ);

    public abstract float computeLiftFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius);

    public abstract float computeTiltFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius);

    public abstract float computePullFactor(float normDist, float segmentProgress, double dist, double minRadius, double radius);

    public abstract float computeWaveProgress(float normDist, float segmentProgress);

    public abstract float computeRimScaleWeight(float normDist);

    public abstract boolean defaultsOutwardTilt();

    public float computeCenterThermalWeight(float normDist) {
        return 1.0f - TerrainDistortionProfile.smoothStep(0.05f, 0.72f, normDist);
    }

    public static TerrainDistortionShape resolve(@Nullable String rawShape, boolean isCapsule) {
        if (rawShape == null || rawShape.isBlank()) {
            return isCapsule ? CAPSULE : CIRCLE;
        }
        return switch (rawShape.trim().toLowerCase(Locale.ROOT)) {
            case "crater", "square" -> CRATER;
            case "capsule" -> CAPSULE;
            default -> CIRCLE;
        };
    }
}
