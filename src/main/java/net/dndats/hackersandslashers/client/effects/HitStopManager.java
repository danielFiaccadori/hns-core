package net.dndats.hackersandslashers.client.effects;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.api.animations.HnSPlayerAttackController;
import net.dndats.api.animations.HnSPlayerActionController;
import net.dndats.api.animations.HnSPlayerDefenseController;
import net.dndats.api.animations.PlayerAnimator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/**
 * Client-Side Hit Stop (Frame Freeze) Manager.
 *
 * Constrói o "Game Feel" travando brevemente as animações do jogador local e
 * do alvo atingido por um número configurável de ticks, criando o clássico
 * efeito de "impacto congelante" de jogos AAA de ação.
 *
 * REGRAS:
 * - O efeito só é disparado se o atacante for o jogador local (Minecraft.getInstance().player).
 * - O jogador é congelado via Player Animator (setDynamicSpeed(0) nos controllers).
 * - O alvo (mob/entidade) é congelado manipulando sua WalkAnimationState no RenderLivingEvent.Pre.
 * - O evento de render NUNCA é cancelado — apenas a pose vira estática.
 */
@OnlyIn(Dist.CLIENT)
public class HitStopManager {

    // ─── Estado ───────────────────────────────────────────────────────────────────

    /** Entidade-alvo cujo modelo deve ser congelado durante o hit stop. */
    @Nullable
    private static Entity frozenTarget = null;

    /** Ticks restantes do hit stop ativo. Quando > 0, o efeito está ligado. */
    private static int freezeTicks = 0;

    /**
     * Velocidade original do SpeedModifier do ATTACK_LAYER antes de congelar.
     * Restaurada ao fim do hit stop para não atrapalhar a cadência de combate.
     */
    private static float savedAttackSpeed = 1.0f;
    private static float savedActionSpeed = 1.0f;
    private static float savedDefenseSpeed = 1.0f;

    /**
     * Snapshot da posição de walk animation da vítima no instante do trigger.
     * Usado para travar o limbSwing do modelo no RenderLivingEvent.Pre.
     */
    private static float savedTargetWalkPos = 0f;
    private static float savedTargetWalkSpeed = 0f;

    // ─── API Pública ──────────────────────────────────────────────────────────────

    /**
     * Dispara o hit stop para o jogador local.
     *
     * @param target A entidade atingida (mob/outro jogador). Pode ser null para hit stop "seco".
     * @param ticks  Duração do congelamento em game ticks (recomendado: 2-5 para impacto sutil, 6-10 para heavy hits).
     */
    public static void trigger(@Nullable Entity target, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        boolean wasAlreadyActive = freezeTicks > 0;

        // Guarda o novo estado
        frozenTarget = target;
        freezeTicks = Math.max(1, ticks);

        // Snapshot do walk animation da vítima para travar a pose
        if (target instanceof LivingEntity living) {
            savedTargetWalkPos = living.walkAnimation.position();
            savedTargetWalkSpeed = living.walkAnimation.speed();
        }

        // Congela a animação do jogador local (Player Animator)
        freezePlayerAnimation(mc.player, wasAlreadyActive);
    }

    /**
     * @return true se o hit stop está ativo neste frame.
     */
    public static boolean isActive() {
        return freezeTicks > 0;
    }

    /**
     * @return A entidade-alvo congelada, ou null se não houver.
     */
    @Nullable
    public static Entity getFrozenTarget() {
        return frozenTarget;
    }

    /**
     * @return Ticks restantes do hit stop atual.
     */
    public static int getRemainingTicks() {
        return freezeTicks;
    }

    /**
     * @return Posição de walk animation capturada no momento do trigger.
     */
    public static float getSavedTargetWalkPos() {
        return savedTargetWalkPos;
    }

    /**
     * @return Velocidade de walk animation capturada no momento do trigger.
     */
    public static float getSavedTargetWalkSpeed() {
        return savedTargetWalkSpeed;
    }

    // ─── Tick Logic (chamado pelo ClientHandler em ClientTickEvent.Pre) ────────────

    /**
     * Decrementa o timer do hit stop. Quando chega a zero, restaura as velocidades
     * de animação do jogador e libera a referência do alvo.
     *
     * Deve ser chamado UMA VEZ por tick, no ClientTickEvent.Pre.
     */
    public static void tick() {
        if (freezeTicks <= 0) return;

        freezeTicks--;

        if (freezeTicks <= 0) {
            // Hit stop acabou — descongelar tudo
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                unfreezePlayerAnimation(mc.player);
            }
            frozenTarget = null;
        }
    }

    /**
     * Força a interrupção imediata do hit stop. Útil em cenários de edge case
     * (ex: jogador morre, muda de dimensão, etc.).
     */
    public static void forceCancel() {
        if (freezeTicks > 0) {
            freezeTicks = 0;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                unfreezePlayerAnimation(mc.player);
            }
            frozenTarget = null;
        }
    }

    // ─── Internals ────────────────────────────────────────────────────────────────

    /**
     * Congela todas as layers de animação do Player Animator setando speed = 0.
     * Salva as velocidades originais para restaurar depois.
     */
    private static void freezePlayerAnimation(AbstractClientPlayer player, boolean wasAlreadyActive) {
        // ATTACK LAYER
        var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
        if (attackLayer instanceof HnSPlayerAttackController attackCtrl) {
            if (!wasAlreadyActive) savedAttackSpeed = attackCtrl.speedModifier.speed;
            attackCtrl.speedModifier.setDynamicSpeed(0.0f);
        }

        // ACTION LAYER
        var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
        if (actionLayer instanceof HnSPlayerActionController actionCtrl) {
            if (!wasAlreadyActive) savedActionSpeed = actionCtrl.speedModifier.speed;
            actionCtrl.speedModifier.setDynamicSpeed(0.0f);
        }

        // DEFENSE LAYER
        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defenseCtrl) {
            if (!wasAlreadyActive) savedDefenseSpeed = defenseCtrl.speedModifier.speed;
            defenseCtrl.speedModifier.setDynamicSpeed(0.0f);
        }
    }

    /**
     * Restaura as velocidades de animação previamente salvas.
     */
    private static void unfreezePlayerAnimation(AbstractClientPlayer player) {
        // ATTACK LAYER
        var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
        if (attackLayer instanceof HnSPlayerAttackController attackCtrl) {
            attackCtrl.speedModifier.setDynamicSpeed(savedAttackSpeed);
        }

        // ACTION LAYER
        var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
        if (actionLayer instanceof HnSPlayerActionController actionCtrl) {
            actionCtrl.speedModifier.setDynamicSpeed(savedActionSpeed);
        }

        // DEFENSE LAYER
        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defenseCtrl) {
            defenseCtrl.speedModifier.setDynamicSpeed(savedDefenseSpeed);
        }
    }
}
