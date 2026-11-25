package net.dndats.hackersandslashers.utils.helper;

import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Utility class providing mathematical operations for animation bone transformations,
 * specifically parent-space rotations using JOML Quaternions to prevent gimbal lock
 * and orientation axis distortion across varied stance poses.
 */
public final class AnimationMathHelper {

    private AnimationMathHelper() {}

    /**
     * Applies a rotation defined in the parent/torso coordinate space to a bone,
     * preserving the bone's existing intrinsic rotations and natural limb twists.
     *
     * In Minecraft / PAL humanoid models:
     * - pitch: rotation around the parent's horizontal X-axis (negative lifts upwards)
     * - yaw:   rotation around the parent's vertical Y-axis
     * - roll:  rotation around the parent's longitudinal Z-axis (positive flares outwards for right arm)
     *
     * @param bone The bone to transform.
     * @param parentPitchRad Pitch rotation in parent space (radians).
     * @param parentYawRad   Yaw rotation in parent space (radians).
     * @param parentRollRad  Roll rotation in parent space (radians).
     */
    public static void applyParentSpaceRotation(PlayerAnimBone bone, float parentPitchRad, float parentYawRad, float parentRollRad) {
        if (bone == null) return;

        // Current bone orientation in Euler XYZ order
        Quaternionf boneQuat = new Quaternionf().rotationXYZ(bone.getRotX(), bone.getRotY(), bone.getRotZ());

        // Desired offset rotation expressed in parent/torso coordinate frame
        Quaternionf parentQuat = new Quaternionf().rotationXYZ(parentPitchRad, parentYawRad, parentRollRad);

        // Pre-multiply: parentQuat * boneQuat applies the rotation in the parent frame
        parentQuat.mul(boneQuat);

        // Convert back to Euler XYZ safely
        Vector3f euler = parentQuat.getEulerAnglesXYZ(new Vector3f());

        bone.setRotX(euler.x);
        bone.setRotY(euler.y);
        bone.setRotZ(euler.z);
    }
}

