package net.dndats.hackersandslashers.client.viewport;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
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
    // Movimenta a câmera levemente na direção do ataque durante o combo.
    // A direção é extraída do nome do moveId (leftswing, rightswing, thrust, etc.).
    // O efeito é puramente estético e não altera a mira real do jogador.

    private enum AttackDirection {
        NONE,
        LEFT,
        RIGHT,
        THRUST,
        OVERHEAD
    }

    // Amplitudes máximas (em graus) — mantidas sutis para não atrapalhar gameplay
    private static final float SWAY_YAW_AMPLITUDE = 1.5f;
    private static final float SWAY_PITCH_AMPLITUDE = 0.8f;

    // Velocidade de interpolação (0-1 por tick). Valores mais altos = mais responsivo
    private static final float SWAY_ATTACK_LERP_SPEED = 0.25f;
    private static final float SWAY_RECOVERY_LERP_SPEED = 0.15f;

    private static AttackDirection currentAttackDirection = AttackDirection.NONE;
    private static boolean isAttackSwayActive = false;

    // Targets calculados a partir da direção do ataque
    private static float targetSwayYaw = 0f;
    private static float targetSwayPitch = 0f;

    // Valores suavizados que são aplicados no render
    private static float currentSwayYaw = 0f;
    private static float currentSwayPitch = 0f;
    private static float lastSwayYaw = 0f;
    private static float lastSwayPitch = 0f;

    // ================= DODGE ROLL =================
    //
    // Aplica um Roll na câmera quando o jogador faz um dodge lateral,
    // e um Pitch dip quando o dodge é para frente/trás.
    // O efeito persiste com decaimento suave após o dodge terminar.

    private static final float DODGE_ROLL_AMPLITUDE = 8.0f;    // graus máximos de roll
    private static final float DODGE_PITCH_AMPLITUDE = 3.0f;   // graus máximos de pitch dip
    private static final float DODGE_DECAY_SPEED = 0.2f;       // velocidade de decaimento (lerp por tick)

    private static float dodgeRollDirection = 0f;   // -1 = esquerda, +1 = direita, 0 = sem strafe
    private static float dodgePitchDirection = 0f;   // +1 = frente (dip down), -1 = trás (dip up)
    private static boolean isDodgeActive = false;

    // Valores suavizados
    private static float currentDodgeRoll = 0f;
    private static float currentDodgePitch = 0f;
    private static float lastDodgeRoll = 0f;
    private static float lastDodgePitch = 0f;

    // ================= HEIGHT SYNC =================
    // Synchronizes camera height and depth with attack animations.
    private static final float ANIM_Y_SMOOTH_SPEED = 0.12f;
    private static final float ANIM_Z_SMOOTH_SPEED = 0.18f;
    private static float currentAnimYOffset = 0f;
    private static float currentAnimZOffset = 0f;

    public static float getCurrentAnimYOffset() {
        return currentAnimYOffset;
    }

    public static float getCurrentAnimZOffset() {
        return currentAnimZOffset;
    }

    // ================= PARRY FOV =================
    private static int parryFovTicks = 0;
    private static final int MAX_PARRY_FOV_TICKS = 8;

    public static void triggerParryFov() {
        parryFovTicks = MAX_PARRY_FOV_TICKS;
    }
    
    public static float getParryFovProgress(float partialTicks) {
        if (parryFovTicks <= 0) return 0f;
        float currentTicks = parryFovTicks - partialTicks;
        if (currentTicks < 0) currentTicks = 0;
        return currentTicks / MAX_PARRY_FOV_TICKS;
    }

    // ================= PUBLIC API =================

    /**
     * Chamado quando a janela de ataque começa. Extrai a direção do moveId.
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
            // Fallback: alterna esquerda/direita baseado no hash para variedade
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
     * Chamado quando o ataque termina (atacSlowdownTicks chega a 0 ou combo reseta).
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
    // Aplica um Roll na câmera quando o jogador sofre um impulso lateral,
    // e um Pitch dip quando o impulso é para frente/trás/cima/baixo.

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

        // --- Shake decay ---
        if (activeShakeTicks > 0) {
            activeShakeTicks--;
        }

        if (player == null) return;

        // --- Parry FOV decay ---
        if (parryFovTicks > 0) {
            parryFovTicks--;
        }

        // --- Attack Sway: lerp suave ---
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
                state.currentCameraYOffset = 0f; // Force decay
                state.currentCameraZOffset = 0f;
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

    // ================= RENDER (executa a cada frame) =================

    /**
     * Método unificado que aplica todos os efeitos de câmera.
     * Chamado no evento ComputeCameraAngles.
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

        // 4. Height Sync (Anim Body Y and Z Offset)
        if (mc.options.getCameraType().isFirstPerson()) {
            ClientCombatState state = ComboManager.getState(mc.player);
            if (state != null) {
                // Smoothing at frame level with gentle, cushioned rates
                float targetY = state.currentCameraYOffset;
                float targetZ = state.currentCameraZOffset;
                if (Float.isNaN(targetY) || Float.isInfinite(targetY)) targetY = 0.0f;
                if (Float.isNaN(targetZ) || Float.isInfinite(targetZ)) targetZ = 0.0f;
                if (Float.isNaN(currentAnimYOffset) || Float.isInfinite(currentAnimYOffset)) currentAnimYOffset = 0.0f;
                if (Float.isNaN(currentAnimZOffset) || Float.isInfinite(currentAnimZOffset)) currentAnimZOffset = 0.0f;
                currentAnimYOffset = Mth.lerp(ANIM_Y_SMOOTH_SPEED, currentAnimYOffset, targetY);
                currentAnimZOffset = Mth.lerp(ANIM_Z_SMOOTH_SPEED, currentAnimZOffset, targetZ);
            }
        }

    }

    public static void applyFovEffects(ViewportEvent.ComputeFov event) {
        if (parryFovTicks > 0) {
            float progress = getParryFovProgress((float) Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
            
            // Softer curve for distortion effect instead of abrupt impact
            float fovBoost = 8.0f * (float) Math.pow(progress, 1.5);
            
            event.setFOV(event.getFOV() + fovBoost);
        }
    }
}
