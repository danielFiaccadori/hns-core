package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.math.Vec3f;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public class HnSPlayerAttackController extends PlayerAnimationController {

    public final DynamicAttackSpeedModifier speedModifier;
    public final MirrorModifier mirrorModifier;
    public ResourceLocation currentAnim = null;
    public boolean isCancelling = false;
    public int fadeOutTicks = 0;
    public float smoothPitch = 0f;

    // ─── Aim-Following Tuning Constants ──────────────────────────────────────────
    //
    // These values control how much the upper body bends to follow the crosshair
    // vertically during attack animations. References: Vermintide 2, Chivalry 2.
    //
    // BODY_FACTOR + TORSO_FACTOR = total proportion absorbed by the spine.
    // The remainder (1 - sum) goes to the arms, pointing the weapon at the crosshair.
    // ──────────────────────────────────────────────────────────────────────────────

    /**
     * Maximum vertical bend angle (in degrees). Beyond this, the soft-clamp
     * smooths the rotation.
     */
    private static final float MAX_VERTICAL_AIM_DEGREES = 85.0f;

    /** Fraction of pitch absorbed by the "body" bone (hips/lower spine). */
    private static final float BODY_FACTOR = 0.50f;

    /** Fraction of pitch absorbed by the "torso" bone (chest/shoulders). */
    private static final float TORSO_FACTOR = 0.20f;

    /**
     * Leg compensation when looking down (counter-weight to avoid "floating").
     */
    private static final float LEG_DOWN_FACTOR = 0.25f;

    /**
     * Leg compensation when looking up (slight counter-weight for stability).
     */
    private static final float LEG_UP_FACTOR = 0.10f;

    /**
     * Smooth soft-clamp based on smoothstep.
     * Instead of abruptly cutting the pitch at the limit, it gradually decelerates,
     * allowing a ~20% compressed overshoot. This prevents visual "snapping"
     * when the player crosses the max angle quickly.
     *
     * @param value the input value (pitch in radians)
     * @param limit the soft limit (MAX_VERTICAL_AIM_DEGREES converted to rad)
     * @return the value with soft-clamp applied
     */
    private static float softClamp(float value, float limit) {
        float abs = Math.abs(value);
        if (abs <= limit)
            return value;

        float sign = Math.signum(value);
        float excess = abs - limit;
        float maxExcess = (float) Math.toRadians(90.0) - limit;

        // Avoid division by zero in edge cases
        if (maxExcess <= 0.0001f)
            return sign * limit;

        float t = Math.min(excess / maxExcess, 1.0f);

        // Smoothstep: compresses excess into 20% extra limit
        // 3t² - 2t³ creates a smooth deceleration S-curve
        float dampened = limit + (limit * 0.2f) * (3.0f * t * t - 2.0f * t * t * t);
        return sign * dampened;
    }

    public HnSPlayerAttackController(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> {
            if (!controller.isActive())
                return PlayState.STOP;
            return PlayState.CONTINUE;
        });
        // Spine Bending Modifier: This modifier dynamically adds Euler rotation offsets to the spine, legs, and arms
        // to make the character's body naturally lean into the aim pitch, applying smooth damping and constraints.
        AdjustmentModifier adjustmentModifier = new AdjustmentModifier((partName) -> {
            if (this.isCancelling)
                return Optional.of(new AdjustmentModifier.PartModifier(
                        new com.zigythebird.playeranimcore.math.Vec3f(0, 0, 0),
                        com.zigythebird.playeranimcore.math.Vec3f.ZERO,
                        com.zigythebird.playeranimcore.math.Vec3f.ZERO));

            float rotX = 0;
            float rotY = 0;
            float rotZ = 0;
            float posX = 0;
            float posY = 0;
            float posZ = 0;

            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float targetPitch = player.getViewXRot(partialTicks);

            ClientCombatState state = ComboManager.getState(player);
            if (state != null && state.currentMoveId != null) {
                net.dndats.hackersandslashers.datapacks.models.MoveDefinition currentMove = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.INSTANCE.getMove(state.currentMoveId);
                if (currentMove != null) {
                    if (currentMove.hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.SLAM || currentMove.hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.SMASH) {
                        HnSPlayerAttackController.this.smoothPitch = 0f;
                        return Optional.of(new AdjustmentModifier.PartModifier(
                                com.zigythebird.playeranimcore.math.Vec3f.ZERO,
                                com.zigythebird.playeranimcore.math.Vec3f.ZERO,
                                com.zigythebird.playeranimcore.math.Vec3f.ZERO));
                    } else if (currentMove.hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.THRUST || currentMove.hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.SLASH) {
                        // Spine Bend Deadzone: The arm modifier (CrosshairAimModifier) handles the first 35 degrees.
                        // The spine only bends to absorb the excess pitch beyond 35 degrees.
                        float limit = 35.0f;
                        if (targetPitch > limit) {
                            targetPitch = targetPitch - limit;
                        } else if (targetPitch < -limit) {
                            targetPitch = targetPitch + limit;
                        } else {
                            targetPitch = 0f;
                        }
                    } else {
                        targetPitch = 0f;
                    }
                }
            }

            HnSPlayerAttackController.this.smoothPitch = Mth.lerp(0.15f, HnSPlayerAttackController.this.smoothPitch, targetPitch);
            float pitchRad = (float) Math.toRadians(HnSPlayerAttackController.this.smoothPitch);

            // Soft-clamp: limits vertical bend with smooth deceleration at extremes
            float maxBendRad = (float) Math.toRadians(MAX_VERTICAL_AIM_DEGREES);
            float clampedPitch = softClamp(pitchRad, maxBendRad);

            float totalSpineBend = (clampedPitch * BODY_FACTOR) + (clampedPitch * TORSO_FACTOR);
            
            // Look down factor (0 to 1) for the crouching animation
            float lookDownFactor = Math.max(0, clampedPitch) / maxBendRad;

            switch (partName) {
                case "body" -> {
                    rotX = clampedPitch * BODY_FACTOR;
                    
                    // If looking down, move hips back (+Z) and slightly lower (+Y)
                    posZ = lookDownFactor * 4.0f;
                    posY = lookDownFactor * 1.5f;
                }

                case "torso" -> {
                    rotX = clampedPitch * TORSO_FACTOR;
                }

                case "head" -> {
                    rotX = clampedPitch - totalSpineBend;
                }

                case "right_arm", "left_arm", "right_item", "left_item" -> {
                    // For THRUST and SLASH, CrosshairAimModifier takes over right_arm handling via Quaternions
                    // but we still let AdjustmentModifier apply generic body-following pitch offsets to the arms.
                    rotX = pitchRad - totalSpineBend;
                }
                
                case "right_leg", "left_leg" -> {
                    // Compensate for body rotation by applying a slight inverse rotation
                    rotX = -clampedPitch * LEG_DOWN_FACTOR;
                    
                    // Move legs forward (-Z) and slightly up (-Y) to flex the knees
                    posZ = lookDownFactor * -4.0f;
                    posY = lookDownFactor * -1.5f;
                }
            }

            return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(rotX, 0, 0), // Rotation
                    Vec3f.ZERO,            // Scale (0 additive)
                    new Vec3f(posX, posY, posZ))); // Offset (Position)
        });

        this.addModifierBefore(adjustmentModifier);

        this.speedModifier = new DynamicAttackSpeedModifier(1.0F);
        this.mirrorModifier = new MirrorModifier();

        this.mirrorModifier.enabled = false;

        this.addModifierLast(this.speedModifier);
        this.addModifierBefore(this.mirrorModifier);

        this.addModifierLast(new BodyAlignmentModifier(player));
        this.addModifierLast(new RidingLegBlocker(player));
        this.addModifierLast(new WeaponReachModifier(player));
        this.addModifierLast(new CrosshairAimModifier(player));
        this.addModifierLast(new CameraHeightSyncModifier(player));
        this.addModifierLast(
                new AnimationSoundModifier(() -> this.currentAnim, () -> this.speedModifier.getDynamicSpeed()));
    }

    @Override
    public boolean replaceAnimationWithFade(
            com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier fadeModifier,
            ResourceLocation resourceLocation) {
        if (resourceLocation != null && resourceLocation.getPath().equals("idle")) {
            this.isCancelling = true;
        } else {
            this.isCancelling = false;
            this.currentAnim = resourceLocation;
        }
        return super.replaceAnimationWithFade(fadeModifier, resourceLocation);
    }

    public static class BodyAlignmentModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        public BodyAlignmentModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public void setupAnim(AnimationData state) {
            super.setupAnim(state);
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            boolean isCombatMode = ItemHelper.isHoldingParryItem(player) && !player.isPassenger();

            if (!isCombatMode)
                return bone;

            ClientCombatState state = ComboManager.getState(player);
            if (state != null && state.currentMoveId != null) {
                net.dndats.hackersandslashers.datapacks.models.MoveDefinition currentMove = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.INSTANCE.getMove(state.currentMoveId);
                if (currentMove != null && (currentMove.hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.SLAM || currentMove.hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.SMASH)) {
                    return bone;
                }
            }

            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

            float bodyYaw = Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot);

            float headYaw = player.getViewYRot(partialTicks);
            float headPitch = player.getViewXRot(partialTicks);

            float netHeadYaw = Mth.wrapDegrees(headYaw - bodyYaw);

            float netHeadYawRad = (float) Math.toRadians(netHeadYaw);
            float headPitchRad = (float) Math.toRadians(headPitch);

            switch (bone.getName()) {
                case "body" -> {

                }

                // case "head" -> {
                // bone.setRotY(netHeadYawRad);
                // bone.setRotX(headPitchRad);
                // }

                case "right_leg", "left_leg" -> {
                    float maxLegRotation = (float) Math.toRadians(50);
                    float clampedYawDiff = Mth.clamp(netHeadYawRad, -maxLegRotation, maxLegRotation);

                    // Isso ajuda as pernas a não cruzarem estranho se o corpo girar
                    bone.setRotY(bone.getRotY() - clampedYawDiff);
                }
            }

            return bone;
        }
    }

    public static class RidingLegBlocker extends AbstractModifier {
        private final AbstractClientPlayer player;

        public RidingLegBlocker(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            if (!player.isPassenger())
                return bone;

            String name = bone.getName();
            if (name.equals("right_leg")) {
                bone.setRotX(-1.4137167F);
                bone.setRotY(0.31415927F);
                bone.setRotZ(0.07853982F);
            } else if (name.equals("left_leg")) {
                bone.setRotX(-1.4137167F);
                bone.setRotY(-0.31415927F);
                bone.setRotZ(-0.07853982F);
            }

            return bone;
        }
    }

    public static class WeaponReachModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        public WeaponReachModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public void setupAnim(AnimationData stateData) {
            super.setupAnim(stateData);

            ClientCombatState state = ComboManager.getState(player);

            // Se não estamos atacando, ou se a janela já passou/não começou, encolhemos
            // suavemente
            if (state.currentMoveId == null || !state.firedInstructions.contains("attack_window_start")
                    || state.firedInstructions.contains("attack_window_end")) {
                state.currentWeaponReachScale = Mth.lerp(0.4f, state.currentWeaponReachScale, 0.0f);
                return;
            }

            float start = -1;
            float end = -1;

            net.dndats.hackersandslashers.datapacks.models.MoveDefinition move = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader
                    .getMove(state.currentMoveId);
            if (move != null) {
                if (move.attackWindowStart != null && move.attackWindowEnd != null) {
                    start = move.attackWindowStart;
                    end = move.attackWindowEnd;
                } else if (move.animation != null) {
                    String animId = move.animation.replace("hackersandslashers:", "");
                    var timeline = net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache
                            .getTimeline(animId);
                    if (timeline != null) {
                        for (var entry : timeline.entrySet()) {
                            if ("attack_window_start".equals(entry.getValue()))
                                start = entry.getKey();
                            if ("attack_window_end".equals(entry.getValue()))
                                end = entry.getKey();
                        }
                    }
                }
            } else {
                String animId = state.currentMoveId.replace("hackersandslashers:", "");
                var timeline = net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache
                        .getTimeline(animId);
                if (timeline != null) {
                    for (var entry : timeline.entrySet()) {
                        if ("attack_window_start".equals(entry.getValue()))
                            start = entry.getKey();
                        if ("attack_window_end".equals(entry.getValue()))
                            end = entry.getKey();
                    }
                }
            }

            if (start != -1 && end != -1 && end > start) {
                float current = state.currentAnimationTimeSeconds;
                float progress = (current - start) / (end - start);
                progress = Mth.clamp(progress, 0.0f, 1.0f);

                // Curva Sine: 0.0 no start, 1.0 no meio (pico), 0.0 no end
                float curve = (float) Math.sin(progress * Math.PI);

                double reachAttribute = player
                        .getAttributeValue(net.dndats.hackersandslashers.common.setup.ModAttributes.ATTACK_REACH);
                ItemStack weapon = net.dndats.hackersandslashers.utils.helper.PlayerHelper.getLastAttackItem(player);
                if (weapon == null || weapon.isEmpty()) {
                    weapon = player.getMainHandItem();
                }

                float weaponLength = net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache
                        .getAnalysis(weapon).modelLength;
                float maxScaleAddition = 0.0f;
                if (weaponLength > 0.01f) {
                    maxScaleAddition = (float) (reachAttribute / weaponLength);
                }

                state.currentWeaponReachScale = maxScaleAddition * curve;
            } else {
                // Fallback (se por acaso a timeline não for lida)
                state.currentWeaponReachScale = Mth.lerp(0.3f, state.currentWeaponReachScale, 0.5f);
            }
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            String name = bone.getName();
            if (name.equals("right_item") || name.equals("left_item")) {
                ClientCombatState state = ComboManager.getState(player);
                if (state.currentWeaponReachScale > 0.001f) {
                    boolean isLeftHand = name.equals("left_item");
                    boolean shouldScale = true;

                    var currentStep = net.dndats.hackersandslashers.utils.helper.PlayerHelper.lastComboStep(player);
                    if (currentStep != null && currentStep.usedHand != null) {
                        if (currentStep.usedHand == net.dndats.hackersandslashers.datapacks.enums.UsedHand.RIGHT
                                && isLeftHand) {
                            shouldScale = false;
                        } else if (currentStep.usedHand == net.dndats.hackersandslashers.datapacks.enums.UsedHand.LEFT
                                && !isLeftHand) {
                            shouldScale = false;
                        }
                    } else {
                        boolean lastAttackLeft = net.dndats.hackersandslashers.utils.helper.PlayerHelper
                                .wasLastAttackLeftHanded(player);
                        if (lastAttackLeft && !isLeftHand)
                            shouldScale = false;
                        if (!lastAttackLeft && isLeftHand)
                            shouldScale = false;
                    }

                    if (shouldScale) {
                        // Estica a arma no eixo Y, que é o padrão de comprimento no Minecraft
                        bone.setScaleY(bone.getScaleY() + state.currentWeaponReachScale);
                    }
                }
            }

            return bone;
        }
    }

    public static class CameraHeightSyncModifier extends AbstractModifier {
        private final AbstractClientPlayer player;
        private float bodyOffset = 0f;
        private float torsoOffset = 0f;

        public CameraHeightSyncModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public void setupAnim(AnimationData stateData) {
            super.setupAnim(stateData);
            bodyOffset = 0f;
            torsoOffset = 0f;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            String name = bone.getName();
            if (name.equals("body")) {
                ClientCombatState state = ComboManager.getState(player);
                float boneY = bone.getPosY();

                // Subtract the Y offset added by FirstPersonCameraModifier so the camera
                // doesn't jump
                if (Minecraft.getInstance().options.getCameraType().isFirstPerson() && state != null) {
                    boneY -= state.fpCameraYOffset;
                }

                float posYOffset = boneY / 16.0f;
                // A posição Z na animação (Blockbench) para frente é geralmente negativa (-Z).
                // Como nosso cálculo no Mixin espera valores positivos para ir para frente, invertemos aqui:
                float posZOffset = -bone.getPosZ() / 16.0f;
                float pitch = bone.getRotX();

                float distanceToHead = 0.75f;
                float rotYOffset = (float) ((Math.cos(pitch) - 1.0) * distanceToHead);
                float rotZOffset = (float) (Math.sin(pitch) * distanceToHead);

                if (state != null) {
                    if (state.currentRootMotionAnim != null) {
                        // Physical Root Motion is ACTIVE: ignore Visual Camera Sync to prevent double
                        // jump.
                        state.currentCameraYOffset = 0f;
                        state.currentCameraZOffset = 0f;
                    } else {
                        // Physical Root Motion is OFF: apply Visual Camera Sync!
                        state.currentCameraYOffset = posYOffset + rotYOffset;
                        state.currentCameraZOffset = posZOffset + rotZOffset;
                        state.lastCameraOffsetUpdateTick = player.tickCount;
                    }
                }
            }

            return bone;
        }
    }

    /**
     * CrosshairAimModifier:
     * This modifier is specifically responsible for rotating the arm bone using Quaternions
     * to perfectly track the crosshair (up to a 35-degree threshold).
     * By using Quaternions, it prevents Gimbal Lock and preserves the exact twists (roll)
     * of the original attack animation pose. Any pitch beyond 35 degrees is naturally
     * handled by the spine bend in AdjustmentModifier to prevent breaking the shoulder.
     */
    public static class CrosshairAimModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        public CrosshairAimModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
            super.get3DTransform(bone);

            if (!bone.getName().equals("right_arm")) {
                return bone;
            }

            ClientCombatState state = ComboManager.getState(player);
            if (state == null || state.currentMoveId == null) {
                return bone;
            }

            net.dndats.hackersandslashers.datapacks.models.MoveDefinition currentMove = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.INSTANCE.getMove(state.currentMoveId);
            if (currentMove == null) {
                return bone;
            }

            // Only apply strict quaternion aiming to Thrusts and Slashes
            if (currentMove.hitType != net.dndats.hackersandslashers.datapacks.enums.HitType.THRUST && currentMove.hitType != net.dndats.hackersandslashers.datapacks.enums.HitType.SLASH) {
                return bone;
            }

            float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            float targetPitch = player.getViewXRot(partialTicks);
            
            // Clamp the arm tracking to 35 degrees to avoid detaching the shoulder.
            // The remainder of the pitch will be handled by the spine in AdjustmentModifier.
            targetPitch = Mth.clamp(targetPitch, -35.0f, 35.0f);
            
            float pitchRad = (float) Math.toRadians(targetPitch);

            // Create quaternion from the current animation pose (Euler XYZ)
            org.joml.Quaternionf poseQuat = new org.joml.Quaternionf().rotationXYZ(bone.getRotX(), bone.getRotY(), bone.getRotZ());

            // Create aim quaternion (Parent-space approach).
            // Rotates on the Y axis to map vertical camera pitch to arm pitch.
            // Inverted pitchRad to correctly map "look up" to moving the arm up.
            org.joml.Quaternionf aimQuat = new org.joml.Quaternionf().rotationY(-pitchRad);

            // Multiply aim by pose (post-multiplication) to combine while preserving orientation
            aimQuat.mul(poseQuat);

            // Extract the new Euler angles safely
            org.joml.Vector3f euler = aimQuat.getEulerAnglesXYZ(new org.joml.Vector3f());

            bone.setRotX(euler.x);
            bone.setRotY(euler.y);
            bone.setRotZ(euler.z);

            return bone;
        }
    }
}
