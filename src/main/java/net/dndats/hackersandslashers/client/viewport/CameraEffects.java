package net.dndats.hackersandslashers.client.viewport;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Random;

@OnlyIn(Dist.CLIENT)
public class CameraEffects {

    // ================= GRAPPLE =================
    private static Vec3 smoothedGrapplePos = null;
    private static float currentGrappleZoom = 0f;

    // ================= SHAKE =================

    private static int totalShakeDuration = 0;
    private static int activeShakeTicks = 0;
    private static float maxShakeIntensity = 0.0f;
    private static final Random random = new Random();

    // ================= ATTACK SWAY =================
    //
    // Slightly moves the camera in the attack direction during combo.
    // The direction is extracted from the moveId (leftswing, rightswing, thrust, etc.).
    // This effect is purely visual and does not alter the player's actual aim.

    private enum AttackDirection {
        NONE,
        LEFT,
        RIGHT,
        THRUST,
        OVERHEAD
    }

    // Maximum amplitudes (in degrees) — kept subtle to avoid disrupting gameplay
    private static final float SWAY_YAW_AMPLITUDE = 1.5f;
    private static final float SWAY_PITCH_AMPLITUDE = 0.8f;

    // Interpolation speed (0-1 per tick). Higher values = more responsive
    private static final float SWAY_ATTACK_LERP_SPEED = 0.25f;
    private static final float SWAY_RECOVERY_LERP_SPEED = 0.15f;

    private static AttackDirection currentAttackDirection = AttackDirection.NONE;
    private static boolean isAttackSwayActive = false;

    // Targets calculated from attack direction
    private static float targetSwayYaw = 0f;
    private static float targetSwayPitch = 0f;

    // Smoothed values applied during render
    private static float currentSwayYaw = 0f;
    private static float currentSwayPitch = 0f;
    private static float lastSwayYaw = 0f;
    private static float lastSwayPitch = 0f;

    // ================= DODGE ROLL =================
    //
    // Applies camera roll when player performs a side dodge,
    // and pitch dip when dodging forward/backward.
    // The effect smoothly decays after the dodge ends.

    private static final float DODGE_ROLL_AMPLITUDE = 8.0f;    // Maximum roll in degrees
    private static final float DODGE_PITCH_AMPLITUDE = 3.0f;   // Maximum pitch dip in degrees
    private static final float DODGE_DECAY_SPEED = 0.2f;       // Decay speed (lerp per tick)

    private static float dodgeRollDirection = 0f;   // -1 = left, +1 = right, 0 = no strafe
    private static float dodgePitchDirection = 0f;  // +1 = forward (dip down), -1 = back (dip up)
    private static boolean isDodgeActive = false;

    // Smoothed values
    private static float currentDodgeRoll = 0f;
    private static float currentDodgePitch = 0f;
    private static float lastDodgeRoll = 0f;
    private static float lastDodgePitch = 0f;

    // ================= HEIGHT SYNC =================
    // Synchronizes camera height and depth with attack animations.
    private static final float ANIM_Y_SMOOTH_SPEED = 0.12f;
    private static final float ANIM_Z_SMOOTH_SPEED = 0.18f;
    private static final float CAMERA_BONE_SMOOTH_SPEED = 0.65f;
    private static final float CAMERA_BONE_DECAY_SPEED = 0.25f;
    private static float currentAnimXOffset = 0f;
    private static float currentAnimYOffset = 0f;
    private static float currentAnimZOffset = 0f;
    private static float currentAnimPitchOffset = 0f;
    private static float currentAnimYawOffset = 0f;
    private static float currentAnimRollOffset = 0f;

    public static float getCurrentAnimXOffset() {
        return currentAnimXOffset;
    }

    public static float getCurrentAnimYOffset() {
        return currentAnimYOffset;
    }

    public static float getCurrentAnimZOffset() {
        return currentAnimZOffset;
    }

    // ================= LEAN & PEEK =================
    private static float currentLeanXOffset = 0f;

    public static float getCurrentLeanXOffset() {
        return currentLeanXOffset;
    }

    // ================= PARRY FOV =================
    private static int parryFovTicks = 0;
    private static final int MAX_PARRY_FOV_TICKS = 8;

    // ================= DAMAGE VIGNETTE =================
    // Muted warm crimson (Minecraft Dungeons / Action RPG style)
    private static final float DAMAGE_VIGNETTE_RED = 0.75f;
    private static final float DAMAGE_VIGNETTE_GREEN = 0.22f;
    private static final float DAMAGE_VIGNETTE_BLUE = 0.22f;
    private static final float MAX_DAMAGE_VIGNETTE_ALPHA = 0.70f;
    private static final float MIN_DAMAGE_VIGNETTE_ALPHA = 0.25f;
    private static final int MAX_DAMAGE_VIGNETTE_TICKS = 10;
    private static final ResourceLocation VIGNETTE_LOCATION = ResourceLocation.withDefaultNamespace("textures/misc/vignette.png");

    private static int damageVignetteTicks = 0;
    private static float damageVignetteIntensity = 0.0f;
    private static int lastHurtTime = 0;

    public static void triggerParryFov() {
        parryFovTicks = MAX_PARRY_FOV_TICKS;
        damageVignetteTicks = 0; // Cancel any lingering damage vignette so parry takes full priority
        damageVignetteIntensity = 0.0f;
    }
    
    public static float getParryFovProgress(float partialTicks) {
        if (parryFovTicks <= 0) return 0f;
        float currentTicks = parryFovTicks - partialTicks;
        if (currentTicks < 0) currentTicks = 0;
        return currentTicks / MAX_PARRY_FOV_TICKS;
    }

    /**
     * Triggers the damage vignette effect based on damage taken and max health.
     * Intensity scales proportionally from MIN_DAMAGE_VIGNETTE_ALPHA up to MAX_DAMAGE_VIGNETTE_ALPHA.
     *
     * @param damage    The amount of damage taken.
     * @param maxHealth The maximum health of the entity.
     */
    public static void triggerDamageVignette(float damage, float maxHealth) {
        if (parryFovTicks > 0) return; // Parry active: do not display damage vignette
        if (maxHealth <= 0) maxHealth = 20.0f;
        float damageRatio = Mth.clamp(damage / maxHealth, 0.0f, 1.0f);
        float targetAlpha = MIN_DAMAGE_VIGNETTE_ALPHA + (MAX_DAMAGE_VIGNETTE_ALPHA - MIN_DAMAGE_VIGNETTE_ALPHA) * damageRatio;

        damageVignetteIntensity = Math.min(MAX_DAMAGE_VIGNETTE_ALPHA, Math.max(damageVignetteIntensity, targetAlpha));
        damageVignetteTicks = MAX_DAMAGE_VIGNETTE_TICKS;
    }

    public static float getDamageVignetteProgress(float partialTicks) {
        if (damageVignetteTicks <= 0) return 0f;
        float currentTicks = damageVignetteTicks - partialTicks;
        if (currentTicks < 0) currentTicks = 0;
        return currentTicks / (float) MAX_DAMAGE_VIGNETTE_TICKS;
    }

    public static float getDamageVignetteIntensity() {
        return damageVignetteIntensity;
    }

    // ================= PUBLIC API =================

    /**
     * Called when the attack window starts. Extracts direction from moveId.
     */
    public static void onAttackStart(String moveId, boolean isMirrored) {
        if (moveId == null) {
            currentAttackDirection = AttackDirection.NONE;
            return;
        }

        String lower = moveId.toLowerCase();

        if (lower.contains("leftswing") || lower.contains("left_swing")) {
            currentAttackDirection = isMirrored ? AttackDirection.RIGHT : AttackDirection.LEFT;
        } else if (lower.contains("rightswing") || lower.contains("right_swing")) {
            currentAttackDirection = isMirrored ? AttackDirection.LEFT : AttackDirection.RIGHT;
        } else if (lower.contains("thrust") || lower.contains("stab") || lower.contains("lunge")) {
            currentAttackDirection = AttackDirection.THRUST;
        } else if (lower.contains("overhead") || lower.contains("slam") || lower.contains("smash")) {
            currentAttackDirection = AttackDirection.OVERHEAD;
        } else {
            // Fallback: alternates left/right based on hash for variety
            currentAttackDirection = (moveId.hashCode() % 2 == 0) ? 
                    (isMirrored ? AttackDirection.RIGHT : AttackDirection.LEFT) : 
                    (isMirrored ? AttackDirection.LEFT : AttackDirection.RIGHT);
        }

        isAttackSwayActive = true;

        switch (currentAttackDirection) {
            case LEFT -> {
                targetSwayYaw = -SWAY_YAW_AMPLITUDE;
                targetSwayPitch = SWAY_PITCH_AMPLITUDE * 0.3f;
            }
            case RIGHT -> {
                targetSwayYaw = SWAY_YAW_AMPLITUDE;
                targetSwayPitch = SWAY_PITCH_AMPLITUDE * 0.3f;
            }
            case THRUST -> {
                targetSwayYaw = 0f;
                targetSwayPitch = SWAY_PITCH_AMPLITUDE;
            }
            case OVERHEAD -> {
                targetSwayYaw = 0f;
                targetSwayPitch = -SWAY_PITCH_AMPLITUDE;
            }
            default -> {
                targetSwayYaw = 0f;
                targetSwayPitch = 0f;
            }
        }
    }

    /**
     * Called when the attack ends (attackSlowdownTicks reaches 0 or combo resets).
     */
    public static void onAttackEnd() {
        isAttackSwayActive = false;
        currentAttackDirection = AttackDirection.NONE;
        targetSwayYaw = 0f;
        targetSwayPitch = 0f;
    }

    public static void triggerCameraShake(int durationTicks, float intensity) {
        if (activeShakeTicks > 0 && intensity < maxShakeIntensity) {
            return;
        }

        activeShakeTicks = durationTicks;
        totalShakeDuration = durationTicks;
        maxShakeIntensity = Math.min(intensity, 5.0f);
    }

    // ================= DASH TILT (Dodge, Bash, Power Dash) =================
    //
    // Applies camera roll when player experiences lateral impulse,
    // and pitch dip when impulse is forward/backward/up/down.

    private static final float DASH_ROLL_AMPLITUDE = 8.0f;    
    private static final float DASH_PITCH_AMPLITUDE = 3.0f;   
    private static final float DASH_DECAY_SPEED = 0.15f;       

    private static float dashRollDirection = 0f;   
    private static float dashPitchDirection = 0f;  
    private static int activeDashTiltTicks = 0;

    private static float currentDashRoll = 0f;
    private static float currentDashPitch = 0f;
    private static float lastDashRoll = 0f;
    private static float lastDashPitch = 0f;

    public static void triggerDashTilt(float rollDir, float pitchDir) {
        dashRollDirection = rollDir;
        dashPitchDirection = pitchDir;
        activeDashTiltTicks = 8; // Sustain the tilt for 8 ticks before decaying
    }

    // ================= TICK (20 TPS) =================

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        // --- Damage Vignette decay ---
        if (damageVignetteTicks > 0) {
            damageVignetteTicks--;
            if (damageVignetteTicks <= 0) {
                damageVignetteIntensity = 0.0f;
            }
        }

        // --- Shake decay ---
        if (activeShakeTicks > 0) {
            activeShakeTicks--;
        }

        if (player == null) {
            lastHurtTime = 0;
            return;
        }

        // --- Client-side damage fallback (hurtTime trigger) ---
        if (player.hurtTime == player.hurtDuration && player.hurtDuration > 0 && player.hurtTime != lastHurtTime) {
            if (damageVignetteTicks <= 0) {
                triggerDamageVignette(2.0f, player.getMaxHealth());
            }
        }
        lastHurtTime = player.hurtTime;

        // --- Parry FOV decay ---
        if (parryFovTicks > 0) {
            parryFovTicks--;
        }

        // --- Attack Sway: smooth lerp ---
        lastSwayYaw = currentSwayYaw;
        lastSwayPitch = currentSwayPitch;

        float lerpSpeed = isAttackSwayActive ? SWAY_ATTACK_LERP_SPEED : SWAY_RECOVERY_LERP_SPEED;
        currentSwayYaw = Mth.lerp(lerpSpeed, currentSwayYaw, targetSwayYaw);
        currentSwayPitch = Mth.lerp(lerpSpeed, currentSwayPitch, targetSwayPitch);

        if (!isAttackSwayActive && Math.abs(currentSwayYaw) < 0.01f && Math.abs(currentSwayPitch) < 0.01f) {
            currentSwayYaw = 0f;
            currentSwayPitch = 0f;
        }

        // --- Dash Tilt (Roll & Pitch) ---
        lastDashRoll = currentDashRoll;
        lastDashPitch = currentDashPitch;

        if (activeDashTiltTicks > 0) {
            activeDashTiltTicks--;
            float targetRoll = dashRollDirection * DASH_ROLL_AMPLITUDE;
            float targetPitch = dashPitchDirection * DASH_PITCH_AMPLITUDE;
            currentDashRoll = Mth.lerp(0.4f, currentDashRoll, targetRoll);
            currentDashPitch = Mth.lerp(0.4f, currentDashPitch, targetPitch);
        } else {
            currentDashRoll = Mth.lerp(DASH_DECAY_SPEED, currentDashRoll, 0f);
            currentDashPitch = Mth.lerp(DASH_DECAY_SPEED, currentDashPitch, 0f);

            if (Math.abs(currentDashRoll) < 0.05f) currentDashRoll = 0f;
            if (Math.abs(currentDashPitch) < 0.05f) currentDashPitch = 0f;
        }

        // --- Height Sync (Decay only in tick) ---
        ClientCombatState state = ComboManager.getState(player);
        if (state != null) {
            // If the animation stopped updating the offset (more than 3 ticks elapsed)
            if (player.tickCount - state.lastCameraOffsetUpdateTick > 3) {
                state.currentCameraXOffset = 0f;
                state.currentCameraYOffset = 0f; // Force decay
                state.currentCameraZOffset = 0f;
            }
            if (state.fpCameraBoneActive && player.tickCount - state.lastFpCameraBoneUpdateTick > 3) {
                state.fpCameraBoneActive = false;
                state.fpCameraBoneHasPosition = false;
                state.currentCameraXOffset = 0f;
                state.targetCameraPitchOffset = 0f;
                state.targetCameraYawOffset = 0f;
                state.targetCameraRollOffset = 0f;
            }

            lastGrappleRoll = currentGrappleRoll;
            lastGrapplePitch = currentGrapplePitch;
            if (state.grappledEntity != null && state.attachedBonePath != null) {
                currentGrappleRoll = Mth.lerp(0.3f, currentGrappleRoll, state.targetBoneRoll);
                currentGrapplePitch = Mth.lerp(0.3f, currentGrapplePitch, state.targetBonePitch);
            } else {
                currentGrappleRoll = Mth.lerp(0.3f, currentGrappleRoll, 0f);
                if (Math.abs(currentGrappleRoll) < 0.1f) currentGrappleRoll = 0f;
                currentGrapplePitch = Mth.lerp(0.3f, currentGrapplePitch, 0f);
                if (Math.abs(currentGrapplePitch) < 0.1f) currentGrapplePitch = 0f;
            }
        }
    }

    private static float currentGrappleRoll = 0f;
    private static float lastGrappleRoll = 0f;
    private static float currentGrapplePitch = 0f;
    private static float lastGrapplePitch = 0f;

    // ================= RENDER (runs every frame) =================

    /**
     * Unified method that applies all camera effects.
     * Called in ComputeCameraAngles event.
     */
    public static void applyCameraEffects(ViewportEvent.ComputeCameraAngles event) {
        float partialTicks = (float) event.getPartialTick();

        // --- Camera Shake ---
        if (activeShakeTicks > 0) {
            float progress = (float) activeShakeTicks / (float) totalShakeDuration;
            float currentPower = maxShakeIntensity * (progress * progress);

            float pitchNoise = (random.nextFloat() - 0.5f) * 2 * currentPower;
            float yawNoise   = (random.nextFloat() - 0.5f) * 2 * currentPower;
            float rollNoise  = (random.nextFloat() - 0.5f) * 2 * (currentPower * 0.3f);

            event.setPitch(event.getPitch() + pitchNoise);
            event.setYaw(event.getYaw() + yawNoise);
            event.setRoll(event.getRoll() + rollNoise);
        }

        Minecraft mc = Minecraft.getInstance();

        if (mc.options.getCameraType().isFirstPerson() && mc.options.bobView().get()) {
            // --- Attack Sway ---
            float swayYaw = Mth.lerp(partialTicks, lastSwayYaw, currentSwayYaw);
            float swayPitch = Mth.lerp(partialTicks, lastSwayPitch, currentSwayPitch);

            if (swayYaw != 0f || swayPitch != 0f) {
                event.setYaw(event.getYaw() + swayYaw);
                event.setPitch(event.getPitch() + swayPitch);
            }

            // --- Grapple Roll & Pitch ---
            float grappleRoll = Mth.lerp(partialTicks, lastGrappleRoll, currentGrappleRoll);
            if (grappleRoll != 0f) {
                event.setRoll(event.getRoll() + grappleRoll);
            }
            float grapplePitch = Mth.lerp(partialTicks, lastGrapplePitch, currentGrapplePitch);
            if (grapplePitch != 0f) {
                event.setPitch(event.getPitch() + grapplePitch);
            }

            // 3. Dash Tilt (Roll & Pitch)
            float dashRoll = Mth.lerp(partialTicks, lastDashRoll, currentDashRoll);
            float dashPitch = Mth.lerp(partialTicks, lastDashPitch, currentDashPitch);

            if (dashRoll != 0f) {
                event.setRoll(event.getRoll() + dashRoll);
            }
            if (dashPitch != 0f) {
                event.setPitch(event.getPitch() + dashPitch);
            }
        }

        // 4. Height Sync (Anim Body Y and Z Offset), First-Person Camera Bone & Lean Sync
        if (mc.options.getCameraType().isFirstPerson()) {
            ClientCombatState state = ComboManager.getState(mc.player);
            if (state != null) {
                float targetX = state.currentCameraXOffset;
                float targetY = state.currentCameraYOffset;
                float targetZ = state.currentCameraZOffset;
                float targetPitch = state.fpCameraBoneActive ? state.targetCameraPitchOffset : 0.0f;
                float targetYaw = state.fpCameraBoneActive ? state.targetCameraYawOffset : 0.0f;
                float targetRoll = state.fpCameraBoneActive ? state.targetCameraRollOffset : 0.0f;
                float targetLeanX = state.targetLeanX;

                if (Float.isNaN(targetX) || Float.isInfinite(targetX)) targetX = 0.0f;
                if (Float.isNaN(targetY) || Float.isInfinite(targetY)) targetY = 0.0f;
                if (Float.isNaN(targetZ) || Float.isInfinite(targetZ)) targetZ = 0.0f;
                if (Float.isNaN(targetPitch) || Float.isInfinite(targetPitch)) targetPitch = 0.0f;
                if (Float.isNaN(targetYaw) || Float.isInfinite(targetYaw)) targetYaw = 0.0f;
                if (Float.isNaN(targetRoll) || Float.isInfinite(targetRoll)) targetRoll = 0.0f;
                if (Float.isNaN(targetLeanX) || Float.isInfinite(targetLeanX)) targetLeanX = 0.0f;

                if (Float.isNaN(currentAnimXOffset) || Float.isInfinite(currentAnimXOffset)) currentAnimXOffset = 0.0f;
                if (Float.isNaN(currentAnimYOffset) || Float.isInfinite(currentAnimYOffset)) currentAnimYOffset = 0.0f;
                if (Float.isNaN(currentAnimZOffset) || Float.isInfinite(currentAnimZOffset)) currentAnimZOffset = 0.0f;
                if (Float.isNaN(currentAnimPitchOffset) || Float.isInfinite(currentAnimPitchOffset)) currentAnimPitchOffset = 0.0f;
                if (Float.isNaN(currentAnimYawOffset) || Float.isInfinite(currentAnimYawOffset)) currentAnimYawOffset = 0.0f;
                if (Float.isNaN(currentAnimRollOffset) || Float.isInfinite(currentAnimRollOffset)) currentAnimRollOffset = 0.0f;
                if (Float.isNaN(currentLeanXOffset) || Float.isInfinite(currentLeanXOffset)) currentLeanXOffset = 0.0f;

                float boneSpeed = state.fpCameraBoneActive ? CAMERA_BONE_SMOOTH_SPEED : CAMERA_BONE_DECAY_SPEED;
                currentAnimXOffset = Mth.lerp(boneSpeed, currentAnimXOffset, targetX);
                currentAnimYOffset = Mth.lerp(state.fpCameraBoneActive ? boneSpeed : ANIM_Y_SMOOTH_SPEED, currentAnimYOffset, targetY);
                currentAnimZOffset = Mth.lerp(state.fpCameraBoneActive ? boneSpeed : ANIM_Z_SMOOTH_SPEED, currentAnimZOffset, targetZ);
                currentAnimPitchOffset = Mth.lerp(boneSpeed, currentAnimPitchOffset, targetPitch);
                currentAnimYawOffset = Mth.lerp(boneSpeed, currentAnimYawOffset, targetYaw);
                currentAnimRollOffset = Mth.lerp(boneSpeed, currentAnimRollOffset, targetRoll);
                currentLeanXOffset = Mth.lerp(0.20f, currentLeanXOffset, targetLeanX);

                if (Math.abs(currentAnimXOffset) < 1.0E-3f && Math.abs(targetX) < 1.0E-3f) currentAnimXOffset = 0.0f;
                if (Math.abs(currentAnimPitchOffset) < 1.0E-3f && Math.abs(targetPitch) < 1.0E-3f) currentAnimPitchOffset = 0.0f;
                if (Math.abs(currentAnimYawOffset) < 1.0E-3f && Math.abs(targetYaw) < 1.0E-3f) currentAnimYawOffset = 0.0f;
                if (Math.abs(currentAnimRollOffset) < 1.0E-3f && Math.abs(targetRoll) < 1.0E-3f) currentAnimRollOffset = 0.0f;
                if (Math.abs(currentLeanXOffset) < 0.005f) {
                    currentLeanXOffset = 0.0f;
                }
            } else {
                currentAnimXOffset = 0.0f;
                currentAnimPitchOffset = 0.0f;
                currentAnimYawOffset = 0.0f;
                currentAnimRollOffset = 0.0f;
                currentLeanXOffset = 0.0f;
            }

            if (currentAnimPitchOffset != 0f) {
                event.setPitch(event.getPitch() + currentAnimPitchOffset);
            }
            if (currentAnimYawOffset != 0f) {
                event.setYaw(event.getYaw() + currentAnimYawOffset);
            }
            if (currentAnimRollOffset != 0f) {
                event.setRoll(event.getRoll() + currentAnimRollOffset);
            }

            float leanRoll = (currentLeanXOffset / 0.45f) * 2.5f;
            if (Math.abs(leanRoll) > 0.01f) {
                event.setRoll(event.getRoll() + leanRoll);
            }
        } else {
            currentAnimXOffset = 0.0f;
            currentAnimPitchOffset = 0.0f;
            currentAnimYawOffset = 0.0f;
            currentAnimRollOffset = 0.0f;
            currentLeanXOffset = 0.0f;
        }

    }

    public static void applyFovEffects(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) {
            return;
        }
        if (parryFovTicks > 0) {
            float progress = getParryFovProgress((float) Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
            
            // Softer curve for distortion effect instead of abrupt impact
            float fovBoost = 8.0f * (float) Math.pow(progress, 1.5);
            
            event.setFOV(event.getFOV() + fovBoost);
        }
    }

    /**
     * Renders the desaturated red damage vignette on screen when taking damage.
     * Intensity scales proportionally with health lost, identical to parry vignette.
     */
    public static void renderDamageVignette(RenderGuiEvent.Pre event) {
        float progress = getDamageVignetteProgress((float) Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        if (progress > 0 && damageVignetteIntensity > 0) {
            float alpha = progress * damageVignetteIntensity;

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(DAMAGE_VIGNETTE_RED, DAMAGE_VIGNETTE_GREEN, DAMAGE_VIGNETTE_BLUE, alpha);

            Window window = Minecraft.getInstance().getWindow();
            int width = (int) (window.getScreenWidth() / window.getGuiScale());
            int height = (int) (window.getScreenHeight() / window.getGuiScale());

            event.getGuiGraphics().blit(
                    VIGNETTE_LOCATION,
                    0, 0, 0, 0,
                    width, height,
                    width, height
            );

            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }
    }
}
