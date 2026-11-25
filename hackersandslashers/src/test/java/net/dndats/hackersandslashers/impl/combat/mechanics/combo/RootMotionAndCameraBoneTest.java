package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.animations.modifiers.FirstPersonBoneCameraModifier;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.RootMotionHelper;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.TreeMap;

public class RootMotionAndCameraBoneTest {

    @Test
    @DisplayName("RootMotionHelper pitches forward root motion along camera pitch only when followCameraPitch is enabled")
    public void testRootMotionFollowCameraPitch() {
        TreeMap<Float, AnimationTimelineCache.RootMotionData> timeline = new TreeMap<>();
        AnimationTimelineCache.RootMotionData start = new AnimationTimelineCache.RootMotionData();
        start.xTranslation = 0.0f;
        start.yTranslation = 0.0f;
        start.zTranslation = 0.0f;
        AnimationTimelineCache.RootMotionData end = new AnimationTimelineCache.RootMotionData();
        end.xTranslation = 0.0f;
        end.yTranslation = 0.0f;
        end.zTranslation = 1.0f;
        timeline.put(0.0f, start);
        timeline.put(1.0f, end);

        Vec3 flatDelta = RootMotionHelper.computeWorldDelta(timeline, 0.0f, 1.0f, 0.0f, -45.0f, false);
        Assertions.assertEquals(0.0, flatDelta.x, 1.0E-4);
        Assertions.assertEquals(0.0, flatDelta.y, 1.0E-4);
        Assertions.assertEquals(1.0, flatDelta.z, 1.0E-4);

        // Looking up (-45 deg pitch) at yaw 0 (+Z forward) moves forward AND up
        Vec3 upDelta = RootMotionHelper.computeWorldDelta(timeline, 0.0f, 1.0f, 0.0f, -45.0f, true);
        Assertions.assertEquals(0.0, upDelta.x, 1.0E-4);
        Assertions.assertEquals(Math.sin(Math.toRadians(45.0)), upDelta.y, 1.0E-4);
        Assertions.assertEquals(Math.cos(Math.toRadians(45.0)), upDelta.z, 1.0E-4);

        // Looking down (+45 deg pitch) while facing West (+90 deg yaw -> -X) moves down AND -X
        Vec3 downWestDelta = RootMotionHelper.computeWorldDelta(timeline, 0.0f, 1.0f, 90.0f, 45.0f, true);
        Assertions.assertEquals(-Math.cos(Math.toRadians(45.0)), downWestDelta.x, 1.0E-4);
        Assertions.assertEquals(-Math.sin(Math.toRadians(45.0)), downWestDelta.y, 1.0E-4);
        Assertions.assertEquals(0.0, downWestDelta.z, 1.0E-4);
    }

    @Test
    @DisplayName("HitType routes root motion policy by attack type, unifies legacy smash/blunt into SLAM, and scales Jump Boost takeoff speed")
    public void testHitTypeRootMotionPolicyVerticalAnalysisAndJumpBoost() {
        Assertions.assertTrue(HitType.SLASH.followsCameraPitch());
        Assertions.assertTrue(HitType.THRUST.followsCameraPitch());
        Assertions.assertTrue(HitType.ON_HIT.followsCameraPitch());
        Assertions.assertFalse(HitType.SLAM.followsCameraPitch());
        Assertions.assertTrue(HitType.SLAM.usesGroundedJumpPhysics());
        Assertions.assertFalse(HitType.SLASH.usesGroundedJumpPhysics());

        Assertions.assertEquals(HitType.SLAM, HitType.fromString("smash"));
        Assertions.assertEquals(HitType.SLAM, HitType.fromString("BLUNT"));
        Assertions.assertEquals(HitType.SLAM, HitType.inferFromMoveId("hackersandslashers:hnsattack_dual_handed_smash_rightswing"));
        Assertions.assertEquals(HitType.SLAM, HitType.inferFromMoveId("hackersandslashers:bash"));

        TreeMap<Float, AnimationTimelineCache.RootMotionData> slamTimeline = new TreeMap<>();
        AnimationTimelineCache.RootMotionData t0 = new AnimationTimelineCache.RootMotionData();
        t0.yTranslation = 0.0f;
        AnimationTimelineCache.RootMotionData tApex = new AnimationTimelineCache.RootMotionData();
        tApex.yTranslation = 1.25f;
        AnimationTimelineCache.RootMotionData tEnd = new AnimationTimelineCache.RootMotionData();
        tEnd.yTranslation = 0.0f;
        slamTimeline.put(0.0f, t0);
        slamTimeline.put(0.5f, tApex);
        slamTimeline.put(0.7f, tEnd);

        RootMotionHelper.VerticalJumpMetadata meta = RootMotionHelper.analyzeVerticalJump(slamTimeline);
        Assertions.assertTrue(meta.hasVerticalJump());
        Assertions.assertEquals(0.5f, meta.apexTime(), 1.0E-4f);
        Assertions.assertEquals(1.25f, meta.animApexHeight(), 1.0E-4f);
        Assertions.assertEquals(0.0f, RootMotionHelper.computeClimbProgress(slamTimeline, 0.0f, meta), 1.0E-4f);
        Assertions.assertEquals(1.0f, RootMotionHelper.computeClimbProgress(slamTimeline, 0.5f, meta), 1.0E-4f);
        Assertions.assertEquals(0.0f, RootMotionHelper.computeDescentProgress(slamTimeline, 0.5f, meta), 1.0E-4f);
        Assertions.assertEquals(1.0f, RootMotionHelper.computeDescentProgress(slamTimeline, 0.7f, meta), 1.0E-4f);

        Assertions.assertEquals(1.0f, CombatHelper.computeJumpTakeoffSpeed(0.42f, 0), 1.0E-4f);
        Assertions.assertTrue(CombatHelper.computeJumpTakeoffSpeed(0.42f, 2) < 0.75f);
        Assertions.assertEquals(0.25f, CombatHelper.computeJumpTakeoffSpeed(0.42f, 20), 1.0E-4f);
    }

    @Test
    @DisplayName("AnimationTimelineCache detects first_person_camera bone presence and position keyframes")
    public void testFirstPersonCameraMetaDetection() {
        String noCam = """
                {
                  "animations": {
                    "anim_none": {
                      "bones": {
                        "head": { "rotation": { "0.0": [0, 0, 0] } }
                      }
                    }
                  }
                }
                """;
        AnimationTimelineCache.FirstPersonCameraMeta metaNone = AnimationTimelineCache.parseFirstPersonCameraMeta(
                JsonParser.parseString(noCam).getAsJsonObject(), "anim_none");
        Assertions.assertFalse(metaNone.hasCameraBone());
        Assertions.assertFalse(metaNone.hasPositionKeyframes());

        String rotOnly = """
                {
                  "animations": {
                    "anim_rot_only": {
                      "bones": {
                        "first_person_camera": { "rotation": { "0.0": [0, 0, 0], "0.2": [-15, 25, 10] } }
                      }
                    }
                  }
                }
                """;
        AnimationTimelineCache.FirstPersonCameraMeta metaRotOnly = AnimationTimelineCache.parseFirstPersonCameraMeta(
                JsonParser.parseString(rotOnly).getAsJsonObject(), "anim_rot_only");
        Assertions.assertTrue(metaRotOnly.hasCameraBone());
        Assertions.assertFalse(metaRotOnly.hasPositionKeyframes());

        String withPos = """
                {
                  "animations": {
                    "anim_with_pos": {
                      "bones": {
                        "first_person_camera": {
                          "rotation": { "0.0": [0, 0, 0] },
                          "position": { "0.0": [0, 0, 0], "0.2": [0, 4, -8] }
                        }
                      }
                    }
                  }
                }
                """;
        AnimationTimelineCache.FirstPersonCameraMeta metaWithPos = AnimationTimelineCache.parseFirstPersonCameraMeta(
                JsonParser.parseString(withPos).getAsJsonObject(), "anim_with_pos");
        Assertions.assertTrue(metaWithPos.hasCameraBone());
        Assertions.assertTrue(metaWithPos.hasPositionKeyframes());
    }

    @Test
    @DisplayName("FirstPersonBoneCameraModifier composes parent-child bone rotations and respects position keyframe gating")
    public void testFirstPersonBoneCameraMath() {
        // Pure camera bone pitch down (+30), yaw right (+45), roll left (+20 deg -> camera roll -20 deg)
        Vector3f pitchOnly = FirstPersonBoneCameraModifier.composeCameraEulerDegrees(
                0, 0, 0, 0, 0, 0, (float) Math.toRadians(30.0), 0, 0);
        Assertions.assertEquals(30.0f, pitchOnly.x, 1.0E-3f);
        Assertions.assertEquals(0.0f, pitchOnly.y, 1.0E-3f);
        Assertions.assertEquals(0.0f, pitchOnly.z, 1.0E-3f);

        Vector3f yawOnly = FirstPersonBoneCameraModifier.composeCameraEulerDegrees(
                0, 0, 0, 0, 0, 0, 0, (float) Math.toRadians(45.0), 0);
        Assertions.assertEquals(45.0f, yawOnly.y, 1.0E-3f);

        Vector3f rollLeft = FirstPersonBoneCameraModifier.composeCameraEulerDegrees(
                0, 0, 0, 0, 0, 0, 0, 0, (float) Math.toRadians(20.0));
        Assertions.assertEquals(-20.0f, rollLeft.z, 1.0E-3f);

        // Body turns right 90 deg, cam pitches up 45 deg -> zero phantom roll
        Vector3f composed = FirstPersonBoneCameraModifier.composeCameraEulerDegrees(
                0, (float) Math.toRadians(90.0), 0,
                0, 0, 0,
                (float) Math.toRadians(-45.0), 0, 0);
        Assertions.assertEquals(-45.0f, composed.x, 1.0E-3f);
        Assertions.assertEquals(90.0f, composed.y, 1.0E-3f);
        Assertions.assertEquals(0.0f, composed.z, 1.0E-3f);

        // Counter-rotating head cancels body yaw twist
        Vector3f canceled = FirstPersonBoneCameraModifier.composeCameraEulerDegrees(
                0, (float) Math.toRadians(-40.0), 0,
                0, (float) Math.toRadians(40.0), 0,
                0, 0, 0);
        Assertions.assertEquals(0.0f, canceled.x, 1.0E-3f);
        Assertions.assertEquals(0.0f, canceled.y, 1.0E-3f);
        Assertions.assertEquals(0.0f, canceled.z, 1.0E-3f);

        // Without position keyframes: only Y from body + head, X and Z zeroed
        Vector3f yOnlyOffset = FirstPersonBoneCameraModifier.composeCameraLocalOffset(
                false,
                8.0f, 4.0f, -12.0f, 0, 0, 0,
                -4.0f, 4.0f, -6.0f, 0, 0, 0,
                0, 0, 0);
        Assertions.assertEquals(0.0f, yOnlyOffset.x, 1.0E-4f);
        Assertions.assertEquals(0.5f, yOnlyOffset.y, 1.0E-4f);
        Assertions.assertEquals(0.0f, yOnlyOffset.z, 1.0E-4f);

        // With position keyframes: body rotated +90 deg right turns cam forward (-16 Z = +1 block forward) into +1 block right
        Vector3f fullOffset = FirstPersonBoneCameraModifier.composeCameraLocalOffset(
                true,
                0, 0, 0, 0, (float) Math.toRadians(90.0), 0,
                0, 0, 0, 0, 0, 0,
                0, 0, -16.0f);
        Assertions.assertEquals(1.0f, fullOffset.x, 1.0E-4f);
        Assertions.assertEquals(0.0f, fullOffset.y, 1.0E-4f);
        Assertions.assertEquals(0.0f, fullOffset.z, 1.0E-4f);
    }
}
