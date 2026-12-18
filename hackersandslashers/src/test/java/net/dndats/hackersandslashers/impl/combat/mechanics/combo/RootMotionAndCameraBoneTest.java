package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
import com.zigythebird.playeranimcore.animation.layered.ModifierLayer;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.easing.EasingType;
import net.dndats.hackersandslashers.animations.modifiers.FirstPersonBoneCameraModifier;
import net.dndats.hackersandslashers.animations.modifiers.ShortestPathFadeModifier;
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
        Assertions.assertFalse(HitType.SPIN.followsCameraPitch());
        Assertions.assertTrue(HitType.SLAM.usesGroundedJumpPhysics());
        Assertions.assertTrue(HitType.SPIN.usesGroundedJumpPhysics());
        Assertions.assertFalse(HitType.SLASH.usesGroundedJumpPhysics());

        Assertions.assertTrue(HitType.SPIN.locksVerticalAim());
        Assertions.assertTrue(HitType.SPIN.locksBodyAlignment());
        Assertions.assertTrue(HitType.SPIN.locksTrailYaw());
        Assertions.assertTrue(HitType.SPIN.usesFirstPersonArcTrail());
        Assertions.assertTrue(HitType.SPIN.supportsTrailMirroring());
        Assertions.assertTrue(HitType.SPIN.supportsSweepingEdge());
        Assertions.assertEquals(18.0f, HitType.SPIN.computeDefaultTrailArcLength(3.0f), 1.0E-4f);
        Assertions.assertEquals(6.3f, HitType.SLASH.computeDefaultTrailArcLength(3.0f), 1.0E-4f);
        Assertions.assertEquals(3.0f, HitType.SLAM.computeDefaultTrailArcLength(3.0f), 1.0E-4f);

        Assertions.assertEquals(HitType.SPIN, HitType.fromString("spin"));
        Assertions.assertEquals(HitType.SPIN, HitType.inferFromMoveId("hackersandslashers:hnsattack_battleaxe_spin_rightswing"));
        Assertions.assertEquals(HitType.SPIN, HitType.inferFromMoveId("hackersandslashers:whirlwind_slash"));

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

    @Test
    @DisplayName("ShortestPathFadeModifier wraps multi-turn body rotations across 2*PI to prevent reverse rewind during fade")
    public void testShortestPathFadeWrapsSpinRotations() {
        // 397.5 deg -> 0 deg must wrap to +37.5 deg -> 0 deg (not -397.5 deg rewind)
        float aligned = ShortestPathFadeModifier.alignAngleToShortestPath(
                (float) Math.toRadians(397.5),
                0.0f
        );
        Assertions.assertEquals(37.5, Math.toDegrees(aligned), 1.0E-3);

        // -350 deg -> 0 deg wraps to +10 deg
        float negAligned = ShortestPathFadeModifier.alignAngleToShortestPath(
                (float) Math.toRadians(-350.0),
                0.0f
        );
        Assertions.assertEquals(10.0, Math.toDegrees(negAligned), 1.0E-3);

        // Full PAL ModifierLayer transition from 397.5 deg Y-spin + 350 deg X-roll + -340 deg Z-tilt into 0 deg idle
        IAnimation spinAnim = new StubAngleAnimation(
                (float) Math.toRadians(350.0),
                (float) Math.toRadians(397.5),
                (float) Math.toRadians(-340.0)
        );
        IAnimation idleAnim = new StubAngleAnimation(0.0f, 0.0f, 0.0f);
        ModifierLayer<IAnimation> layer = new ModifierLayer<>(spinAnim);
        ShortestPathFadeModifier fade = ShortestPathFadeModifier.fadeIn(4, EasingType.LINEAR);
        layer.replaceAnimationWithFade(fade, idleAnim);
        layer.setupAnim(new AnimationData(0, 0.0f));
        layer.tick(new AnimationData(0, 0.0f));
        layer.tick(new AnimationData(0, 0.0f));
        layer.setupAnim(new AnimationData(0, 0.0f)); // progress = 2 / 4 = 0.5

        PlayerAnimBone result = layer.get3DTransform(new PlayerAnimBone("body"));
        Assertions.assertEquals(-5.0, Math.toDegrees(result.getRotX()), 1.0E-2);
        Assertions.assertEquals(18.75, Math.toDegrees(result.getRotY()), 1.0E-2);
        Assertions.assertEquals(10.0, Math.toDegrees(result.getRotZ()), 1.0E-2);
    }

    @Test
    @DisplayName("RootMotionHelper preserves instantaneous exit velocity at translationEndTime across trailing hold frames")
    public void testExitMomentumComputation() {
        // 1. Linear lunge from 0.0s to 0.4s (+2.0 blocks forward Z), followed by static hold until 0.8s
        TreeMap<Float, AnimationTimelineCache.RootMotionData> linearHold = new TreeMap<>();
        AnimationTimelineCache.RootMotionData k0 = new AnimationTimelineCache.RootMotionData();
        k0.zTranslation = 0.0f;
        k0.positionEasing = "linear";
        AnimationTimelineCache.RootMotionData k1 = new AnimationTimelineCache.RootMotionData();
        k1.zTranslation = 2.0f;
        k1.positionEasing = "linear";
        AnimationTimelineCache.RootMotionData k2 = new AnimationTimelineCache.RootMotionData();
        k2.zTranslation = 2.0f;
        linearHold.put(0.0f, k0);
        linearHold.put(0.4f, k1);
        linearHold.put(0.8f, k2);

        float translationEnd = RootMotionHelper.getTranslationEndTime(linearHold, 0.8f);
        Assertions.assertEquals(0.4f, translationEnd, 1.0E-4f);

        // Velocity per 1 tick (0.05s) at speed 1.0 is (2.0 / 0.4) * 0.05 = 0.25 blocks/tick
        Vec3 exitVel = RootMotionHelper.computeExitVelocity(linearHold, translationEnd, 0.05f, 0.0f, 0.0f, false);
        Assertions.assertEquals(0.0, exitVel.x, 1.0E-4);
        Assertions.assertEquals(0.25, exitVel.z, 1.0E-4);

        // Decelerating easeOutCubic approaching stop yields low exit velocity
        TreeMap<Float, AnimationTimelineCache.RootMotionData> easeOutStop = new TreeMap<>();
        AnimationTimelineCache.RootMotionData e0 = new AnimationTimelineCache.RootMotionData();
        e0.zTranslation = 0.0f;
        e0.positionEasing = "easeOutCubic";
        AnimationTimelineCache.RootMotionData e1 = new AnimationTimelineCache.RootMotionData();
        e1.zTranslation = 2.0f;
        e1.positionEasing = "easeOutCubic";
        easeOutStop.put(0.0f, e0);
        easeOutStop.put(0.4f, e1);

        Vec3 easeOutExit = RootMotionHelper.computeExitVelocity(easeOutStop, 0.4f, 0.05f, 0.0f, 0.0f, false);
        Assertions.assertTrue(easeOutExit.z < 0.05, "easeOutCubic ending smoothly should have small residual velocity");
        Assertions.assertTrue(exitVel.z > easeOutExit.z * 4.0, "Linear/impulsive motion must preserve significantly higher momentum than easeOut stop");
    }

    private record StubAngleAnimation(float bodyRotX, float bodyRotY, float bodyRotZ) implements IAnimation {
        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public void tick(AnimationData state) {
        }

        @Override
        public void setupAnim(AnimationData state) {
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            if ("body".equals(bone.getName())) {
                bone.setRotX(this.bodyRotX);
                bone.setRotY(this.bodyRotY);
                bone.setRotZ(this.bodyRotZ);
            }
            return bone;
        }
    }
}
