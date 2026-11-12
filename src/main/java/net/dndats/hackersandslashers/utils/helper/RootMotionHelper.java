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
        float clamped = Mth.clamp(t, 0.0f, 1.0f);
        if (easingName == null || easingName.isEmpty()) {
            return clamped;
        }
        String clean = easingName.toLowerCase().replace("_", "");
        return switch (clean) {
            case "linear" -> clamped;
            case "step" -> clamped < 1.0f ? 0.0f : 1.0f;
            case "easeinsine", "insine" -> (float) (1.0 - Math.cos((clamped * Math.PI) / 2.0));
            case "easeoutsine", "outsine" -> (float) Math.sin((clamped * Math.PI) / 2.0);
            case "easeinoutsine", "inoutsine" -> (float) (-(Math.cos(Math.PI * clamped) - 1.0) / 2.0);
            case "easeinquad", "inquad" -> clamped * clamped;
            case "easeoutquad", "outquad" -> 1.0f - (1.0f - clamped) * (1.0f - clamped);
            case "easeinoutquad", "inoutquad" -> clamped < 0.5f
                    ? 2.0f * clamped * clamped
                    : 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 2) / 2.0f;
            case "easeincubic", "incubic" -> clamped * clamped * clamped;
            case "easeoutcubic", "outcubic" -> 1.0f - (float) Math.pow(1.0f - clamped, 3);
            case "easeinoutcubic", "inoutcubic" -> clamped < 0.5f
                    ? 4.0f * clamped * clamped * clamped
                    : 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 3) / 2.0f;
            case "easeinquart", "inquart" -> clamped * clamped * clamped * clamped;
            case "easeoutquart", "outquart" -> 1.0f - (float) Math.pow(1.0f - clamped, 4);
            case "easeinoutquart", "inoutquart" -> clamped < 0.5f
                    ? 8.0f * clamped * clamped * clamped * clamped
                    : 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 4) / 2.0f;
            case "easeinquint", "inquint" -> clamped * clamped * clamped * clamped * clamped;
            case "easeoutquint", "outquint" -> 1.0f - (float) Math.pow(1.0f - clamped, 5);
            case "easeinoutquint", "inoutquint" -> clamped < 0.5f
                    ? 16.0f * clamped * clamped * clamped * clamped * clamped
                    : 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 5) / 2.0f;
            case "easeinexpo", "inexpo" -> clamped == 0.0f ? 0.0f : (float) Math.pow(2.0, 10.0 * clamped - 10.0);
            case "easeoutexpo", "outexpo" -> clamped == 1.0f ? 1.0f : 1.0f - (float) Math.pow(2.0, -10.0 * clamped);
            case "easeinoutexpo", "inoutexpo" -> {
                if (clamped == 0.0f) yield 0.0f;
                if (clamped == 1.0f) yield 1.0f;
                yield clamped < 0.5f
                        ? (float) Math.pow(2.0, 20.0 * clamped - 10.0) / 2.0f
                        : (2.0f - (float) Math.pow(2.0, -20.0 * clamped + 10.0)) / 2.0f;
            }
            case "easeincirc", "incirc" -> 1.0f - (float) Math.sqrt(Math.max(0.0f, 1.0f - clamped * clamped));
            case "easeoutcirc", "outcirc" -> (float) Math.sqrt(Math.max(0.0f, 1.0f - (float) Math.pow(clamped - 1.0f, 2)));
            case "easeinoutcirc", "inoutcirc" -> clamped < 0.5f
                    ? (1.0f - (float) Math.sqrt(Math.max(0.0f, 1.0f - (float) Math.pow(2.0f * clamped, 2)))) / 2.0f
                    : ((float) Math.sqrt(Math.max(0.0f, 1.0f - (float) Math.pow(-2.0f * clamped + 2.0f, 2))) + 1.0f) / 2.0f;
            case "easeinback", "inback" -> {
                float c1 = 1.70158f;
                float c3 = c1 + 1.0f;
                yield c3 * clamped * clamped * clamped - c1 * clamped * clamped;
            }
            case "easeoutback", "outback" -> {
                float c1 = 1.70158f;
                float c3 = c1 + 1.0f;
                yield 1.0f + c3 * (float) Math.pow(clamped - 1.0f, 3) + c1 * (float) Math.pow(clamped - 1.0f, 2);
            }
            case "easeinoutback", "inoutback" -> {
                float c1 = 1.70158f;
                float c2 = c1 * 1.525f;
                yield clamped < 0.5f
                        ? ((float) Math.pow(2.0f * clamped, 2) * ((c2 + 1.0f) * 2.0f * clamped - c2)) / 2.0f
                        : ((float) Math.pow(2.0f * clamped - 2.0f, 2) * ((c2 + 1.0f) * (clamped * 2.0f - 2.0f) + c2) + 2.0f) / 2.0f;
            }
            case "easeinelastic", "inelastic" -> {
                if (clamped == 0.0f) yield 0.0f;
                if (clamped == 1.0f) yield 1.0f;
                float c4 = (float) ((2.0 * Math.PI) / 3.0);
                yield -(float) Math.pow(2.0, 10.0 * clamped - 10.0) * (float) Math.sin((clamped * 10.0 - 10.75) * c4);
            }
            case "easeoutelastic", "outelastic" -> {
                if (clamped == 0.0f) yield 0.0f;
                if (clamped == 1.0f) yield 1.0f;
                float c4 = (float) ((2.0 * Math.PI) / 3.0);
                yield (float) Math.pow(2.0, -10.0 * clamped) * (float) Math.sin((clamped * 10.0 - 0.75) * c4) + 1.0f;
            }
            case "easeinoutelastic", "inoutelastic" -> {
                if (clamped == 0.0f) yield 0.0f;
                if (clamped == 1.0f) yield 1.0f;
                float c5 = (float) ((2.0 * Math.PI) / 4.5);
                yield clamped < 0.5f
                        ? -((float) Math.pow(2.0, 20.0 * clamped - 10.0) * (float) Math.sin((20.0 * clamped - 11.125) * c5)) / 2.0f
                        : ((float) Math.pow(2.0, -20.0 * clamped + 10.0) * (float) Math.sin((20.0 * clamped - 11.125) * c5)) / 2.0f + 1.0f;
            }
            case "easeinbounce", "inbounce" -> 1.0f - evaluateBounceOut(1.0f - clamped);
            case "easeoutbounce", "outbounce" -> evaluateBounceOut(clamped);
            case "easeinoutbounce", "inoutbounce" -> clamped < 0.5f
                    ? (1.0f - evaluateBounceOut(1.0f - 2.0f * clamped)) / 2.0f
                    : (1.0f + evaluateBounceOut(2.0f * clamped - 1.0f)) / 2.0f;
            default -> clamped;
        };
    }

    /**
     * Evaluates the standard bounce-out curve for a normalized progress factor in [0, 1].
     */
    private static float evaluateBounceOut(float x) {
        float n1 = 7.5625f;
        float d1 = 2.75f;
        if (x < 1.0f / d1) {
            return n1 * x * x;
        } else if (x < 2.0f / d1) {
            float shifted = x - 1.5f / d1;
            return n1 * shifted * shifted + 0.75f;
        } else if (x < 2.5f / d1) {
            float shifted = x - 2.25f / d1;
            return n1 * shifted * shifted + 0.9375f;
        } else {
            float shifted = x - 2.625f / d1;
            return n1 * shifted * shifted + 0.984375f;
        }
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
        if (timeline == null || timeline.isEmpty() || currTimeSeconds <= prevTimeSeconds) {
            return Vec3.ZERO;
        }
        Vec3 prevLocal = sampleLocalTranslation(timeline, prevTimeSeconds);
        Vec3 currLocal = sampleLocalTranslation(timeline, currTimeSeconds);
        Vec3 localDelta = currLocal.subtract(prevLocal);
        if (localDelta.lengthSqr() < 1.0E-8) {
            return Vec3.ZERO;
        }
        return localDelta.yRot((float) Math.toRadians(-referenceYawDegrees));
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

