package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

public final class RootMotionHelper {

    public static final String ROOT_MOTION_BONE = "root_motion";
    public static final float TRANSLATION_EPSILON = 0.005f;
    public static final float ROTATION_EPSILON = 0.1f;

    private RootMotionHelper() {
    }

    /**
     * Evaluates a named Blockbench/GeckoLib/PAL easing function for a normalized progress factor in [0, 1].
     */
    public static float evaluateEasing(String easingName, float t) {
        return EasingHelper.evaluate(easingName, t);
    }

    /**
     * Interpolates a single scalar channel from a float-timestamped RootMotionData timeline using keyframe easings.
     */
    public static float interpolateChannel(
            TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline,
            float timeSeconds,
            Function<AnimationTimelineCache.RootMotionData, Float> valueGetter,
            Function<AnimationTimelineCache.RootMotionData, String> easingGetter,
            float defaultValue
    ) {
        if (timeline == null || timeline.isEmpty()) {
            return defaultValue;
        }

        Float prevTime = null;
        Float prevVal = null;
        String prevEasing = null;

        Float nextTime = null;
        Float nextVal = null;
        String nextEasing = null;

        for (Map.Entry<Float, AnimationTimelineCache.RootMotionData> entry : timeline.entrySet()) {
            Float val = valueGetter.apply(entry.getValue());
            if (val != null) {
                float keyTime = entry.getKey();
                String easing = easingGetter != null ? easingGetter.apply(entry.getValue()) : null;
                if (keyTime <= timeSeconds) {
                    prevTime = keyTime;
                    prevVal = val;
                    prevEasing = easing;
                }
                if (keyTime >= timeSeconds && nextTime == null) {
                    nextTime = keyTime;
                    nextVal = val;
                    nextEasing = easing;
                }
            }
        }

        if (prevTime == null && nextTime == null) {
            return defaultValue;
        }
        if (prevTime == null) {
            if (nextTime > 0.0f && timeSeconds >= 0.0f) {
                float rawT = Mth.clamp(timeSeconds / nextTime, 0.0f, 1.0f);
                float easedT = evaluateEasing(nextEasing != null ? nextEasing : "linear", rawT);
                return Mth.lerp(easedT, defaultValue, nextVal);
            }
            return nextVal;
        }
        if (nextTime == null || Math.abs(nextTime - prevTime) < 1.0E-5f) {
            return prevVal;
        }

        float rawT = (timeSeconds - prevTime) / (nextTime - prevTime);
        String activeEasing = nextEasing != null ? nextEasing : (prevEasing != null ? prevEasing : "linear");
        float easedT = evaluateEasing(activeEasing, rawT);
        return Mth.lerp(easedT, prevVal, nextVal);
    }

    /**
     * Samples the local-space root_motion translation vector (X, Y, Z in blocks) at a given timestamp in seconds.
     */
    public static Vec3 sampleLocalTranslation(TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline, float timeSeconds) {
        if (timeline == null || timeline.isEmpty()) {
            return Vec3.ZERO;
        }
        float x = interpolateChannel(timeline, timeSeconds, d -> d.xTranslation, d -> d.positionEasing, 0.0f);
        float y = interpolateChannel(timeline, timeSeconds, d -> d.yTranslation, d -> d.positionEasing, 0.0f);
        float z = interpolateChannel(timeline, timeSeconds, d -> d.zTranslation, d -> d.positionEasing, 0.0f);
        return new Vec3(x, y, z);
    }

    /**
     * Samples the root_motion yaw rotation offset in degrees at a given timestamp in seconds.
     */
    public static float sampleRootYaw(TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline, float timeSeconds) {
        return interpolateChannel(timeline, timeSeconds, d -> d.rootYaw, d -> d.rotationEasing, 0.0f);
    }

    /**
     * Samples the head yaw rotation offset in degrees at a given timestamp in seconds.
     */
    public static float sampleHeadYaw(TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline, float timeSeconds) {
        return interpolateChannel(timeline, timeSeconds, d -> d.headYaw, d -> d.headEasing, 0.0f);
    }

    /**
     * Samples the head pitch rotation offset in degrees at a given timestamp in seconds.
     */
    public static float sampleHeadPitch(TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline, float timeSeconds) {
        return interpolateChannel(timeline, timeSeconds, d -> d.headPitch, d -> d.headEasing, 0.0f);
    }

    /**
     * Computes the world-space incremental movement delta between two animation timestamps, rotated by the entity's reference yaw.
     */
    public static Vec3 computeWorldDelta(
            TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline,
            float prevTimeSeconds,
            float currTimeSeconds,
            float referenceYawDegrees
    ) {
        return computeWorldDelta(timeline, prevTimeSeconds, currTimeSeconds, referenceYawDegrees, 0.0f, false);
    }

    /**
     * Computes world-space incremental root motion delta between two timestamps,
     * optionally pitching local translation along the locked camera pitch before rotating by yaw.
     */
    public static Vec3 computeWorldDelta(
            TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline,
            float prevTimeSeconds,
            float currTimeSeconds,
            float referenceYawDegrees,
            float referencePitchDegrees,
            boolean followCameraPitch
    ) {
        if (timeline == null || timeline.isEmpty() || currTimeSeconds <= prevTimeSeconds) {
            return Vec3.ZERO;
        }
        Vec3 prevLocal = sampleLocalTranslation(timeline, prevTimeSeconds);
        Vec3 currLocal = sampleLocalTranslation(timeline, currTimeSeconds);
        Vec3 localDelta = currLocal.subtract(prevLocal);
        if (localDelta.lengthSqr() < 1.0E-8) {
            return Vec3.ZERO;
        }
        Vec3 pitchedDelta = (followCameraPitch && Math.abs(referencePitchDegrees) > 1.0E-4f)
                ? localDelta.xRot((float) Math.toRadians(-referencePitchDegrees))
                : localDelta;
        return pitchedDelta.yRot((float) Math.toRadians(-referenceYawDegrees));
    }

    /**
     * Determines the timestamp in seconds where the root_motion bone first begins translating or rotating.
     */
    public static float getMotionStartTime(TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline) {
        if (timeline == null || timeline.isEmpty()) {
            return 0.0f;
        }
        float prevTime = 0.0f;
        Vec3 prevPos = sampleLocalTranslation(timeline, 0.0f);
        float prevYaw = sampleRootYaw(timeline, 0.0f);

        for (Float keyTime : timeline.keySet()) {
            if (keyTime <= 0.0f) {
                prevTime = 0.0f;
                continue;
            }
            Vec3 currPos = sampleLocalTranslation(timeline, keyTime);
            float currYaw = sampleRootYaw(timeline, keyTime);
            if (currPos.distanceTo(prevPos) > TRANSLATION_EPSILON || Math.abs(currYaw - prevYaw) > ROTATION_EPSILON) {
                return prevTime;
            }
            prevTime = keyTime;
            prevPos = currPos;
            prevYaw = currYaw;
        }
        return 0.0f;
    }

    /**
     * Determines the timestamp in seconds where the root_motion bone finishes its last active translation or rotation.
     */
    public static float getMotionEndTime(TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline, float fallbackLength) {
        if (timeline == null || timeline.isEmpty()) {
            return fallbackLength;
        }
        float prevTime = 0.0f;
        Vec3 prevPos = sampleLocalTranslation(timeline, 0.0f);
        float prevYaw = sampleRootYaw(timeline, 0.0f);
        float lastActiveTime = -1.0f;

        for (Float keyTime : timeline.keySet()) {
            if (keyTime <= 0.0f) {
                continue;
            }
            Vec3 currPos = sampleLocalTranslation(timeline, keyTime);
            float currYaw = sampleRootYaw(timeline, keyTime);
            if (currPos.distanceTo(prevPos) > TRANSLATION_EPSILON || Math.abs(currYaw - prevYaw) > ROTATION_EPSILON) {
                lastActiveTime = keyTime;
            }
            prevTime = keyTime;
            prevPos = currPos;
            prevYaw = currYaw;
        }
        return lastActiveTime > 0.0f ? lastActiveTime : fallbackLength;
    }
}

