package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.bones.PivotBone;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.math.ModMatrix4f;
import com.zigythebird.playeranimcore.math.Vec3f;
import com.zigythebird.playeranimcore.util.MatrixUtil;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

public class VerticalAimHelperTest {

    @Test
    @DisplayName("VerticalAimHelper dispatches ARMS_PIVOT vs THRUST_SINGLE_ARM cleanly across HitTypes")
    public void testAttackPitchResolutionAndSum() {
        for (float pitchDeg : new float[]{-85.0f, -60.0f, -25.0f, 0.0f, 25.0f, 60.0f, 89.0f}) {
            float slashSpine = VerticalAimHelper.resolveAttackSpineTargetPitch(pitchDeg, HitType.SLASH);
            float slashArm = VerticalAimHelper.resolveAttackArmTargetPitch(pitchDeg, HitType.SLASH);
            VerticalAimHelper.VerticalAimSolution slashSol = VerticalAimHelper.computeAttackSolution(slashSpine, slashArm, HitType.SLASH);
            float totalSlashPitch = slashSol.bodyRotX() + slashSol.torsoRotX() + slashSol.armsPitchRad();
            Assertions.assertEquals(Math.toRadians(pitchDeg), totalSlashPitch, 1.0E-4f);
            Assertions.assertEquals(0.0f, slashSol.legacyArmEulerRotX(), 1.0E-5f);
            Assertions.assertEquals(0.0f, slashSol.thrustSingleArmPitchRad(), 1.0E-5f);

            float thrustSpine = VerticalAimHelper.resolveAttackSpineTargetPitch(pitchDeg, HitType.THRUST);
            float thrustArm = VerticalAimHelper.resolveAttackArmTargetPitch(pitchDeg, HitType.THRUST);
            Assertions.assertTrue(Math.abs(thrustArm) <= VerticalAimHelper.THRUST_SPINE_THRESHOLD_DEGREES + 1.0E-4f);
            if (Math.abs(pitchDeg) <= VerticalAimHelper.THRUST_SPINE_THRESHOLD_DEGREES) {
                Assertions.assertEquals(0.0f, thrustSpine, 1.0E-4f);
            }
            VerticalAimHelper.VerticalAimSolution thrustSol = VerticalAimHelper.computeAttackSolution(thrustSpine, thrustArm, HitType.THRUST);
            Assertions.assertEquals(0.0f, thrustSol.armsPitchRad(), 1.0E-5f);
            float totalThrustPitch = thrustSol.bodyRotX() + thrustSol.torsoRotX()
                    + thrustSol.legacyArmEulerRotX() + thrustSol.thrustSingleArmPitchRad();
            Assertions.assertEquals(Math.toRadians(pitchDeg), totalThrustPitch, 1.0E-4f);
        }

        Assertions.assertEquals(HitType.VerticalAimMode.ARMS_PIVOT, HitType.SLASH.getVerticalAimMode());
        Assertions.assertEquals(HitType.VerticalAimMode.THRUST_SINGLE_ARM, HitType.THRUST.getVerticalAimMode());
        Assertions.assertEquals(HitType.VerticalAimMode.LOCKED, HitType.SLAM.getVerticalAimMode());
        Assertions.assertEquals(HitType.VerticalAimMode.LOCKED, HitType.SPIN.getVerticalAimMode());

        Assertions.assertEquals(0.0f, VerticalAimHelper.resolveAttackSpineTargetPitch(45.0f, HitType.SLAM));
        Assertions.assertEquals(0.0f, VerticalAimHelper.resolveAttackArmTargetPitch(45.0f, HitType.SLAM));
        Assertions.assertEquals(0.0f, VerticalAimHelper.resolveAttackArmTargetPitch(-45.0f, HitType.SPIN));
        Assertions.assertEquals(30.0f, VerticalAimHelper.resolveAttackArmTargetPitch(30.0f, HitType.ON_HIT));

        PlayerAnimBone rightArm = new PlayerAnimBone("right_arm");
        float animX = (float) Math.toRadians(-90.0);
        float animY = (float) Math.toRadians(10.0);
        float animZ = (float) Math.toRadians(-15.0);
        float thrustPitch = (float) Math.toRadians(25.0);
        rightArm.updateRotation(animX, animY, animZ);
        VerticalAimHelper.applyThrustSingleArmPitch(rightArm, thrustPitch);

        Matrix3f expectedThrust = new Quaternionf()
                .rotationY(-thrustPitch)
                .mul(new Quaternionf().rotationXYZ(animX, animY, animZ))
                .get(new Matrix3f());
        Matrix3f actualThrust = new Quaternionf()
                .rotationXYZ(rightArm.getRotX(), rightArm.getRotY(), rightArm.getRotZ())
                .get(new Matrix3f());
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                Assertions.assertEquals(expectedThrust.get(col, row), actualThrust.get(col, row), 1.0E-4f);
            }
        }
    }

    @Test
    @DisplayName("VerticalAimHelper composes parent-space pitch onto PivotBone arms without gimbal distortion")
    public void testParentSpaceArmsPivotComposition() {
        double[][] cases = {
                {-35.0, 70.0, -20.0, 45.0},
                {25.0, 90.0, -15.0, -50.0},
                {-10.0, -90.0, 40.0, 60.0},
                {0.0, 0.0, 0.0, -75.0}
        };

        for (double[] angles : cases) {
            PivotBone arms = new PivotBone(VerticalAimHelper.HNS_ARMS_BONE, new Vec3f(0.0f, 22.0f, 0.0f));
            float animX = (float) Math.toRadians(angles[0]);
            float animY = (float) Math.toRadians(angles[1]);
            float animZ = (float) Math.toRadians(angles[2]);
            float aimPitch = (float) Math.toRadians(angles[3]);

            arms.updateRotation(animX, animY, animZ);
            VerticalAimHelper.applyArmsPitchToPivotBone(arms, aimPitch);

            Matrix3f expected = new Quaternionf()
                    .rotationX(aimPitch)
                    .rotateZYX(animZ, animY, animX)
                    .get(new Matrix3f());

            ModMatrix4f palMatrix = new ModMatrix4f();
            MatrixUtil.rotateMatrixAroundBone(palMatrix, arms);
            Matrix3f actualPal = new Matrix3f(
                    palMatrix.m00(), palMatrix.m01(), palMatrix.m02(),
                    palMatrix.m10(), palMatrix.m11(), palMatrix.m12(),
                    palMatrix.m20(), palMatrix.m21(), palMatrix.m22()
            );

            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    Assertions.assertEquals(expected.get(col, row), actualPal.get(col, row), 1.0E-4f);
                }
            }
        }
    }
}
