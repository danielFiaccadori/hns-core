package net.dndats.hackersandslashers.client.effects.vfx;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.client.effects.vfx.impl.TerrainDistortionVfx;
import net.dndats.hackersandslashers.client.effects.vfx.impl.TerrainDistortionVfx.DistortedBlockEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class TerrainDistortionManager {

    private static final float MIN_SURFACE_LIFT = 0.03f;
    private static final double MAX_RADIUS_SAFETY_LIMIT = 48.0;

    private TerrainDistortionManager() {
    }

    public static void trigger(@Nullable Entity anchor, JsonObject params) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || params == null) {
            return;
        }

        Vec3 startOrigin = resolveVec3(params, "position");
        if (startOrigin == null) {
            startOrigin = anchor != null ? anchor.position() : null;
        }
        if (startOrigin == null) {
            return;
        }
        Vec3 parsedEnd = resolveVec3(params, "endPosition");
        Vec3 endOrigin = parsedEnd != null ? parsedEnd : startOrigin;
        boolean hasCapsuleEndpoints = startOrigin.distanceToSqr(endOrigin) > 1.0E-4;

        String rawShape = params.has("shape") && params.get("shape").isJsonPrimitive()
                ? params.get("shape").getAsString()
                : null;
        TerrainDistortionShape shape = TerrainDistortionShape.resolve(rawShape, hasCapsuleEndpoints);
        boolean useSegment = shape == TerrainDistortionShape.CAPSULE && hasCapsuleEndpoints;
        if (!useSegment && hasCapsuleEndpoints && shape != TerrainDistortionShape.CAPSULE) {
            startOrigin = startOrigin.lerp(endOrigin, 0.5);
            endOrigin = startOrigin;
        }

        boolean explicitStrength = params.has("strength") && params.get("strength").isJsonPrimitive();
        float rawStrength = explicitStrength ? (float) getDouble(params, "strength", 1.0) : 1.0f;
        double baseRadius = Mth.clamp(getDouble(params, "radius", 1.5), 0.3, 12.0);
        double minRadius = Mth.clamp(getDouble(params, "minRadius", 0.0), 0.0, Math.max(0.0, baseRadius - 0.1));
        float minHeight = (float) Mth.clamp(getDouble(params, "minHeight", 0.02), 0.0, 2.5);
        float maxHeight = (float) Mth.clamp(getDouble(params, "maxHeight",
                getDouble(params, "height", 0.28)), minHeight, 2.5);

        TerrainDistortionProfile profile = TerrainDistortionProfile.fromStrength(rawStrength, explicitStrength);

        float maxTiltDegrees = resolveTiltDegrees(params, shape);
        float signedMinTilt = Math.copySign((float) Mth.clamp(getDouble(params, "minTiltDegrees", 4.0), 0.0, 60.0), maxTiltDegrees);
        if (Math.abs(signedMinTilt) > Math.abs(maxTiltDegrees)) {
            signedMinTilt = maxTiltDegrees;
        }

        Vec3 scaleAnchorPoint = useSegment ? startOrigin.lerp(endOrigin, 0.5) : startOrigin;
        float actorDistanceScale = resolveActorDistanceScale(anchor, scaleAnchorPoint, params);

        double radius = Math.min(
                MAX_RADIUS_SAFETY_LIMIT,
                Math.max(0.3, baseRadius * (0.8 + 0.2 * actorDistanceScale) * profile.radiusMultiplier())
        );
        float effectiveMinHeight = Mth.clamp(minHeight * actorDistanceScale, 0.0f, 2.5f);
        float effectiveMaxHeight = Mth.clamp(maxHeight * actorDistanceScale * profile.heightMultiplier(), effectiveMinHeight, 2.5f);
        float effectiveMinTilt = Mth.clamp(signedMinTilt * actorDistanceScale, -60.0f, 60.0f);
        float effectiveMaxTilt = Mth.clamp(maxTiltDegrees * actorDistanceScale, -60.0f, 60.0f);

        float jitterDegrees = (float) Mth.clamp(getDouble(params, "rotationVariation",
                getDouble(params, "jitterDegrees", 7.0)), 0.0, 45.0);
        float inwardPull = (float) Mth.clamp(getDouble(params, "inwardPull", 0.08) * actorDistanceScale, -0.5, 0.5);
        int waveTicks = Mth.clamp(getInt(params, "waveTicks", 3), 0, 20);

        int[] phaseTicks = resolvePhaseTicks(params);
        List<DistortedBlockEntry> entries = sampleDistortedBlocks(
                level, shape, profile, startOrigin, endOrigin, useSegment, minRadius, radius,
                effectiveMinHeight, effectiveMaxHeight,
                effectiveMinTilt, effectiveMaxTilt,
                jitterDegrees, inwardPull, waveTicks
        );
        if (entries.isEmpty()) {
            return;
        }

        VisualEffectsManager.spawn(new TerrainDistortionVfx(entries, phaseTicks[0], phaseTicks[1], phaseTicks[2]));
    }

    private static float resolveActorDistanceScale(@Nullable Entity anchor, Vec3 origin, JsonObject params) {
        if (anchor == null || !getBoolean(params, "scaleByActorDistance", false)) {
            return 1.0f;
        }
        double actorMinDistance = Math.max(0.0, getDouble(params, "actorMinDistance", 1.5));
        double actorMaxDistance = Math.max(actorMinDistance + 0.1, getDouble(params, "actorMaxDistance", 4.0));
        float minScale = (float) Mth.clamp(getDouble(params, "distanceMinScale", 0.4), 0.05, 3.0);
        float maxScale = (float) Mth.clamp(getDouble(params, "distanceMaxScale", 1.6), minScale, 3.0);

        double actorDist = anchor.position().distanceTo(origin);
        float factor = TerrainDistortionProfile.computeDistanceFactor(actorDist, actorMinDistance, actorMaxDistance);
        return Mth.lerp(factor, minScale, maxScale);
    }

    private static List<DistortedBlockEntry> sampleDistortedBlocks(
            ClientLevel level,
            TerrainDistortionShape shape,
            TerrainDistortionProfile profile,
            Vec3 startOrigin,
            Vec3 endOrigin,
            boolean useSegment,
            double minRadius,
            double radius,
            float minHeight,
            float maxHeight,
            float minTiltDegrees,
            float maxTiltDegrees,
            float jitterDegrees,
            float inwardPull,
            int waveTicks
    ) {
        List<DistortedBlockEntry> entries = new ArrayList<>();
        int minX = Mth.floor(Math.min(startOrigin.x, endOrigin.x) - radius);
        int maxX = Mth.floor(Math.max(startOrigin.x, endOrigin.x) + radius);
        int minZ = Mth.floor(Math.min(startOrigin.z, endOrigin.z) - radius);
        int maxZ = Mth.floor(Math.max(startOrigin.z, endOrigin.z) + radius);

        double segX = endOrigin.x - startOrigin.x;
        double segZ = endOrigin.z - startOrigin.z;
        double segLenSq = segX * segX + segZ * segZ;

        float minTiltRad = (float) Math.toRadians(minTiltDegrees);
        float maxTiltRad = (float) Math.toRadians(maxTiltDegrees);
        float jitterRad = (float) Math.toRadians(jitterDegrees);

        for (int bx = minX; bx <= maxX; bx++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                double centerX = bx + 0.5;
                double centerZ = bz + 0.5;

                double t = (useSegment && segLenSq > 1.0E-6)
                        ? Mth.clamp(((centerX - startOrigin.x) * segX + (centerZ - startOrigin.z) * segZ) / segLenSq, 0.0, 1.0)
                        : 0.0;
                double nearestX = startOrigin.x + segX * t;
                double nearestZ = startOrigin.z + segZ * t;
                double offsetX = centerX - nearestX;
                double offsetZ = centerZ - nearestZ;
                double dist = shape.computeMetricDistance(offsetX, offsetZ);
                if (dist > radius) {
                    continue;
                }

                int sampleBaseY = Mth.floor(Mth.lerp(t, startOrigin.y, endOrigin.y));
                BlockPos surfacePos = findSurfaceBlock(level, bx, sampleBaseY, bz);
                if (surfacePos == null) {
                    continue;
                }

                BlockState state = level.getBlockState(surfacePos);
                int packedLight = sampleSurfaceLight(level, surfacePos);

                float normDist = TerrainDistortionProfile.computeDistanceFactor(dist, 0.0, radius);
                float liftFactor = shape.computeLiftFactor(normDist, (float) t, dist, minRadius, radius);
                float liftY = MIN_SURFACE_LIFT + Mth.lerp(liftFactor, minHeight, maxHeight);

                float rotX = 0.0f;
                float rotZ = 0.0f;
                float pullX = 0.0f;
                float pullZ = 0.0f;

                double euclidDist = Math.hypot(offsetX, offsetZ);
                if (euclidDist > 0.05) {
                    float dirX = (float) (offsetX / euclidDist);
                    float dirZ = (float) (offsetZ / euclidDist);
                    float tiltFactor = shape.computeTiltFactor(normDist, (float) t, dist, minRadius, radius);
                    float effectiveTilt = Mth.lerp(tiltFactor, minTiltRad, maxTiltRad);
                    rotX = -dirZ * effectiveTilt;
                    rotZ = dirX * effectiveTilt;

                    float pullMagnitude = inwardPull * shape.computePullFactor(normDist, (float) t, dist, minRadius, radius)
                            * Math.signum(maxTiltDegrees == 0.0f ? 1.0f : maxTiltDegrees);
                    pullX = -dirX * pullMagnitude;
                    pullZ = -dirZ * pullMagnitude;
                }

                RandomSource blockRandom = RandomSource.create(surfacePos.asLong() ^ (long) (startOrigin.x * 73856093L));
                float jitterX = (blockRandom.nextFloat() * 2.0f - 1.0f) * jitterRad;
                float jitterY = (blockRandom.nextFloat() * 2.0f - 1.0f) * jitterRad * 0.85f;
                float jitterZ = (blockRandom.nextFloat() * 2.0f - 1.0f) * jitterRad;

                float waveProgress = shape.computeWaveProgress(normDist, (float) t);
                int delay = waveTicks > 0 ? Math.round(waveProgress * waveTicks) : 0;

                float extraScale = profile.extraRimScale() * shape.computeRimScaleWeight(normDist);
                float thermalWeight = shape.computeCenterThermalWeight(normDist);
                float scorchAmount = profile.scorchIntensity() * thermalWeight;
                float heatAmount = profile.heatIntensity() * thermalWeight;

                entries.add(new DistortedBlockEntry(
                        surfacePos,
                        state,
                        packedLight,
                        delay,
                        liftY,
                        pullX,
                        pullZ,
                        rotX + jitterX,
                        jitterY,
                        rotZ + jitterZ,
                        extraScale,
                        scorchAmount,
                        heatAmount
                ));
            }
        }
        return entries;
    }

    @Nullable
    private static BlockPos findSurfaceBlock(ClientLevel level, int x, int baseY, int z) {
        for (int dy = 2; dy >= -4; dy--) {
            BlockPos pos = new BlockPos(x, baseY + dy, z);
            BlockState state = level.getBlockState(pos);
            if (!isDistortableBlock(state)) {
                continue;
            }
            BlockPos abovePos = pos.above();
            BlockState aboveState = level.getBlockState(abovePos);
            if (aboveState.isAir() || aboveState.canBeReplaced() || !aboveState.isSolidRender(level, abovePos)) {
                return pos;
            }
        }
        return null;
    }

    private static boolean isDistortableBlock(BlockState state) {
        if (state.isAir() || !state.getFluidState().isEmpty() || state.getRenderShape() != RenderShape.MODEL) {
            return false;
        }
        return !state.is(Blocks.BARRIER)
                && !state.is(Blocks.NETHER_PORTAL)
                && !state.is(Blocks.END_PORTAL)
                && !state.is(Blocks.END_GATEWAY);
    }

    private static int sampleSurfaceLight(ClientLevel level, BlockPos surfacePos) {
        BlockPos abovePos = surfacePos.above();
        int packed = LevelRenderer.getLightColor(level, abovePos);
        int blockLight = LightTexture.block(packed);
        int skyLight = LightTexture.sky(packed);
        if (blockLight == 0 && skyLight == 0) {
            return LevelRenderer.getLightColor(level, abovePos.above());
        }
        return packed;
    }

    private static float resolveTiltDegrees(JsonObject params, TerrainDistortionShape shape) {
        float tilt = (float) Mth.clamp(getDouble(params, "tiltDegrees", 20.0), -60.0, 60.0);
        if (params.has("mode") && params.get("mode").isJsonPrimitive()) {
            String mode = params.get("mode").getAsString();
            if ("outward".equalsIgnoreCase(mode)) {
                return -Math.abs(tilt);
            }
            if ("inward".equalsIgnoreCase(mode)) {
                return Math.abs(tilt);
            }
        }
        return shape.defaultsOutwardTilt() ? -Math.abs(tilt) : tilt;
    }

    private static int[] resolvePhaseTicks(JsonObject params) {
        boolean hasExplicitPhases = params.has("inTicks") || params.has("holdTicks") || params.has("fadeOutTicks");
        if (hasExplicitPhases) {
            int inTicks = Mth.clamp(getInt(params, "inTicks", 4), 1, 60);
            int holdTicks = Mth.clamp(getInt(params, "holdTicks", 8), 0, 120);
            int fadeOutTicks = Mth.clamp(getInt(params, "fadeOutTicks", 14), 1, 120);
            return new int[]{inTicks, holdTicks, fadeOutTicks};
        }

        int total = Mth.clamp(getInt(params, "duration", 26), 6, 240);
        int inTicks = Math.max(1, Math.round(total * 0.16f));
        int fadeOutTicks = Math.max(2, Math.round(total * 0.54f));
        int holdTicks = Math.max(0, total - inTicks - fadeOutTicks);
        return new int[]{inTicks, holdTicks, fadeOutTicks};
    }

    @Nullable
    private static Vec3 resolveVec3(JsonObject params, String key) {
        if (params.has(key) && params.get(key).isJsonArray()) {
            JsonArray arr = params.getAsJsonArray(key);
            if (arr.size() >= 3) {
                return new Vec3(arr.get(0).getAsDouble(), arr.get(1).getAsDouble(), arr.get(2).getAsDouble());
            }
        }
        return null;
    }

    private static boolean getBoolean(JsonObject obj, String key, boolean fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsBoolean() : fallback;
    }

    private static double getDouble(JsonObject obj, String key, double fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsDouble() : fallback;
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsInt() : fallback;
    }
}
