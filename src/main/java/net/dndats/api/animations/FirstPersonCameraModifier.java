package net.dndats.api.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;

/**
 * First-person camera modifier that locks the animation body to the player's
 * head orientation, applies pivot correction, and adds subtle polish effects:
 * - Pitch dampening so arms stay in view when looking up/down
 * - Smooth crouch arm offset
 * - Idle breathing sway (gentle arm bob, Minecraft Dungeons style)
 * - Look momentum (arms lag very slightly behind camera movement)
 */
public class FirstPersonCameraModifier extends AbstractModifier {

    // ─── Pitch Dampening ────────────────────────────────────────────────────
    private static final float PITCH_DAMPEN = 0.85f;
    private static final float PIVOT_DISTANCE = 15f;

    // ─── Weapon Handling Data ───────────────────────────────────────────────
    public WeaponStatOverride.WeaponHandlingData handlingData = new WeaponStatOverride.WeaponHandlingData();

    // ─── Hardcoded configs ──────────────────────────────────────────────────
    private static final float CROUCH_SMOOTH_SPEED = 0.18f;
    private static final float BREATH_WALK_THRESHOLD = 0.08f;
    private static final float BASE_BREATH_FREQ = 0.05f;
    private static final float ARM_OUTWARD_YAW_RAD = (float) Math.toRadians(10.0f);

    // ─── Smoothed State (persists between frames) ───────────────────────────
    private float smoothYawDiffRad = 0.0f;
    private float smoothPitchRad = 0.0f;
    private float prevSmoothYawDiffRad = 0.0f;
    private float prevSmoothPitchRad = 0.0f;
    private float smoothCrouchOffset = 0.0f;
    private int lastTickCount = -1;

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

                    // Use pure TICK values, no partialTick here, to avoid jitter!
                    float tickYawDiff = (float) Math.toRadians(Mth.wrapDegrees(player.getYRot() - player.yBodyRot));
                    float tickPitch = (float) Math.toRadians(player.getXRot());

                    // Look momentum: exponential smoothing toward tick-based raw values
                    smoothYawDiffRad = Mth.lerp(handlingData.momentum_speed, smoothYawDiffRad, tickYawDiff);
                    smoothPitchRad = Mth.lerp(handlingData.momentum_speed, smoothPitchRad, tickPitch);

                    // Crouch offset
                    float targetCrouch = player.isCrouching() ? handlingData.crouch_drop : 0.0f;
                    smoothCrouchOffset = Mth.lerp(CROUCH_SMOOTH_SPEED, smoothCrouchOffset, targetCrouch);
                }

                // Sub-tick interpolation between prev and current smooth values.
                // This is what eliminates jitter — no jumping between smooth and raw.
                float usedYawRad = Mth.lerp(partialTick, prevSmoothYawDiffRad, smoothYawDiffRad);
                float usedPitchRad = Mth.lerp(partialTick, prevSmoothPitchRad, smoothPitchRad);

                // Perfect look velocity for inertia tilt (smooth interpolated frame vs smooth interpolated lag)
                float lookVelocityYaw = frameYawDiff - usedYawRad;
                float lookVelocityPitch = framePitch - usedPitchRad;

                String name = bone.getName();

                // ── Body: lock to camera + dampened pitch + pivot correction ──
                if (name.equals("body") || name.equals("torso")) {
                    // Full yaw rotation so arms follow horizontal look
                    bone.setRotY(bone.getRotY() + usedYawRad);

                    boolean isAttacking = false;
                    var attackLayer = com.zigythebird.playeranim.api.PlayerAnimationAccess.getPlayerAnimationLayer(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                    if (attackLayer instanceof PlayerAnimationController pac2 && pac2.isActive()) {
                        isAttacking = true;
                    }

                    // Dampened pitch: arms only follow a fraction of vertical look,
                    // keeping them visible even at extreme up/down angles.
                    // Se estiver atacando, zeramos isso para o ataque usar a lógica de mira 3ª pessoa!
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

                    // ── Breathing idle: gentle vertical bob ──────────────
                    float walkSpeed = player.walkAnimation.speed(partialTick);
                    if (Float.isNaN(walkSpeed) || Float.isInfinite(walkSpeed)) walkSpeed = 0.0f;
                    
                    float breathY = 0f;
                    if (walkSpeed < BREATH_WALK_THRESHOLD) {
                        float ageInTicks = player.tickCount + partialTick;
                        float breathFade = 1.0f - Mth.clamp(walkSpeed / BREATH_WALK_THRESHOLD, 0.0f, 1.0f);
                        breathY = Mth.sin(ageInTicks * BASE_BREATH_FREQ * handlingData.sway_speed) * handlingData.sway_amplitude * breathFade;
                        if (Float.isNaN(breathY) || Float.isInfinite(breathY)) breathY = 0.0f;
                        bone.setPosY(bone.getPosY() + breathY);
                    }

                    // Save the total Y offset applied by this modifier for CameraHeightSyncModifier to subtract later
                    float totalYOffset = deltaY + smoothCrouchOffset + breathY;
                    net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState state = net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager.getState(player);
                    if (state != null) {
                        if (name.equals("body")) {
                            state.fpCameraYOffset = totalYOffset; // Store once, body and torso will have same offset
                        }
                    }
                }

                // ── Arms: outward yaw spread + hand inertia ─────────────────────────────
                if (name.equals("right_arm")) {
                    bone.setRotY(bone.getRotY() + ARM_OUTWARD_YAW_RAD);
                    bone.setRotZ(bone.getRotZ() + lookVelocityYaw * handlingData.hand_inertia_tilt);
                } else if (name.equals("left_arm")) {
                    bone.setRotY(bone.getRotY() - ARM_OUTWARD_YAW_RAD);
                    bone.setRotZ(bone.getRotZ() + lookVelocityYaw * handlingData.hand_inertia_tilt);
                }

                // ── Weapons: weapon inertia ─────────────────────────────
                if (name.equals("right_item") || name.equals("left_item")) {
                    bone.setRotX(bone.getRotX() + lookVelocityPitch * handlingData.weapon_inertia_tilt);
                    bone.setRotY(bone.getRotY() + lookVelocityYaw * handlingData.weapon_inertia_tilt);
                }
            }
        }
        return super.get3DTransform(bone);
    }
}
