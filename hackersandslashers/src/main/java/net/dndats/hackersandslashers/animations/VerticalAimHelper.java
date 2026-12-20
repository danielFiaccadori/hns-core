package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.bones.PivotBone;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Shared stateless utility computing vertical camera-aim spine compensation and parent-space
 * {@code "arms"} bone rotations across attack, defense, and action animation controllers.
 */
public final class VerticalAimHelper {

    public static final String HNS_ARMS_BONE = "arms";

    public static final float MAX_VERTICAL_AIM_DEGREES = 85.0f;
    public static final float THRUST_SPINE_THRESHOLD_DEGREES = 35.0f;

    public static final float BODY_FACTOR = 0.50f;
    public static final float TORSO_FACTOR = 0.20f;
    public static final float LEG_DOWN_FACTOR = 0.25f;

    private VerticalAimHelper() {
    }

    /**
     * Computed vertical aim adjustments for spine, head, legs, and the shared {@code "arms"} bone (all in radians/pixels).
     */
    public record VerticalAimSolution(
            float bodyRotX,
            float bodyPosY,
            float bodyPosZ,
            float torsoRotX,
            float headRotX,
            float legRotX,
            float legPosY,
            float legPosZ,
            float armsPitchRad,
            float legacyArmEulerRotX,
            float thrustSingleArmPitchRad
    ) {
        public static final VerticalAimSolution ZERO = new VerticalAimSolution(
                0.0f, 0.0f, 0.0f,
                0.0f, 0.0f,
                0.0f, 0.0f, 0.0f,
                0.0f, 0.0f, 0.0f
        );
    }

    /**
     * Compresses excess pitch beyond {@code limit} into a 20% smoothstep overshoot to prevent snapping.
     */
    public static float softClamp(float value, float limit) {
        float abs = Math.abs(value);
        if (abs <= limit) {
            return value;
        }
        float sign = Math.signum(value);
        float excess = abs - limit;
        float maxExcess = (float) Math.toRadians(90.0) - limit;
        if (maxExcess <= 0.0001f) {
            return sign * limit;
        }
        float t = Math.min(excess / maxExcess, 1.0f);
        float dampened = limit + (limit * 0.2f) * (3.0f * t * t - 2.0f * t * t * t);
        return sign * dampened;
    }

    /**
     * Computes target spine pitch in degrees for an attack animation given the camera pitch and active {@link HitType}.
     */
    public static float resolveAttackSpineTargetPitch(float cameraPitchDeg, @Nullable HitType activeHitType) {
        HitType.VerticalAimMode mode = activeHitType != null
                ? activeHitType.getVerticalAimMode()
                : HitType.VerticalAimMode.ARMS_PIVOT;
        return switch (mode) {
            case LOCKED -> 0.0f;
            case THRUST_SINGLE_ARM -> {
                if (cameraPitchDeg > THRUST_SPINE_THRESHOLD_DEGREES) {
                    yield cameraPitchDeg - THRUST_SPINE_THRESHOLD_DEGREES;
                }
                if (cameraPitchDeg < -THRUST_SPINE_THRESHOLD_DEGREES) {
                    yield cameraPitchDeg + THRUST_SPINE_THRESHOLD_DEGREES;
                }
                yield 0.0f;
            }
            case ARMS_PIVOT -> cameraPitchDeg;
        };
    }

    /**
     * Computes target arm aim pitch in degrees according to the active {@link HitType}'s aim strategy:
     * clamped to {@code ±35°} for single-arm thrusts, full pitch for {@code "arms"} pivot attacks, or {@code 0} when locked.
     */
    public static float resolveAttackArmTargetPitch(float cameraPitchDeg, @Nullable HitType activeHitType) {
        HitType.VerticalAimMode mode = activeHitType != null
                ? activeHitType.getVerticalAimMode()
                : HitType.VerticalAimMode.ARMS_PIVOT;
        return switch (mode) {
            case LOCKED -> 0.0f;
            case THRUST_SINGLE_ARM -> Math.clamp(cameraPitchDeg, -THRUST_SPINE_THRESHOLD_DEGREES, THRUST_SPINE_THRESHOLD_DEGREES);
            case ARMS_PIVOT -> cameraPitchDeg;
        };
    }

    /**
     * Computes coordinated spine, head, leg, and arm aim adjustments for {@link HitType.VerticalAimMode#ARMS_PIVOT}.
     */
    public static VerticalAimSolution computeAttackSolution(float smoothSpinePitchDeg, float smoothArmPitchDeg) {
        return computeAttackSolution(smoothSpinePitchDeg, smoothArmPitchDeg, HitType.SLASH);
    }

    /**
     * Computes coordinated spine, head, leg, and arm aim adjustments dispatched by the active {@link HitType}'s
     * {@link HitType.VerticalAimMode}.
     */
    public static VerticalAimSolution computeAttackSolution(
            float smoothSpinePitchDeg,
            float smoothArmPitchDeg,
            @Nullable HitType activeHitType) {
        HitType.VerticalAimMode mode = activeHitType != null
                ? activeHitType.getVerticalAimMode()
                : HitType.VerticalAimMode.ARMS_PIVOT;
        if (mode == HitType.VerticalAimMode.LOCKED) {
            return VerticalAimSolution.ZERO;
        }

        float spinePitchRad = (float) Math.toRadians(smoothSpinePitchDeg);
        float maxBendRad = (float) Math.toRadians(MAX_VERTICAL_AIM_DEGREES);
        float clampedSpinePitch = softClamp(spinePitchRad, maxBendRad);

        float totalSpineBend = (clampedSpinePitch * BODY_FACTOR) + (clampedSpinePitch * TORSO_FACTOR);
        float lookDownFactor = Math.max(0.0f, clampedSpinePitch) / maxBendRad;

        float armPitchRad = (float) Math.toRadians(smoothArmPitchDeg);
        float armsPitchRad = mode == HitType.VerticalAimMode.ARMS_PIVOT
                ? armPitchRad - totalSpineBend
                : 0.0f;
        float legacyArmEulerRotX = mode == HitType.VerticalAimMode.THRUST_SINGLE_ARM
                ? spinePitchRad - totalSpineBend
                : 0.0f;
        float thrustSingleArmPitchRad = mode == HitType.VerticalAimMode.THRUST_SINGLE_ARM
                ? armPitchRad
                : 0.0f;

        return new VerticalAimSolution(
                clampedSpinePitch * BODY_FACTOR,
                lookDownFactor * 1.5f,
                lookDownFactor * 4.0f,
                clampedSpinePitch * TORSO_FACTOR,
                clampedSpinePitch - totalSpineBend,
                -clampedSpinePitch * LEG_DOWN_FACTOR,
                lookDownFactor * -1.5f,
                lookDownFactor * -4.0f,
                armsPitchRad,
                legacyArmEulerRotX,
                thrustSingleArmPitchRad
        );
    }

    /**
     * Applies a parent-space vertical camera pitch rotation onto the {@code "arms"} {@link PivotBone}
     * before PAL evaluates its {@code ZYX} animation rotation, avoiding gimbal lock on child arms.
     */
    public static void applyArmsPitchToPivotBone(PivotBone armsBone, float armsPitchRad) {
        applyParentSpacePitch(armsBone, armsPitchRad);
    }

    /**
     * Applies a parent-space vertical camera pitch rotation onto an individual {@link PlayerAnimBone}
     * (used as a fallback when an arm is not driven by the {@code "arms"} pivot hierarchy).
     */
    public static void applyParentSpacePitch(PlayerAnimBone bone, float pitchRad) {
        if (Math.abs(pitchRad) <= 1.0E-5f) {
            return;
        }
        Quaternionf combined = new Quaternionf()
                .rotationX(pitchRad)
                .rotateZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX());
        // Extract ZYX Euler angles directly instead of Quaternionf.getEulerAnglesZYX (JOML 1.10.5 has a sign bug in x)
        float qx = combined.x;
        float qy = combined.y;
        float qz = combined.z;
        float qw = combined.w;
        float sinY = Math.clamp(-2.0f * (qx * qz - qw * qy), -1.0f, 1.0f);
        float eulerY = (float) Math.asin(sinY);
        float eulerX;
        float eulerZ;
        if (Math.abs(sinY) > 0.99999f) {
            eulerX = 2.0f * (float) Math.atan2(qx, qw);
            eulerZ = 0.0f;
        } else {
            eulerX = (float) Math.atan2(qy * qz + qw * qx, 0.5f - qx * qx - qy * qy);
            eulerZ = (float) Math.atan2(qx * qy + qw * qz, 0.5f - qy * qy - qz * qz);
        }
        bone.updateRotation(eulerX, eulerY, eulerZ);
    }

    /**
     * Applies the legacy single-arm {@code THRUST} pitch quaternion rotation onto the thrusting arm
     * ({@code "right_arm"}), preserving twist while aiming directly at the crosshair within {@code ±35°}.
     */
    public static void applyThrustSingleArmPitch(PlayerAnimBone bone, float pitchRad) {
        if (Math.abs(pitchRad) <= 1.0E-5f) {
            return;
        }
        Quaternionf poseQuat = new Quaternionf().rotationXYZ(bone.getRotX(), bone.getRotY(), bone.getRotZ());
        Quaternionf aimQuat = new Quaternionf().rotationY(-pitchRad);
        aimQuat.mul(poseQuat);
        Vector3f euler = aimQuat.getEulerAnglesXYZ(new Vector3f());
        bone.updateRotation(euler.x, euler.y, euler.z);
    }
}
