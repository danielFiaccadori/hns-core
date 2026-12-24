package net.dndats.hackersandslashers.utils.helper;

import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class AnimationMathHelper {

    private AnimationMathHelper() {}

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

