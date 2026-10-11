package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * First-person camera modifier that locks the animation body to the player's
 * head orientation, applies pivot correction, and adds subtle polish effects:
 * - Pitch dampening so arms stay in view when looking up/down
 * - Smooth crouch arm offset
 * - Idle breathing sway (gentle arm bob, Minecraft Dungeons style)
 * - Look momentum (arms lag very slightly behind camera movement)
 * - Volumetric obstacle pushback (backward linear retraction against frontal walls
 *   and inward arm tucking against lateral walls/pillars in stances)
 */
public class FirstPersonCameraModifier extends AbstractModifier {

    // ─── Pitch Dampening ────────────────────────────────────────────────────
    private static final float PITCH_DAMPEN = 0.85f;
    private static final float PIVOT_DISTANCE = 15f;

    // ─── Weapon Handling Data ───────────────────────────────────────────────
    public WeaponStatOverride.WeaponHandlingData handlingData = new WeaponStatOverride.WeaponHandlingData();

    // ─── Hardcoded configs ──────────────────────────────────────────────────
    private static final float CROUCH_SMOOTH_SPEED = 0.18f;
    private static final float BASE_BREATH_FREQ = 0.05f;
    private static final float ARM_OUTWARD_YAW_RAD = (float) Math.toRadians(10.0f);
    private static final float PUSHBACK_SMOOTH_SPEED = 0.35f;

    // ─── Smoothed State (persists between frames) ───────────────────────────
    private float smoothYawDiffRad = 0.0f;
    private float smoothPitchRad = 0.0f;
    private float prevSmoothYawDiffRad = 0.0f;
    private float prevSmoothPitchRad = 0.0f;
    private float smoothCrouchOffset = 0.0f;

    // ─── Obstacle Pushback State (backward & lateral tuck) ─────────────────
    private float targetPushbackBack = 0.0f;
    private float targetPushbackInward = 0.0f;
    private float smoothPushbackBack = 0.0f;
    private float smoothPushbackInward = 0.0f;
    private float prevSmoothPushbackBack = 0.0f;
    private float prevSmoothPushbackInward = 0.0f;
    private int lastTickCount = -1;

    /**
     * Volumetric cross-raycast in front and to the side of the player:
     * - Resolves frontal obstacles even when looking up/down (Image 1 fix)
     * - Resolves side obstacles when walking past walls/pillars (Image 2 fix)
     */
    private void updateObstaclePushback(AbstractClientPlayer player, boolean isAttacking) {
        if (isAttacking) {
            targetPushbackBack = 0.0f;
            targetPushbackInward = 0.0f;
            return;
        }

        ItemStack heldItem = player.getMainHandItem();
        float weaponLength = 0.0f;
        if (!heldItem.isEmpty()) {
            WeaponAnalyzerCache.WeaponAnalysis analysis = WeaponAnalyzerCache.getAnalysis(heldItem);
            if (analysis != null) {
                weaponLength = analysis.modelLength * analysis.modelScale;
            }
        }

        // Forward clearance distance needed to avoid weapon clipping
        float clearanceDistance = heldItem.isEmpty() ? 0.55f : (0.45f + Math.min(weaponLength, 2.5f) * 0.45f);
        float maxPushbackBack = heldItem.isEmpty() ? 0.35f : Math.min(0.70f, 0.40f + weaponLength * 0.15f);

        // Side clearance distance needed to avoid lateral clipping
        float sideClearance = heldItem.isEmpty() ? 0.45f : (0.50f + Math.min(weaponLength, 2.0f) * 0.15f);
        float maxPushbackInward = 0.28f;

        float yawRad = (float) Math.toRadians(player.getYRot());
        boolean isRightHand = player.getMainArm() == HumanoidArm.RIGHT;
        float armSide = isRightHand ? 1.0f : -1.0f;

        // Accurate horizontal vectors in Minecraft coordinate system:
        // +Z is South, -Z is North, +X is East, -X is West.
        Vec3 horizontalForward = new Vec3(-Math.sin(yawRad), 0, Math.cos(yawRad));
        Vec3 horizontalRight = new Vec3(-Math.cos(yawRad), 0, -Math.sin(yawRad));
        Vec3 weaponSideVec = horizontalRight.scale(armSide);

        Vec3 eyePos = player.getEyePosition();
        Vec3 chestPos = eyePos.subtract(0, 0.35, 0);
        Vec3 handPos = chestPos.add(weaponSideVec.scale(0.32));
        Vec3 lookVec = player.getViewVector(1.0f);

        // ── 1. Frontal Checks (View Direction + Body Forward Direction) ──────────
        double minForwardDist = clearanceDistance;

        // 1a. Eyes along lookVec
        if (lookVec.lengthSqr() > 1e-4) {
            Vec3 eyeEnd = eyePos.add(lookVec.scale(clearanceDistance));
            BlockHitResult eyeHit = player.level().clip(new ClipContext(eyePos, eyeEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (eyeHit.getType() == HitResult.Type.BLOCK) {
                minForwardDist = Math.min(minForwardDist, eyeHit.getLocation().distanceTo(eyePos));
            }

            // 1b. Hand along lookVec
            Vec3 handLookEnd = handPos.add(lookVec.scale(clearanceDistance));
            BlockHitResult handLookHit = player.level().clip(new ClipContext(handPos, handLookEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (handLookHit.getType() == HitResult.Type.BLOCK) {
                minForwardDist = Math.min(minForwardDist, handLookHit.getLocation().distanceTo(handPos));
            }
        }

        // 1c. Chest along horizontalForward (Fixes looking up/down against a wall - Image 1)
        Vec3 bodyForwardEnd = chestPos.add(horizontalForward.scale(clearanceDistance));
        BlockHitResult bodyHit = player.level().clip(new ClipContext(chestPos, bodyForwardEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (bodyHit.getType() == HitResult.Type.BLOCK) {
            minForwardDist = Math.min(minForwardDist, bodyHit.getLocation().distanceTo(chestPos));
        }

        // 1d. Hand along horizontalForward
        Vec3 handForwardEnd = handPos.add(horizontalForward.scale(clearanceDistance));
        BlockHitResult handForwardHit = player.level().clip(new ClipContext(handPos, handForwardEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (handForwardHit.getType() == HitResult.Type.BLOCK) {
            minForwardDist = Math.min(minForwardDist, handForwardHit.getLocation().distanceTo(handPos));
        }

        float forwardPenetration = 0.0f;
        if (minForwardDist < clearanceDistance) {
            forwardPenetration = (float) (clearanceDistance - minForwardDist);
        }

        // ── 2. Lateral Checks (Side / Diagonal Direction - Image 2 Fix) ─────────
        double minSideDist = sideClearance;

        // 2a. Direct lateral ray from chest towards weapon side
        Vec3 lateralEnd = chestPos.add(weaponSideVec.scale(sideClearance));
        BlockHitResult lateralHit = player.level().clip(new ClipContext(chestPos, lateralEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (lateralHit.getType() == HitResult.Type.BLOCK) {
            minSideDist = Math.min(minSideDist, lateralHit.getLocation().distanceTo(chestPos));
        }

        // 2b. Diagonal forward-lateral ray from chest
        Vec3 diagVec = horizontalForward.add(weaponSideVec).normalize();
        Vec3 diagEnd = chestPos.add(diagVec.scale(sideClearance * 1.15f));
        BlockHitResult diagHit = player.level().clip(new ClipContext(chestPos, diagEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (diagHit.getType() == HitResult.Type.BLOCK) {
            minSideDist = Math.min(minSideDist, diagHit.getLocation().distanceTo(chestPos));
        }

        // 2c. Lateral ray directly from the extended blade area
        Vec3 bladeBasePos = handPos.add(horizontalForward.scale(Math.min(weaponLength * 0.45f, 0.70f)));
        Vec3 bladeLateralEnd = bladeBasePos.add(weaponSideVec.scale(0.35f));
        BlockHitResult bladeHit = player.level().clip(new ClipContext(bladeBasePos, bladeLateralEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        float bladePenetration = 0.0f;
        if (bladeHit.getType() == HitResult.Type.BLOCK) {
            bladePenetration = (float) (0.35f - bladeHit.getLocation().distanceTo(bladeBasePos));
        }

        float sidePenetration = 0.0f;
        if (minSideDist < sideClearance) {
            sidePenetration = (float) (sideClearance - minSideDist);
        }
        float totalLateralPen = Math.max(sidePenetration, bladePenetration);

        // ── 3. Resolve Target Pushback Amounts ─────────────────────────────────
        targetPushbackInward = Mth.clamp(totalLateralPen, 0.0f, maxPushbackInward);
        targetPushbackBack = Mth.clamp(Math.max(forwardPenetration, totalLateralPen * 0.65f), 0.0f, maxPushbackBack);
    }

    @Override
    public @NotNull PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        var controller = this.getController();
        if (controller instanceof PlayerAnimationController pac) {
            AbstractClientPlayer player = pac.getPlayer();
            Minecraft mc = Minecraft.getInstance();

            if (player != null && player == mc.player && mc.options.getCameraType().isFirstPerson()) {

                // Skip all camera transforms during inventory preview render
                if (InventoryRenderFlag.isRenderingInventory) {
                    return super.get3DTransform(bone);
                }

                float partialTick = mc.getTimer().getGameTimeDeltaPartialTick(true);

                // Check whether an attack animation is currently active
                boolean isAttacking = false;
                var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
                if (attackLayer instanceof PlayerAnimationController pac2 && pac2.isActive()) {
                    isAttacking = true;
                }

                // ── Raw frame values (interpolated for smooth rendering) ─
                float frameBodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
                float frameHeadYaw = player.getViewYRot(partialTick);
                float frameYawDiff = (float) Math.toRadians(Mth.wrapDegrees(frameHeadYaw - frameBodyYaw));
                float framePitch = (float) Math.toRadians(player.getViewXRot(partialTick));
                
                if (Float.isNaN(frameYawDiff) || Float.isInfinite(frameYawDiff)) frameYawDiff = 0.0f;
                if (Float.isNaN(framePitch) || Float.isInfinite(framePitch)) framePitch = 0.0f;
                if (Float.isNaN(smoothYawDiffRad) || Float.isInfinite(smoothYawDiffRad)) smoothYawDiffRad = 0.0f;
                if (Float.isNaN(smoothPitchRad) || Float.isInfinite(smoothPitchRad)) smoothPitchRad = 0.0f;

                // ── Tick-aware smoothing (once per game tick) ─────────────
                if (player.tickCount != lastTickCount) {
                    lastTickCount = player.tickCount;

                    // Store previous smooth values for sub-tick interpolation
                    prevSmoothYawDiffRad = smoothYawDiffRad;
                    prevSmoothPitchRad = smoothPitchRad;
                    prevSmoothPushbackBack = smoothPushbackBack;
                    prevSmoothPushbackInward = smoothPushbackInward;

                    // Use pure TICK values, no partialTick here, to avoid jitter!
                    float tickYawDiff = (float) Math.toRadians(Mth.wrapDegrees(player.getYRot() - player.yBodyRot));
                    float tickPitch = (float) Math.toRadians(player.getXRot());

                    // Look momentum: exponential smoothing toward tick-based raw values
                    smoothYawDiffRad = Mth.lerp(handlingData.momentum_speed, smoothYawDiffRad, tickYawDiff);
                    smoothPitchRad = Mth.lerp(handlingData.momentum_speed, smoothPitchRad, tickPitch);

                    // Crouch offset
                    float targetCrouch = player.isCrouching() ? handlingData.crouch_drop : 0.0f;
                    smoothCrouchOffset = Mth.lerp(CROUCH_SMOOTH_SPEED, smoothCrouchOffset, targetCrouch);

                    // Obstacle pushback target & smoothing
                    updateObstaclePushback(player, isAttacking);
                    if (isAttacking) {
                        smoothPushbackBack = 0.0f;
                        smoothPushbackInward = 0.0f;
                        prevSmoothPushbackBack = 0.0f;
                        prevSmoothPushbackInward = 0.0f;
                    } else {
                        smoothPushbackBack = Mth.lerp(PUSHBACK_SMOOTH_SPEED, smoothPushbackBack, targetPushbackBack);
                        smoothPushbackInward = Mth.lerp(PUSHBACK_SMOOTH_SPEED, smoothPushbackInward, targetPushbackInward);
                    }
                }

                // Sub-tick interpolation between prev and current smooth values.
                // This is what eliminates jitter — no jumping between smooth and raw.
                float usedYawRad = Mth.lerp(partialTick, prevSmoothYawDiffRad, smoothYawDiffRad);
                float usedPitchRad = Mth.lerp(partialTick, prevSmoothPitchRad, smoothPitchRad);
                float usedPushbackBack = isAttacking ? 0.0f : Mth.lerp(partialTick, prevSmoothPushbackBack, smoothPushbackBack);
                float usedPushbackInward = isAttacking ? 0.0f : Mth.lerp(partialTick, prevSmoothPushbackInward, smoothPushbackInward);

                // Perfect look velocity for inertia tilt (smooth interpolated frame vs smooth interpolated lag)
                float lookVelocityYaw = frameYawDiff - usedYawRad;
                float lookVelocityPitch = framePitch - usedPitchRad;

                // ── Adaptive Breathing Sway & Movement Walk Bobbing (Option B) ──
                float walkSpeed = player.walkAnimation.speed(partialTick);
                if (Float.isNaN(walkSpeed) || Float.isInfinite(walkSpeed)) walkSpeed = 0.0f;
                float walkPos = player.walkAnimation.position(partialTick);
                if (Float.isNaN(walkPos) || Float.isInfinite(walkPos)) walkPos = 0.0f;

                // 1. Organic Breathing Sway (blends smoothly to a 30% baseline during movement rather than freezing)
                float ageInTicks = player.tickCount + partialTick;
                float breathWaveY = Mth.sin(ageInTicks * BASE_BREATH_FREQ * handlingData.sway_speed);
                float breathWaveX = Mth.cos(ageInTicks * BASE_BREATH_FREQ * 0.5f * handlingData.sway_speed);

                float breathFade = Mth.lerp(Mth.clamp(walkSpeed / 0.60f, 0.0f, 1.0f), 1.0f, 0.30f);
                float breathY = breathWaveY * handlingData.sway_amplitude * breathFade;
                float breathX = breathWaveX * (handlingData.sway_amplitude * 0.40f) * breathFade;
                if (Float.isNaN(breathY) || Float.isInfinite(breathY)) breathY = 0.0f;
                if (Float.isNaN(breathX) || Float.isInfinite(breathX)) breathX = 0.0f;

                // 2. Procedural Walk Bobbing & Step Sway (driven by player footsteps and weapon handling)
                float moveIntensity = Mth.clamp(walkSpeed, 0.0f, 1.25f);
                float stepBobY = 0.0f;
                float stepSwayX = 0.0f;
                float stepBobZ = 0.0f;
                float stepHandRoll = 0.0f;
                float stepWeaponPitch = 0.0f;
                float stepWeaponYaw = 0.0f;

                if (!isAttacking && moveIntensity > 0.01f) {
                    float stepPhase = walkPos * (float) Math.PI;

                    // Footstep vertical bobbing (dips on foot contact and rises, scaled by weapon weight and amplitude)
                    stepBobY = -Math.abs(Mth.sin(stepPhase)) * moveIntensity * (handlingData.sway_amplitude * 0.90f) * handlingData.weight;

                    // Footstep horizontal weight shift (sways left/right between footsteps)
                    stepSwayX = Mth.sin(stepPhase) * moveIntensity * (handlingData.sway_amplitude * 0.65f);

                    // Forward-backward subtle inertia displacement
                    stepBobZ = -Math.abs(Mth.cos(stepPhase)) * moveIntensity * (handlingData.sway_amplitude * 0.30f) * handlingData.weight;

                    // Step inertia roll on arms
                    float handTiltMult = handlingData.hand_inertia_tilt > 0.0f ? handlingData.hand_inertia_tilt : 0.5f;
                    stepHandRoll = Mth.sin(stepPhase) * moveIntensity * 0.022f * handTiltMult;

                    // Step inertia pitch and yaw on weapons
                    float wepTiltMult = handlingData.weapon_inertia_tilt > 0.0f ? handlingData.weapon_inertia_tilt : 1.0f;
                    stepWeaponPitch = Mth.cos(stepPhase * 2.0f) * moveIntensity * 0.018f * wepTiltMult * handlingData.weight;
                    stepWeaponYaw = Mth.sin(stepPhase) * moveIntensity * 0.025f * wepTiltMult;
                }

                String name = bone.getName();

                // ── Body: lock to camera + dampened pitch + pivot correction + backward pushback + handling sway ──
                if (name.equals("body") || name.equals("torso")) {
                    // Full yaw rotation so arms follow horizontal look
                    bone.setRotY(bone.getRotY() + usedYawRad);

                    // Dampened pitch: arms only follow a fraction of vertical look,
                    // keeping them visible even at extreme up/down angles.
                    // If attacking, zero this out so the attack animation uses 3rd-person aim logic!
                    float bodyPitchRad = isAttacking ? 0.0f : usedPitchRad * PITCH_DAMPEN;
                    bone.setRotX(bone.getRotX() + bodyPitchRad);

                    // Pivot compensation using the dampened pitch
                    float deltaY = PIVOT_DISTANCE * (1.0f - (float) Math.cos(bodyPitchRad));
                    float deltaZ = PIVOT_DISTANCE * (float) Math.sin(bodyPitchRad);

                    bone.setPosY(bone.getPosY() + deltaY);

                    // Project Z displacement along the yaw to prevent lateral slide
                    float adjustedDeltaZ = deltaZ * (float) Math.cos(usedYawRad);
                    float adjustedDeltaX = deltaZ * (float) Math.sin(usedYawRad);
                    bone.setPosZ(bone.getPosZ() + adjustedDeltaZ);
                    bone.setPosX(bone.getPosX() + adjustedDeltaX);

                    // Smooth crouch arm drop
                    bone.setPosY(bone.getPosY() + smoothCrouchOffset);

                    // ── Obstacle Pushback: linear backward retraction along camera view line ──
                    float pushbackY = 0.0f;
                    if (usedPushbackBack > 0.001f) {
                        float pushbackUnits = usedPushbackBack * 16.0f;
                        float pushbackH = pushbackUnits * (float) Math.cos(bodyPitchRad);
                        pushbackY = pushbackUnits * (float) Math.sin(bodyPitchRad);
                        float pushbackZ = pushbackH * (float) Math.cos(usedYawRad);
                        float pushbackX = pushbackH * (float) Math.sin(usedYawRad);

                        bone.setPosY(bone.getPosY() + pushbackY);
                        bone.setPosZ(bone.getPosZ() + pushbackZ);
                        bone.setPosX(bone.getPosX() + pushbackX);
                    }

                    // ── Combined Handling Motion (Breathing + Walk Bobbing & Sway) ───────
                    float totalHandlingY = breathY + stepBobY;
                    float totalHandlingX = breathX + stepSwayX;
                    float totalHandlingZ = stepBobZ;

                    bone.setPosY(bone.getPosY() + totalHandlingY);
                    bone.setPosX(bone.getPosX() + totalHandlingX);
                    bone.setPosZ(bone.getPosZ() + totalHandlingZ);

                    // Save the total Y offset applied by this modifier for CameraHeightSyncModifier to subtract later
                    float totalYOffset = deltaY + smoothCrouchOffset + totalHandlingY + pushbackY;
                    ClientCombatState state = ComboManager.getState(player);
                    if (state != null) {
                        if (name.equals("body")) {
                            state.fpCameraYOffset = totalYOffset; // Store once, body and torso will have same offset
                        }
                    }
                }

                // ── Arms: outward yaw spread + hand inertia + lateral obstacle tuck + step roll ─────
                boolean isRightHand = player.getMainArm() == HumanoidArm.RIGHT;
                if (name.equals("right_arm")) {
                    float tuckInUnits = isRightHand ? (usedPushbackInward * 16.0f) : 0.0f;
                    float tuckRatio = isRightHand ? Mth.clamp(usedPushbackInward / 0.20f, 0.0f, 1.0f) : 0.0f;
                    // In Minecraft player model, right arm shoulder is at X = -5.0. Moving +X shifts inward to chest center (X = 0).
                    bone.setPosX(bone.getPosX() + tuckInUnits);
                    // Tucking closes the outward yaw flare (ARM_OUTWARD_YAW_RAD is +10 deg)
                    float effectiveOutward = ARM_OUTWARD_YAW_RAD * (1.0f - tuckRatio * 1.6f);
                    bone.setRotY(bone.getRotY() + effectiveOutward);
                    bone.setRotZ(bone.getRotZ() + lookVelocityYaw * handlingData.hand_inertia_tilt + stepHandRoll);
                } else if (name.equals("left_arm")) {
                    float tuckInUnits = !isRightHand ? (usedPushbackInward * 16.0f) : 0.0f;
                    float tuckRatio = !isRightHand ? Mth.clamp(usedPushbackInward / 0.20f, 0.0f, 1.0f) : 0.0f;
                    // In Minecraft player model, left arm shoulder is at X = +5.0. Moving -X shifts inward to chest center (X = 0).
                    bone.setPosX(bone.getPosX() - tuckInUnits);
                    float effectiveOutward = ARM_OUTWARD_YAW_RAD * (1.0f - tuckRatio * 1.6f);
                    bone.setRotY(bone.getRotY() - effectiveOutward);
                    bone.setRotZ(bone.getRotZ() + lookVelocityYaw * handlingData.hand_inertia_tilt + stepHandRoll);
                }

                // ── Weapons: weapon inertia + step pitch/yaw ─────────────
                if (name.equals("right_item") || name.equals("left_item")) {
                    bone.setRotX(bone.getRotX() + lookVelocityPitch * handlingData.weapon_inertia_tilt + stepWeaponPitch);
                    bone.setRotY(bone.getRotY() + lookVelocityYaw * handlingData.weapon_inertia_tilt + stepWeaponYaw);
                }
            }
        }
        return super.get3DTransform(bone);
    }
}
