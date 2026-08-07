package net.dndats.hackersandslashers.client.viewport;

import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Random;

@OnlyIn(Dist.CLIENT)
public class CameraEffects {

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

    // ================= TICK (20 TPS) =================

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        // --- Shake decay ---
        if (activeShakeTicks > 0) {
            activeShakeTicks--;
        }

        if (player == null) return;

        // --- Attack Sway: lerp suave ---
        lastSwayYaw = currentSwayYaw;
        lastSwayPitch = currentSwayPitch;

        float lerpSpeed = isAttackSwayActive ? SWAY_ATTACK_LERP_SPEED : SWAY_RECOVERY_LERP_SPEED;
        currentSwayYaw = Mth.lerp(lerpSpeed, currentSwayYaw, targetSwayYaw);
        currentSwayPitch = Mth.lerp(lerpSpeed, currentSwayPitch, targetSwayPitch);

        // Snap para zero quando muito pequeno (evita drift infinito)
        if (!isAttackSwayActive && Math.abs(currentSwayYaw) < 0.01f && Math.abs(currentSwayPitch) < 0.01f) {
            currentSwayYaw = 0f;
            currentSwayPitch = 0f;
        }

        // --- Dodge Roll: captura direção e aplica decaimento ---
        lastDodgeRoll = currentDodgeRoll;
        lastDodgePitch = currentDodgePitch;

        boolean isDodging = PlayerHelper.isDodging(player);
        boolean isBashing = PlayerHelper.isBashing(player);

        if (isDodging || isBashing) {
            if (!isDodgeActive) {
                isDodgeActive = true;
                
                if (isBashing) {
                    dodgeRollDirection = 0f;
                    dodgePitchDirection = 1f; // bash = sempre forward pitch dip
                } else {
                    // Captura a direção do strafe no MOMENTO do dodge
                    dodgeRollDirection = -player.input.leftImpulse; // negativo pq roll esquerdo = strafe direito
                    dodgePitchDirection = player.input.forwardImpulse;

                    // Normaliza: se não há strafe nem forward, usa um pitch dip suave
                    if (Math.abs(dodgeRollDirection) < 0.01f && Math.abs(dodgePitchDirection) < 0.01f) {
                        dodgePitchDirection = 1f; // default: pitch dip para frente
                    }
                }
            }

            // Alvo: amplitude máxima durante o dodge
            float targetRoll = dodgeRollDirection * DODGE_ROLL_AMPLITUDE;
            float targetPitch = dodgePitchDirection * DODGE_PITCH_AMPLITUDE;
            currentDodgeRoll = Mth.lerp(0.4f, currentDodgeRoll, targetRoll);
            currentDodgePitch = Mth.lerp(0.4f, currentDodgePitch, targetPitch);
        } else {
            isDodgeActive = false;

            // Decaimento suave de volta a zero
            currentDodgeRoll = Mth.lerp(DODGE_DECAY_SPEED, currentDodgeRoll, 0f);
            currentDodgePitch = Mth.lerp(DODGE_DECAY_SPEED, currentDodgePitch, 0f);

            // Snap para zero
            if (Math.abs(currentDodgeRoll) < 0.05f) currentDodgeRoll = 0f;
            if (Math.abs(currentDodgePitch) < 0.05f) currentDodgePitch = 0f;
        }
    }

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

        // Verifica se está em primeira pessoa E se a opção de balanço da câmera (bob view) está ativa
        if (mc.options.getCameraType().isFirstPerson() && mc.options.bobView().get()) {
            // --- Attack Sway ---
            float interpYaw = Mth.lerp(partialTicks, lastSwayYaw, currentSwayYaw);
            float interpPitch = Mth.lerp(partialTicks, lastSwayPitch, currentSwayPitch);

            if (Math.abs(interpYaw) > 0.001f || Math.abs(interpPitch) > 0.001f) {
                event.setYaw(event.getYaw() + interpYaw);
                event.setPitch(event.getPitch() + interpPitch);
            }

            // --- Dodge Roll ---
            float interpRoll = Mth.lerp(partialTicks, lastDodgeRoll, currentDodgeRoll);
            float interpDodgePitch = Mth.lerp(partialTicks, lastDodgePitch, currentDodgePitch);

            if (Math.abs(interpRoll) > 0.01f) {
                event.setRoll(event.getRoll() + interpRoll);
            }
            if (Math.abs(interpDodgePitch) > 0.01f) {
                event.setPitch(event.getPitch() + interpDodgePitch);
            }
        }
    }
}
